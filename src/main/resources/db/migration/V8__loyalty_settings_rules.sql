-- US-28: правила расчёта бонусов. В магазине одни правила = одна строка с id = 1.

-- 1. Если в таблице уже что-то лежит маленькими буквами - переводим в большие (как имена enum в Java)
UPDATE loyalty_settings
SET accrual_base   = UPPER(accrual_base),
    rounding       = UPPER(rounding),
    accrual_moment = UPPER(accrual_moment);

-- 2. Значения по умолчанию большими буквами
ALTER TABLE loyalty_settings
    ALTER COLUMN accrual_base       SET DEFAULT 'PAID_AMOUNT',
ALTER COLUMN rounding           SET DEFAULT 'FLOOR',
    ALTER COLUMN accrual_moment     SET DEFAULT 'ON_SALE',
    ALTER COLUMN max_redeem_percent SET DEFAULT 5000,
    ALTER COLUMN updated_at         SET DEFAULT now();

-- 3. Сама строка правил (если её ещё нет)
INSERT INTO loyalty_settings (id, accrual_base, rounding, max_redeem_percent, accrual_moment, bonus_value, version, updated_at)
VALUES (1, 'PAID_AMOUNT', 'FLOOR', 5000, 'ON_SALE', 1, 1, now())
    ON CONFLICT (id) DO NOTHING;

-- 4. Проверки
ALTER TABLE loyalty_settings
    ADD CONSTRAINT chk_loyalty_settings_single_row        CHECK (id = 1),
    ADD CONSTRAINT chk_loyalty_settings_accrual_base      CHECK (accrual_base IN ('PAID_AMOUNT', 'TOTAL_AMOUNT')),
    ADD CONSTRAINT chk_loyalty_settings_rounding          CHECK (rounding IN ('FLOOR', 'CEIL', 'ROUND')),
    ADD CONSTRAINT chk_loyalty_settings_accrual_moment    CHECK (accrual_moment IN ('ON_SALE')),
    ADD CONSTRAINT chk_loyalty_settings_max_redeem_percent CHECK (max_redeem_percent BETWEEN 0 AND 10000),
    ADD CONSTRAINT chk_loyalty_settings_bonus_value       CHECK (bonus_value > 0),
    ADD CONSTRAINT chk_loyalty_settings_bonus_expiry_days CHECK (bonus_expiry_days > 0);

-- 5. В истории бонусов те же значения: по каким правилам посчитали конкретное начисление
ALTER TABLE bonus_transactions
    ADD CONSTRAINT chk_bonus_transactions_base_type CHECK (base_type IN ('PAID_AMOUNT', 'TOTAL_AMOUNT')),
    ADD CONSTRAINT chk_bonus_transactions_rounding  CHECK (rounding IN ('FLOOR', 'CEIL', 'ROUND'));
