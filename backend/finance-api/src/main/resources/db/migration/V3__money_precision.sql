-- Keep NUMERIC unconstrained so PostgreSQL does not round before these checks run.
-- Money has at most 17 integral and 2 fractional digits. FX rates have at most
-- 12 integral and 12 fractional digits.
ALTER TABLE ledger_entries
    ADD CONSTRAINT ledger_entries_amount_precision_check
    CHECK (scale(signed_amount) <= 2 AND abs(signed_amount) < 100000000000000000);

ALTER TABLE transfer_details
    ADD CONSTRAINT transfer_details_source_precision_check
    CHECK (scale(source_amount) <= 2 AND source_amount < 100000000000000000),
    ADD CONSTRAINT transfer_details_destination_precision_check
    CHECK (scale(destination_amount) <= 2 AND destination_amount < 100000000000000000),
    ADD CONSTRAINT transfer_details_rate_precision_check
    CHECK (exchange_rate IS NULL OR
           (scale(exchange_rate) <= 12 AND exchange_rate < 1000000000000));
