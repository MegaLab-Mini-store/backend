-- US-26: предусмотренные уровни кэшбэка 0%, 1%, 2%

-- название уровня уникальное и не пустое
ALTER TABLE loyalty_levels
    ADD CONSTRAINT uq_loyalty_levels_name UNIQUE (name),
    ADD CONSTRAINT chk_loyalty_levels_name_not_blank CHECK (btrim(name) <> '');

-- три уровня; если такой уровень уже есть (например «Базовый»), он не дублируется
INSERT INTO loyalty_levels (name, cashback_percentage)
VALUES ('Базовый', 0),
       ('Серебряный', 100),
       ('Золотой', 200)
    ON CONFLICT (name) DO NOTHING;
