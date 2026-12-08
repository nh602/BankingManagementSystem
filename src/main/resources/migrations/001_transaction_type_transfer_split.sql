-- Upgrades a database created before the TRANSFER ledger type was split into
-- TRANSFER_OUT / TRANSFER_IN. CREATE TABLE IF NOT EXISTS in schema.sql does not alter
-- an existing table, so inserts fail with "Data truncated for column 'type'" until this runs.
--
-- Run once:  mysql -u root -p banking < src/main/resources/migrations/001_transaction_type_transfer_split.sql
--
-- WARNING: rows with the legacy type 'TRANSFER' cannot be mapped automatically (direction is
-- unknown) and would be blanked by the MODIFY. Check first:
--   SELECT COUNT(*) FROM account_transaction WHERE type = 'TRANSFER';
ALTER TABLE account_transaction
    MODIFY type ENUM('DEPOSIT','WITHDRAW','TRANSFER_OUT','TRANSFER_IN') NOT NULL;
