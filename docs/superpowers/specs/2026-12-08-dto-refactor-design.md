# DTO refactor — short design

## Intent and why
Course/project requirement to use DTOs. The CLI will later be replaced by an API (out of scope now), so the
`BankOperations` interface becomes the boundary an API controller will call. DTOs there keep persistence/domain
types from leaking to callers.

## Goals
- `BankOperations` accepts request DTOs and returns response DTOs for customer/account create, read, update.
- `Main` works only with DTOs; it never sees `Account`/`Customer` domain types.
- Input validation moves out of `BankingOperations.createCustomer` into the request DTOs.
- Behavior of existing flows is otherwise unchanged.

## Non-goals
- No API, JSON annotations, or Bean Validation dependency yet.
- No DTOs in repositories; repositories and domain models (`Account`, `Customer`, `Transaction`) are untouched.
- No `Transaction` DTO (nothing exposes transactions today).
- No new CLI features (the unfinished flows in `Main.dispatch` stay as they are).

## Anti-goal
Domain rules (savings minimum balance, deposit/withdraw checks) must not be copied into DTOs.

## Approaches considered
- **A. Request + response DTOs at the `BankOperations` boundary — chosen.** Matches the requirement and leaves the API as a thin addition.
- B. Response DTOs only — smaller, but signatures would be redone when the API needs request bodies.
- C. DTOs through repositories too — most layers for least gain; clashes with the behavior on `Account`.

## Design
New package `com.banking.dto` (records):
- Responses: `CustomerDTO(id, name, email, phone)`; `AccountDTO(accountNumber, customerId, accountType, balance, createdAt)`.
  Internal `accountId` is deliberately not exposed; `accountType` is the existing `Account.AccountType` enum.
- Requests: `CreateCustomerRequest(name, email, phone)`, `UpdateCustomerRequest(customerId, name, email, phone)`,
  `CreateAccountRequest(customerId, accountType, initialDeposit)`. Compact constructors validate and throw
  `IllegalArgumentException` with the same messages as today.
- `DtoMapper` (static helpers) converts `Customer`/`Account` to their DTOs.

`BankOperations` / `BankingOperations`:
- `createCustomer(CreateCustomerRequest) -> CustomerDTO`, `updateCustomer(UpdateCustomerRequest) -> CustomerDTO`,
  `getCustomerDetails(long) -> CustomerDTO`.
- `createAccount(CreateAccountRequest) -> AccountDTO`, `getAccountDetails(long) -> AccountDTO`,
  `updateAccount(long, BigDecimal) -> AccountDTO`.
- Unchanged: `deposit`, `withdraw`, `transfer`, `getBalance`, `deleteAccount`, `deleteCustomer` (primitive arguments).

`Main`: build request DTOs from user input, catch `IllegalArgumentException` from DTO construction as it does today, print DTOs.

Tests: update `BankingOperationsTest` and `MainTest` to the new signatures; add tests for request-DTO validation and `DtoMapper`.

## Calls I made (not discussed — please check)
1. Naming/location: `com.banking.dto`, `...DTO` suffix.
2. `updateAccount` keeps its `(accountNumber, newBalance)` primitives rather than getting a request type.
3. `UpdateCustomerRequest` applies the same validation as create. Today `updateCustomer` has none, so this is a small behavior addition.
4. Money/timestamps stay `BigDecimal`/`Instant` in DTOs.

## Left to the builder
Exact mapper shape, test layout, and exception messages beyond preserving the current ones.
