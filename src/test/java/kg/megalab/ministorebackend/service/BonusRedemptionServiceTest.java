package kg.megalab.ministorebackend.service;

import kg.megalab.ministorebackend.dto.CompleteSaleItemRequest;
import kg.megalab.ministorebackend.dto.CompleteSaleRequest;
import kg.megalab.ministorebackend.dto.CompleteSaleResult;
import kg.megalab.ministorebackend.dto.SyncOperationRequest;
import kg.megalab.ministorebackend.dto.SyncPushRequest;
import kg.megalab.ministorebackend.dto.SyncPushResponse;
import kg.megalab.ministorebackend.dto.SyncStatus;
import kg.megalab.ministorebackend.entity.BonusBase;
import kg.megalab.ministorebackend.entity.BonusOperationType;
import kg.megalab.ministorebackend.entity.BonusRounding;
import kg.megalab.ministorebackend.entity.BonusTransaction;
import kg.megalab.ministorebackend.entity.Client;
import kg.megalab.ministorebackend.entity.LoyaltyLevel;
import kg.megalab.ministorebackend.entity.LoyaltySettings;
import kg.megalab.ministorebackend.entity.PaymentMethod;
import kg.megalab.ministorebackend.entity.Product;
import kg.megalab.ministorebackend.entity.Sale;
import kg.megalab.ministorebackend.entity.SaleItem;
import kg.megalab.ministorebackend.exception.BonusRedeemLimitExceededException;
import kg.megalab.ministorebackend.exception.InsufficientBonusesException;
import kg.megalab.ministorebackend.exception.SaleRejectedException;
import kg.megalab.ministorebackend.repository.BonusTransactionRepository;
import kg.megalab.ministorebackend.repository.ClientRepository;
import kg.megalab.ministorebackend.repository.DebtRepository;
import kg.megalab.ministorebackend.repository.ProductRepository;
import kg.megalab.ministorebackend.repository.SaleRepository;
import kg.megalab.ministorebackend.repository.SyncOperationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BonusRedemptionServiceTest {

    private static final Clock FIXED_CLOCK =
            Clock.fixed(Instant.parse("2026-12-03T12:00:00Z"), ZoneOffset.UTC);

    @Mock
    private BonusTransactionRepository bonusTransactionRepository;

    @Mock
    private ClientRepository clientRepository;

    @Mock
    private LoyaltySettingsService loyaltySettingsService;

    @Mock
    private SaleRepository saleRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private StockService stockService;

    @Mock
    private ClientService clientService;

    @Mock
    private DebtService debtService;

    @Mock
    private BonusService bonusServiceMock;

    @Mock
    private SyncOperationRepository syncOperationRepository;

    @Mock
    private DebtRepository debtRepository;

    @Mock
    private SyncSalePayloadConverter saleConverter;

    @Mock
    private PayloadHasher payloadHasher;

    @Mock
    private TransactionTemplate transactionTemplate;

    @Mock
    private ObjectMapper objectMapper;

    private LoyaltySettings defaultRules() {
        LoyaltySettings settings = BeanUtils.instantiateClass(LoyaltySettings.class);
        ReflectionTestUtils.setField(settings, "id", 1L);
        ReflectionTestUtils.setField(settings, "accrualBase", BonusBase.PAID_AMOUNT);
        ReflectionTestUtils.setField(settings, "rounding", BonusRounding.FLOOR);
        ReflectionTestUtils.setField(settings, "maxRedeemPercent", 5000); // 50%
        ReflectionTestUtils.setField(settings, "bonusValue", 1);          // 1 бонус = 1 тыйын
        return settings;
    }

    private Client createClient(Long id, long bonusBalance, int cashbackPercent) {
        LoyaltyLevel level = LoyaltyLevel.create("Серебряный", cashbackPercent);
        ReflectionTestUtils.setField(level, "id", 2L);
        Client client = Client.create("CL-TEST29", "Азамат", "+996700112233", level);
        ReflectionTestUtils.setField(client, "id", id);
        client.setBonusBalance(bonusBalance);
        return client;
    }

    private Sale createSale(Long id, long totalAmount) {
        Product product = Product.create("4700001", "Чай", 5000L, totalAmount);
        ReflectionTestUtils.setField(product, "id", 10L);
        Sale sale = Sale.create(1L, PaymentMethod.CASH);
        ReflectionTestUtils.setField(sale, "id", id);
        sale.addItem(SaleItem.of(product, 1, totalAmount));
        return sale;
    }

    @Test
    @DisplayName("BonusCalculator ограничивает списание 50% от чека с округлением вниз")
    void maxRedeemAmount_CalculatesHalfOfReceiptFloored() {
        assertEquals(5000L, BonusCalculator.maxRedeemAmount(10000L, 5000));
        assertEquals(5000L, BonusCalculator.maxRedeemAmount(10001L, 5000));
        assertEquals(0L, BonusCalculator.maxRedeemAmount(1L, 5000));
        assertEquals(3000L, BonusCalculator.maxRedeemAmount(10000L, 3000));
    }

    @Test
    @DisplayName("Успешно списывает бонусы в пределах 50% и фиксирует REDEMPTION с номером чека")
    void redeemForSale_WithinLimitAndBalance_SpendsBonusesAndRecordsTransaction() {
        BonusService service = new BonusService(
                bonusTransactionRepository, clientRepository, loyaltySettingsService, FIXED_CLOCK);

        Client client = createClient(5L, 8000L, 200);
        Sale sale = createSale(42L, 10000L);
        LoyaltySettings rules = defaultRules();

        when(loyaltySettingsService.currentRules()).thenReturn(rules);
        when(clientRepository.spendBonuses(eq(5L), eq(5000L), any(OffsetDateTime.class))).thenReturn(1);

        long spent = service.redeemForSale(sale, client, 5000L);

        assertEquals(5000L, spent);
        verify(clientRepository).spendBonuses(5L, 5000L, OffsetDateTime.now(FIXED_CLOCK));

        ArgumentCaptor<BonusTransaction> txCaptor = ArgumentCaptor.forClass(BonusTransaction.class);
        verify(bonusTransactionRepository).save(txCaptor.capture());

        BonusTransaction savedTx = txCaptor.getValue();
        assertEquals(5L, savedTx.getClientId());
        assertEquals(42L, savedTx.getSaleId());
        assertEquals(-5000L, savedTx.getAmount());
        assertEquals(BonusOperationType.REDEMPTION, savedTx.getOperationType());
        assertEquals(10000L, savedTx.getBaseAmount());
        assertEquals(1, savedTx.getBonusValue());
    }

    @Test
    @DisplayName("Превышение лимита 50% чека отклоняется с 409 BONUS_REDEEM_LIMIT_EXCEEDED")
    void redeemForSale_WhenExceeds50PercentLimit_ThrowsBonusRedeemLimitExceededException() {
        BonusService service = new BonusService(
                bonusTransactionRepository, clientRepository, loyaltySettingsService, FIXED_CLOCK);

        Client client = createClient(5L, 20000L, 200);
        Sale sale = createSale(42L, 10000L);

        when(loyaltySettingsService.currentRules()).thenReturn(defaultRules());

        BonusRedeemLimitExceededException ex = assertThrows(
                BonusRedeemLimitExceededException.class,
                () -> service.redeemForSale(sale, client, 5001L)
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("BONUS_REDEEM_LIMIT_EXCEEDED", ex.getBody().getProperties().get("errorCode"));
        verifyNoInteractions(clientRepository, bonusTransactionRepository);
    }

    @Test
    @DisplayName("Недостаток бонусов на балансе отклоняется с 409 INSUFFICIENT_BONUSES")
    void redeemForSale_WhenInsufficientBalance_ThrowsInsufficientBonusesException() {
        BonusService service = new BonusService(
                bonusTransactionRepository, clientRepository, loyaltySettingsService, FIXED_CLOCK);

        Client client = createClient(5L, 3000L, 200);
        Sale sale = createSale(42L, 10000L);

        when(loyaltySettingsService.currentRules()).thenReturn(defaultRules());

        InsufficientBonusesException ex = assertThrows(
                InsufficientBonusesException.class,
                () -> service.redeemForSale(sale, client, 4000L)
        );

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals("INSUFFICIENT_BONUSES", ex.getBody().getProperties().get("errorCode"));
        verifyNoInteractions(clientRepository, bonusTransactionRepository);
    }

    @Test
    @DisplayName("При параллельном списании (spendBonuses == 0) баланс не уходит в минус и транзакция не пишется")
    void redeemForSale_WhenConcurrentUpdateFails_ThrowsInsufficientBonusesException() {
        BonusService service = new BonusService(
                bonusTransactionRepository, clientRepository, loyaltySettingsService, FIXED_CLOCK);

        Client client = createClient(5L, 5000L, 200);
        Sale sale = createSale(42L, 10000L);

        when(loyaltySettingsService.currentRules()).thenReturn(defaultRules());
        when(clientRepository.spendBonuses(eq(5L), eq(4000L), any(OffsetDateTime.class))).thenReturn(0);

        assertThrows(
                InsufficientBonusesException.class,
                () -> service.redeemForSale(sale, client, 4000L)
        );

        verifyNoInteractions(bonusTransactionRepository);
    }

    @Test
    @DisplayName("Завершение продажи со списанием бонусов уменьшает paidAmount перед начислением кэшбэка")
    void completeSale_WithBonusRedemption_UpdatesPaidAmountAndReturnsBonusSpent() {
        SaleService saleService = new SaleService(
                saleRepository, productRepository, stockService,
                clientService, debtService, bonusServiceMock, FIXED_CLOCK
        );

        Client client = createClient(5L, 6000L, 500);
        Product product = Product.create("4700001", "Кофе", 6000L, 10000L);
        ReflectionTestUtils.setField(product, "id", 1L);

        when(clientService.getActiveClientByCode("CL-TEST29")).thenReturn(client);
        when(productRepository.findAllById(Set.of(1L))).thenReturn(List.of(product));
        when(saleRepository.saveAndFlush(any(Sale.class))).thenAnswer(inv -> {
            Sale s = inv.getArgument(0);
            ReflectionTestUtils.setField(s, "id", 99L);
            return s;
        });
        when(bonusServiceMock.redeemForSale(any(Sale.class), eq(client), eq(4000L))).thenReturn(4000L);
        when(bonusServiceMock.accrueForSale(any(Sale.class), eq(client))).thenReturn(300L);

        CompleteSaleRequest request = new CompleteSaleRequest(
                "uuid-sale-0001", PaymentMethod.CASH, null, null,
                "CL-TEST29", null, 4000L,
                List.of(new CompleteSaleItemRequest(1L, 1, 10000L))
        );

        CompleteSaleResult result = saleService.completeSale(1L, request);

        assertEquals(99L, result.saleId());
        assertEquals(10000L, result.totalAmount());
        assertEquals(4000L, result.bonusSpent());
        assertEquals(300L, result.earnedBonuses());

        ArgumentCaptor<Sale> saleCaptor = ArgumentCaptor.forClass(Sale.class);
        verify(bonusServiceMock).accrueForSale(saleCaptor.capture(), eq(client));
        assertEquals(6000L, saleCaptor.getValue().getPaidAmount());
    }

    @Test
    @DisplayName("Списание бонусов без привязанного клиента запрещено")
    void completeSale_WithBonusToSpendAndNoClient_ThrowsSaleRejectedException() {
        SaleService saleService = new SaleService(
                saleRepository, productRepository, stockService,
                clientService, debtService, bonusServiceMock, FIXED_CLOCK
        );

        CompleteSaleRequest request = new CompleteSaleRequest(
                "uuid-sale-0002", PaymentMethod.CASH, null, null,
                null, null, 1000L,
                List.of(new CompleteSaleItemRequest(1L, 1, 10000L))
        );

        SaleRejectedException ex = assertThrows(
                SaleRejectedException.class,
                () -> saleService.completeSale(1L, request)
        );
        assertEquals("VALIDATION_ERROR", ex.getErrorCode());
    }

    @Test
    @DisplayName("Офлайн-синк отклоняет продажу с INSUFFICIENT_BONUSES как REJECTED без падения батча")
    void syncPush_WhenInsufficientBonuses_MarksOperationRejected() {
        SaleService saleService = mock(SaleService.class);
        SyncService syncService = new SyncService(
                syncOperationRepository, saleRepository, debtRepository, saleService,
                saleConverter, payloadHasher, transactionTemplate, objectMapper, FIXED_CLOCK
        );

        Map<String, Object> payload = Map.of("payment_method", "cash", "bonus_to_spend", 5000);
        SyncOperationRequest op = new SyncOperationRequest("sale", "sync-uuid-0001", payload);
        CompleteSaleRequest saleReq = new CompleteSaleRequest(
                "sync-uuid-0001", PaymentMethod.CASH, null, null,
                "CL-TEST29", null, 5000L,
                List.of(new CompleteSaleItemRequest(1L, 1, 10000L))
        );

        when(payloadHasher.hash("sale", payload)).thenReturn("hash-1");
        when(syncOperationRepository.findByClientUuid("sync-uuid-0001")).thenReturn(Optional.empty());
        when(saleConverter.toRequest("sync-uuid-0001", payload)).thenReturn(saleReq);
        when(transactionTemplate.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> cb = inv.getArgument(0);
            return cb.doInTransaction(null);
        });
        doAnswer(inv -> {
            Consumer<?> action = inv.getArgument(0);
            action.accept(null);
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
        when(saleService.completeSale(1L, saleReq))
                .thenThrow(new InsufficientBonusesException(2000L, 5000L));

        SyncPushResponse response = syncService.push(1L, new SyncPushRequest(List.of(op)));

        assertEquals(1, response.results().size());
        assertEquals(SyncStatus.REJECTED, response.results().getFirst().status());
        assertEquals("INSUFFICIENT_BONUSES", response.results().getFirst().errorCode());
        verify(syncOperationRepository).save(any());
    }
}
