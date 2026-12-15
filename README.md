# Banking Management System

A console banking app (Java 25, Maven, MySQL) for managing customers, accounts, deposits,
withdrawals and transfers.

## Setup

1. Create the schema: run `src/main/resources/schema.sql` in MySQL (it creates the `banking` database).
2. Copy `src/main/resources/db.properties.example` to `src/main/resources/db.properties` and fill in
   your MySQL URL, user and password. The real file is git-ignored.

## Run

```
mvn compile exec:java
```

## Load demo data

Seeds 10 customers, ~17 accounts and 40 random transactions through the service layer, so balances
and the transaction ledger stay consistent:

```
mvn compile exec:java@seed -Dexec.args="--reset"
```

- `--reset` **deletes all existing customers, accounts and transactions** first. Omit it to keep
  current data; customers whose email already exists are then skipped.
- The activity is deterministic (fixed random seed), but account numbers are random. The seeder
  prints the account numbers it created, so you can use them during the demo.

## Test

```
mvn test
```
