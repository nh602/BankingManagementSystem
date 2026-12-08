# List Transactions Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add "LIST Transactions" to the Manage Funds menu, printing an account's ledger entries newest first.

**Architecture:** Follow the existing layering: `Transaction` model + row mapper → `TransactionRepository.findByAccountNumber` → `TransactionDTO` / `BankService.listTransactions` → `FundsFlows.listTransactions` → `MainMenu`.

**Tech Stack:** Java, Maven, JUnit 5, Mockito (existing). Tests: `mvn test -Dtest=<Class>` from the project root.

**Spec:** `docs/superpowers/specs/2026-12-08-list-transactions-design.md`

## Global Constraints

- Newest first: `ORDER BY created_at DESC, transaction_id DESC`.
- Empty result prints exactly `No transactions found.`
- Unknown account → `InvalidAccountException` (message from `AccountRepository.ACCOUNT_NOT_FOUND`), reported via `ErrorReporter.run`.
- Menu label: `LIST Transactions`.
- Deviation from spec, my call: `createdAt` is `java.time.Instant`, not `LocalDateTime`, to match `Account.createdAt` and `RowMappers.ACCOUNT`.
- The DTO does not expose internal `transactionId` or `accountId` (same convention as `AccountDTO`).

## Review Focus

- Account with no transactions → empty list, CLI prints `No transactions found.` (Task 3 test).
- Non-existent account number → `InvalidAccountException`, no query on `account_transaction` (Task 2 test).
- Both legs of a transfer share a reference; each account lists only its own leg (covered by the `account_id` filter, Task 2 test asserts the bound id).
- Non-numeric account input → handled by `ConsoleInput.getLongInput` re-prompt (existing behavior; no new test).

---

### Task 1: Timestamp on `Transaction` + row mapper

**Files:**
- Modify: `src/main/java/com/banking/model/Transaction.java`, `src/main/java/com/banking/database/RowMappers.java`
- Test: `src/test/java/com/banking/model/TransactionTest.java`, `src/test/java/com/banking/database/RowMappersTest.java`

**Interfaces:**
- Produces: `record Transaction(long transactionId, long accountId, TransactionType transactionType, BigDecimal amount, long transactionReference, Instant createdAt)`; `RowMappers.TRANSACTION: RowMapper<Transaction>` reading columns `transaction_id, account_id, type, amount, transaction_reference, created_at`.

- [ ] **Step 1:** Update `TransactionTest.tx(...)` to pass an `Instant` as the sixth argument and add an assertion in `accessors_returnConstructorValues` that `t.createdAt()` equals it. Add `RowMappersTest` case `transaction_mapsAllColumns` following the existing `ACCOUNT` mapper test style (mock `ResultSet`, `getTimestamp("created_at")` returns a `Timestamp`).
- [ ] **Step 2:** Run `mvn test -Dtest=TransactionTest,RowMappersTest`. Expected: compile failure / FAIL.
- [ ] **Step 3:** Add the `Instant createdAt` component (update the record javadoc) and `RowMappers.TRANSACTION` (`TransactionType.valueOf(rs.getString("type"))`, `rs.getTimestamp("created_at").toInstant()`).
- [ ] **Step 4:** Run the same command. Expected: PASS.
- [ ] **Step 5:** `git add -A src && git commit -m "feat: add createdAt to Transaction and a row mapper"`

### Task 2: `TransactionRepository.findByAccountNumber`

**Files:**
- Modify: `src/main/java/com/banking/repository/TransactionRepository.java`
- Test: `src/test/java/com/banking/repository/TransactionRepositoryTest.java`

**Interfaces:**
- Consumes: `RowMappers.TRANSACTION`, `Jdbc.queryList(ConnectionProvider, String, Binder, RowMapper, String)`-style overload (check the exact signature in `Jdbc.java:44-60`), `AccountRepository.findByNumber(long)`.
- Produces: `public List<Transaction> findByAccountNumber(long accountNumber) throws InvalidAccountException`.

- [ ] **Step 1:** Tests, following the existing `JdbcMockTest` stubbing helpers:
  - `findByAccountNumber_returnsEntriesForAccountNewestFirst`: stub the account row (as `stubAccountRow` does) and two transaction rows; assert `conn.prepareStatement(contains("ORDER BY created_at DESC, transaction_id DESC"))`, `ps.setLong(1, <account_id>)`, and a 2-element result.
  - `findByAccountNumber_unknownAccount_throwsInvalidAccountException`: `rs.next()` false → `assertThrows(InvalidAccountException.class, ...)`; verify no `account_transaction` statement was prepared.
  - `findByAccountNumber_noEntries_returnsEmptyList`.
- [ ] **Step 2:** Run `mvn test -Dtest=TransactionRepositoryTest`. Expected: FAIL (method missing).
- [ ] **Step 3:** Implement. `TransactionRepository` needs an `AccountRepository` to look up the account: have it do the lookup with `new AccountRepository(connections).findByNumber(accountNumber)` (the constructor signature must stay `TransactionRepository(ConnectionProvider)`, which existing tests and `DefaultBankService` use). Then `SELECT * FROM account_transaction WHERE account_id = ? ORDER BY created_at DESC, transaction_id DESC` via `Jdbc.queryList`, wrapping `DataAccessException` context as `"Transaction lookup failed"`.
- [ ] **Step 4:** Run the same command. Expected: PASS.
- [ ] **Step 5:** `git add -A src && git commit -m "feat: list transactions by account in TransactionRepository"`

### Task 3: DTO, service, CLI, menu

**Files:**
- Create: `src/main/java/com/banking/dto/TransactionDTO.java`
- Modify: `DtoMapper.java`, `service/BankService.java`, `service/DefaultBankService.java`, `cli/FundsFlows.java`, `cli/MainMenu.java`
- Test: `DtoMapperTest`, `DefaultBankServiceTest`, `FundsFlowsTest`, `MainMenuTest`

**Interfaces:**
- Consumes: `TransactionRepository.findByAccountNumber(long)`.
- Produces: `record TransactionDTO(Transaction.TransactionType transactionType, BigDecimal amount, long transactionReference, Instant createdAt)`; `DtoMapper.toDTO(Transaction): TransactionDTO`; `List<TransactionDTO> BankService.listTransactions(long accountNumber) throws InvalidAccountException`; `void FundsFlows.listTransactions()`.

- [ ] **Step 1:** Tests:
  - `DtoMapperTest`: `toDTO(transaction)` copies type, amount, reference, createdAt.
  - `DefaultBankServiceTest`: `listTransactions_delegatesAndMapsToDtos` (mock repository returns two `Transaction`s; assert two DTOs in order); `listTransactions_unknownAccount_propagatesInvalidAccountException`.
  - `FundsFlowsTest` (use `script("1234567890\n")` as existing tests do): `listTransactions_printsOneLinePerEntry` (output contains each type name, amount and reference); `listTransactions_empty_printsNoTransactionsFound` (output contains `No transactions found.`); `listTransactions_invalidAccount_reportsError` (mirror the existing deposit error test).
  - `MainMenuTest`: Manage Funds submenu includes `LIST Transactions` (mirror how existing entries are asserted).
- [ ] **Step 2:** Run `mvn test -Dtest=DtoMapperTest,DefaultBankServiceTest,FundsFlowsTest,MainMenuTest`. Expected: FAIL.
- [ ] **Step 3:** Implement the DTO, mapper, service method, and `FundsFlows.listTransactions()` inside `ErrorReporter.run`, prompting `Account number: `, printing each entry as `<createdAt> <type> <amount> ref <reference>`. Add `new Menu.Entry("LIST Transactions", funds::listTransactions)` to `fundsMenu` in `MainMenu`.
- [ ] **Step 4:** Run the same command, then the full suite with `mvn test`. Expected: all PASS.
- [ ] **Step 5:** `git add -A src && git commit -m "feat: add List Transactions to Manage Funds"`
