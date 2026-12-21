CREATE TABLE users (
    id UUID PRIMARY KEY,
    issuer TEXT NOT NULL,
    subject TEXT NOT NULL,
    email TEXT NOT NULL,
    base_currency TEXT NOT NULL DEFAULT 'EUR'
        CHECK (base_currency IN ('EUR', 'USD', 'UAH')),
    timezone TEXT NOT NULL CHECK (btrim(timezone) <> ''),
    display_name TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT users_issuer_subject_key UNIQUE (issuer, subject)
);

CREATE TABLE accounts (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    name TEXT NOT NULL CHECK (btrim(name) <> ''),
    type TEXT NOT NULL CHECK (type IN ('CASH', 'BANK', 'SAVINGS', 'CREDIT_CARD')),
    currency TEXT NOT NULL CHECK (currency IN ('EUR', 'USD', 'UAH')),
    active BOOLEAN NOT NULL DEFAULT true,
    version BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT accounts_user_id_id_key UNIQUE (user_id, id),
    CONSTRAINT accounts_user_id_id_currency_key UNIQUE (user_id, id, currency)
);

CREATE INDEX accounts_user_active_id_idx ON accounts (user_id, active, id);

CREATE TABLE categories (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    name TEXT NOT NULL CHECK (name = btrim(name) AND name <> ''),
    type TEXT NOT NULL CHECK (type IN ('INCOME', 'EXPENSE')),
    active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT categories_user_id_id_key UNIQUE (user_id, id)
);

CREATE UNIQUE INDEX categories_user_type_name_ci_key
    ON categories (user_id, type, lower(name));
CREATE INDEX categories_user_type_active_id_idx
    ON categories (user_id, type, active, id);

CREATE TABLE transactions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    type TEXT NOT NULL CHECK (type IN
        ('INCOME', 'EXPENSE', 'TRANSFER', 'OPENING_BALANCE', 'REVERSAL')),
    status TEXT NOT NULL CHECK (status IN ('DRAFT', 'POSTED')),
    category_id UUID,
    transaction_date DATE NOT NULL,
    description TEXT,
    reverses_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    posted_at TIMESTAMPTZ,
    CONSTRAINT transactions_user_id_id_key UNIQUE (user_id, id),
    CONSTRAINT transactions_reverses_id_key UNIQUE (reverses_id),
    CONSTRAINT transactions_category_owner_fk
        FOREIGN KEY (user_id, category_id) REFERENCES categories (user_id, id),
    CONSTRAINT transactions_reversal_owner_fk
        FOREIGN KEY (user_id, reverses_id) REFERENCES transactions (user_id, id),
    CONSTRAINT transactions_not_self_reversing_check
        CHECK (reverses_id IS NULL OR reverses_id <> id),
    CONSTRAINT transactions_posted_shape_check CHECK (
        (status = 'DRAFT' AND type <> 'REVERSAL' AND reverses_id IS NULL)
        OR
        (status = 'POSTED' AND (
            (type IN ('INCOME', 'EXPENSE') AND category_id IS NOT NULL AND reverses_id IS NULL)
            OR (type IN ('TRANSFER', 'OPENING_BALANCE') AND category_id IS NULL AND reverses_id IS NULL)
            OR (type = 'REVERSAL' AND reverses_id IS NOT NULL)
        ))
    )
);

CREATE INDEX transactions_user_date_id_idx
    ON transactions (user_id, transaction_date DESC, id DESC);
CREATE INDEX transactions_user_category_idx
    ON transactions (user_id, category_id) WHERE category_id IS NOT NULL;

CREATE TABLE ledger_entries (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    transaction_id UUID NOT NULL,
    account_id UUID NOT NULL,
    signed_amount NUMERIC NOT NULL CHECK (signed_amount <> 0),
    currency TEXT NOT NULL CHECK (currency IN ('EUR', 'USD', 'UAH')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ledger_entries_transaction_owner_fk
        FOREIGN KEY (user_id, transaction_id) REFERENCES transactions (user_id, id),
    CONSTRAINT ledger_entries_account_owner_currency_fk
        FOREIGN KEY (user_id, account_id, currency)
        REFERENCES accounts (user_id, id, currency)
);

CREATE INDEX ledger_entries_user_account_idx
    ON ledger_entries (user_id, account_id);
CREATE INDEX ledger_entries_user_transaction_idx
    ON ledger_entries (user_id, transaction_id);

CREATE TABLE transfer_details (
    transaction_id UUID PRIMARY KEY REFERENCES transactions (id),
    source_amount NUMERIC NOT NULL CHECK (source_amount > 0),
    destination_amount NUMERIC NOT NULL CHECK (destination_amount > 0),
    exchange_rate NUMERIC CHECK (exchange_rate > 0)
);

CREATE FUNCTION reject_ledger_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'ledger entries are immutable' USING ERRCODE = '23514';
END;
$$;

CREATE TRIGGER ledger_entries_immutable
    BEFORE UPDATE OR DELETE ON ledger_entries
    FOR EACH ROW EXECUTE FUNCTION reject_ledger_change();

CREATE FUNCTION reject_transfer_details_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'transfer details are immutable' USING ERRCODE = '23514';
END;
$$;

CREATE TRIGGER transfer_details_immutable
    BEFORE UPDATE OR DELETE ON transfer_details
    FOR EACH ROW EXECUTE FUNCTION reject_transfer_details_change();

CREATE FUNCTION reject_posted_transaction_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.status = 'POSTED' THEN
        RAISE EXCEPTION 'posted transactions are immutable' USING ERRCODE = '23514';
    END IF;
    IF TG_OP = 'DELETE' THEN
        RETURN OLD;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER transactions_posted_immutable
    BEFORE UPDATE OR DELETE ON transactions
    FOR EACH ROW EXECUTE FUNCTION reject_posted_transaction_change();

CREATE FUNCTION reject_owner_change() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.user_id IS DISTINCT FROM OLD.user_id THEN
        RAISE EXCEPTION 'record owner cannot change' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER accounts_owner_immutable
    BEFORE UPDATE OF user_id ON accounts
    FOR EACH ROW EXECUTE FUNCTION reject_owner_change();
CREATE TRIGGER categories_owner_immutable
    BEFORE UPDATE OF user_id ON categories
    FOR EACH ROW EXECUTE FUNCTION reject_owner_change();
CREATE TRIGGER transactions_owner_immutable
    BEFORE UPDATE OF user_id ON transactions
    FOR EACH ROW EXECUTE FUNCTION reject_owner_change();
