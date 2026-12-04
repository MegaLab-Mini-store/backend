-- US-29: списание бонусов (REDEMPTION) в истории операций лояльности
ALTER TABLE bonus_transactions
    DROP CONSTRAINT chk_bonus_transactions_operation_type,
    DROP CONSTRAINT chk_bonus_transactions_amount;

ALTER TABLE bonus_transactions
    ADD CONSTRAINT chk_bonus_transactions_operation_type
        CHECK (operation_type IN ('ACCRUAL', 'REDEMPTION')),
    ADD CONSTRAINT chk_bonus_transactions_amount
        CHECK (
            (operation_type = 'ACCRUAL' AND amount > 0)
            OR (operation_type = 'REDEMPTION' AND amount < 0)
        );