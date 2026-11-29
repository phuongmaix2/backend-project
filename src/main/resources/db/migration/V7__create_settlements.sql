CREATE TABLE settlements (
    id BIGSERIAL PRIMARY KEY,

    group_id BIGINT NOT NULL,
    payer_id BIGINT NOT NULL,
    payee_id BIGINT NOT NULL,
    created_by_id BIGINT NOT NULL,

    amount NUMERIC(19, 2) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_settlement_amount_positive
        CHECK (amount > 0),

    CONSTRAINT ck_settlement_different_users
        CHECK (payer_id <> payee_id),

    CONSTRAINT fk_settlement_group
        FOREIGN KEY (group_id)
        REFERENCES expense_groups(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_settlement_payer
        FOREIGN KEY (payer_id)
        REFERENCES app_users(id),

    CONSTRAINT fk_settlement_payee
        FOREIGN KEY (payee_id)
        REFERENCES app_users(id),

    CONSTRAINT fk_settlement_created_by
        FOREIGN KEY (created_by_id)
        REFERENCES app_users(id)
);

CREATE INDEX idx_settlements_group_id
    ON settlements(group_id);

CREATE INDEX idx_settlements_payer_id
    ON settlements(payer_id);

CREATE INDEX idx_settlements_payee_id
    ON settlements(payee_id);
