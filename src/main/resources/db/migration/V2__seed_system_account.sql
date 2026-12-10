INSERT INTO accounts (id, name, account_type, balance)
VALUES (1, 'SYSTEM', 'SYSTEM', 0)
ON CONFLICT (id) DO NOTHING;

SELECT setval(
    pg_get_serial_sequence('accounts', 'id'),
    GREATEST((SELECT COALESCE(MAX(id), 1) FROM accounts), 1),
    TRUE
);

ALTER TABLE accounts
    DROP CONSTRAINT accounts_balance_non_negative;

ALTER TABLE accounts
    ADD CONSTRAINT accounts_balance_non_negative
    CHECK (id = 1 OR balance >= 0);
