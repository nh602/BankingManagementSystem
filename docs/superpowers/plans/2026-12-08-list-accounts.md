# List Accounts Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a "LIST Accounts" option that prints every account.

**Architecture:** Mirror `listCustomers`: `AccountRepository.findAll()` → `BankService.listAccounts()` → `AccountFlows.list()` → menu entry.

**Tech Stack:** Java, Maven, JUnit 5, Mockito (`JdbcMockTest` base for repository tests).

**Spec:** `docs/superpowers/specs/2026-12-08-list-accounts-design.md`

## Global Constraints

- Empty-list message is exactly `No accounts found.`
- Query orders by `account_number`.
- Menu entry label is exactly `LIST Accounts`, placed last in Account Ops.

## Review Focus

- No accounts exist: repo returns empty list, service returns empty list, CLI prints `No accounts found.` (tested in Tasks 1–3).
- Existing "Go back" menu test selects option 5 in the account menu; it must move to 6 (Task 3).
- Database failure during listing is reported by `ErrorReporter` like other flows (covered by `Jdbc.queryList` translation; no new test).

---

### Task 1: Repository `findAll`

**Files:**
- Modify: `src/main/java/com/banking/repository/AccountRepository.java`
- Test: `src/test/java/com/banking/repository/AccountRepositoryTest.java`

**Interfaces:**
- Produces: `public List<Account> findAll()` on `AccountRepository`.

- [ ] **Step 1: Write failing tests** `findAll_returnsEveryAccount` (stub two rows with `stubAccountRow`-style helper or `rs.next()` returning `true, true, false`; assert the two mapped accounts in order and `verify(conn).prepareStatement("SELECT * FROM account ORDER BY account_number")`) and `findAll_empty_returnsEmptyList` (`rs.next()` false → `List.of()`). Model on `CustomerRepositoryTest.findAll_*`.
- [ ] **Step 2: Run** `mvn -q test -Dtest=AccountRepositoryTest` — Expected: compile FAIL, `findAll` undefined.
- [ ] **Step 3: Implement** `findAll()` using `Jdbc.queryList(connections, sql, RowMappers.ACCOUNT, "findAll Accounts lookup failed.")`.
- [ ] **Step 4: Run** the same command — Expected: PASS.
- [ ] **Step 5: Commit** `git add -A src && git commit -m "feat: add findAll to AccountRepository"`

### Task 2: Service `listAccounts`

**Files:**
- Modify: `src/main/java/com/banking/service/BankService.java`, `src/main/java/com/banking/service/DefaultBankService.java`
- Test: `src/test/java/com/banking/service/DefaultBankServiceTest.java`

**Interfaces:**
- Consumes: `AccountRepository.findAll()` (Task 1).
- Produces: `List<AccountDTO> listAccounts()` on `BankService`.

- [ ] **Step 1: Write failing tests** `listAccounts_mapsEveryAccountToDto` (`when(accounts.findAll()).thenReturn(List.of(savingsAccount()))`, assert `List.of(savingsDto())` equals `ops.listAccounts()`, verify `findAll`) and `listAccounts_noAccounts_returnsEmptyList`. Use the existing account/DTO helpers in that test; model on `listCustomers_*`.
- [ ] **Step 2: Run** `mvn -q test -Dtest=DefaultBankServiceTest` — Expected: compile FAIL.
- [ ] **Step 3: Implement** `listAccounts()` in the interface (next to `getAccountDetails`) and in `DefaultBankService` (`accounts.findAll().stream().map(DtoMapper::toDTO).toList()`).
- [ ] **Step 4: Run** the same command — Expected: PASS.
- [ ] **Step 5: Commit** `git add -A src && git commit -m "feat: add listAccounts to BankService"`

### Task 3: CLI flow and menu entry

**Files:**
- Modify: `src/main/java/com/banking/cli/AccountFlows.java`, `src/main/java/com/banking/cli/MainMenu.java`
- Test: `src/test/java/com/banking/cli/AccountFlowsTest.java`, `src/test/java/com/banking/cli/MainMenuTest.java`

**Interfaces:**
- Consumes: `BankService.listAccounts()` (Task 2).
- Produces: `public void list()` on `AccountFlows`.

- [ ] **Step 1: Write failing tests**
  - `AccountFlowsTest`: `list_printsEveryAccount` (two DTOs; output is each DTO + line separator) and `list_empty_printsNoAccountsFound`; model on `CustomerFlowsTest.list_*`.
  - `MainMenuTest`: `runOnce_listAccounts_callsMatchingFlow` using `runMenu("1\n5\n")`, `verify(bank).listAccounts()`, `verifyNoMoreInteractions(bank)`.
  - Change the existing go-back test (line ~149) input from `"1\n5\n"` to `"1\n6\n"`.
- [ ] **Step 2: Run** `mvn -q test -Dtest='AccountFlowsTest,MainMenuTest'` — Expected: FAIL/compile error.
- [ ] **Step 3: Implement** `AccountFlows.list()` (same shape as `CustomerFlows.list()`, message `No accounts found.`) and add `new Menu.Entry("LIST Accounts", accounts::list)` as the last account-menu entry.
- [ ] **Step 4: Run** `mvn -q test` — Expected: whole suite PASS.
- [ ] **Step 5: Commit** `git add -A src && git commit -m "feat: add LIST Accounts to Account Ops"`
