# DTO Refactor Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Put request/response DTOs on the `BankOperations` boundary so `Main` (and later an API) never touches `Account`/`Customer` domain types.

**Architecture:** New `com.banking.dto` package of records plus a static `DtoMapper`. `BankingOperations` builds nothing itself: it receives validated request DTOs, calls the unchanged repositories, and maps results to response DTOs. Request-DTO compact constructors own input validation.

**Tech Stack:** Java (records, sealed interfaces, pattern `switch`), Maven, JUnit 5.10.2, Mockito 5.12.0 (`mockito-junit-jupiter`), SLF4J/Logback.

**Spec:** `docs/superpowers/specs/2026-12-08-dto-refactor-design.md`

## Global Constraints

- Package `com.banking.dto`; type names end in `DTO` (responses) or `Request` (requests), e.g. `AccountDTO`, `CreateCustomerRequest`.
- Repositories and domain models (`Account`, `CurrentAccount`, `SavingsAccount`, `Customer`, `Transaction`) are not modified.
- `AccountDTO` does not expose internal `accountId`; it has exactly `accountNumber, customerId, accountType, balance, createdAt` (`long, long, Account.AccountType, BigDecimal, Instant`).
- `CustomerDTO` has exactly `id, name, email, phone` (`long, String, String, String`).
- Validation throws `IllegalArgumentException` with today's exact messages:
  - `"Customer name is required."` (null/blank name)
  - `"Customer name must be 100 characters or fewer (got %d)."`
  - `"'%s' is not a valid email address (max 100 characters)."` — applies only when email is non-null and non-blank; regex `[^@\s]+@[^@\s]+\.[^@\s]+`, length ≤ 100
  - `"Phone must be 20 characters or fewer (got %d)."` — null phone allowed
  - `"Account type is required."`
  - `"Initial deposit must be zero or more."` (null or negative)
- `deposit`, `withdraw`, `transfer`, `getBalance`, `deleteAccount`, `deleteCustomer`, and `updateAccount(long, BigDecimal)` keep their current signatures.
- No Transaction DTO, no JSON/Bean Validation dependency, no new CLI features.
- `UpdateCustomerRequest` applies the same name/email/phone rules as `CreateCustomerRequest` (spec call #3).

## Review Focus

Failure modes the spec implies but a happy-path test would miss (each is pinned by a test in the named task):

1. Length boundaries: name 100 ok / 101 rejected, phone 20 ok / 21 rejected (Task 2).
2. Optional fields: null or blank email and null phone are accepted; null/blank name rejected (Task 2).
3. Initial deposit of exactly zero is accepted; negative and null rejected; null account type rejected (Task 2).
4. `DtoMapper` maps both `SavingsAccount` and `CurrentAccount` to the right `accountType`, and null in gives null out (Task 1).
5. In `Main`, bad user input must print an error, not crash: the request DTO must be constructed inside the `try` that catches `IllegalArgumentException` (Task 3).

---

### Task 1: Response DTOs and `DtoMapper`

**Files:**
- Create: `src/main/java/com/banking/dto/CustomerDTO.java`
- Create: `src/main/java/com/banking/dto/AccountDTO.java`
- Create: `src/main/java/com/banking/dto/DtoMapper.java`
- Test: `src/test/java/com/banking/dto/DtoMapperTest.java`

**Interfaces:**
- Produces:
  - `record CustomerDTO(long id, String name, String email, String phone)`
  - `record AccountDTO(long accountNumber, long customerId, Account.AccountType accountType, BigDecimal balance, Instant createdAt)`
  - `final class DtoMapper` with `static CustomerDTO toDTO(Customer c)` and `static AccountDTO toDTO(Account a)`; both return `null` for `null` input (keeps `Main`'s existing "was not created" null checks meaningful).

- [ ] **Step 1: Write the failing tests** in `DtoMapperTest` (plain JUnit, no mocks):
  - `toDTO_customer_copiesAllFields`: `new Customer(5L, "Ada", "ada@x.com", "555")` → `CustomerDTO` equal to `new CustomerDTO(5L, "Ada", "ada@x.com", "555")`.
  - `toDTO_savingsAccount_mapsTypeSavings`: `new SavingsAccount(1L, 1234567890L, 7L, new BigDecimal("150.00"), Instant.parse("2026-01-01T00:00:00Z"))` → `AccountDTO(1234567890L, 7L, SAVINGS, new BigDecimal("150.00"), same instant)`.
  - `toDTO_currentAccount_mapsTypeCurrent`: same with `CurrentAccount` → `accountType == CURRENT`.
  - `toDTO_nullInputs_returnNull`: both overloads (cast the `null` to `Customer` / `Account`) return `null`.
  - `accountDTO_doesNotExposeInternalAccountId`: `AccountDTO.class.getRecordComponents()` names equal `["accountNumber","customerId","accountType","balance","createdAt"]`.

- [ ] **Step 2: Run to verify failure**

Run: `mvn -q test -Dtest=DtoMapperTest`
Expected: compilation FAIL (`CustomerDTO`/`DtoMapper` do not exist).

- [ ] **Step 3: Implement the three types** with the signatures above. Derive `accountType` from the sealed subtype with a pattern `switch` over `Account` (`SavingsAccount -> SAVINGS`, `CurrentAccount -> CURRENT`); give `DtoMapper` a private constructor.

- [ ] **Step 4: Run to verify pass**

Run: `mvn -q test -Dtest=DtoMapperTest`
Expected: `Tests run: 5, Failures: 0, Errors: 0`.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/banking/dto src/test/java/com/banking/dto
git commit -m "feat: add response DTOs and DtoMapper"
```

---

### Task 2: Request DTOs with validation

**Files:**
- Create: `src/main/java/com/banking/dto/CreateCustomerRequest.java`
- Create: `src/main/java/com/banking/dto/UpdateCustomerRequest.java`
- Create: `src/main/java/com/banking/dto/CreateAccountRequest.java`
- Test: `src/test/java/com/banking/dto/RequestValidationTest.java`

**Interfaces:**
- Produces:
  - `record CreateCustomerRequest(String name, String email, String phone)`
  - `record UpdateCustomerRequest(long customerId, String name, String email, String phone)`
  - `record CreateAccountRequest(long customerId, Account.AccountType accountType, BigDecimal initialDeposit)`
  - All validate in compact constructors using the Global Constraints messages. Customer name/email/phone rules live in one package-private helper (e.g. `CustomerFieldRules.validate(name, email, phone)`) shared by both customer requests (DRY).

- [ ] **Step 1: Write the failing tests** in `RequestValidationTest` (use `assertThrows(IllegalArgumentException.class, ...)` and assert `getMessage()` equals the exact strings from Global Constraints):
  - Valid: `new CreateCustomerRequest("Ada", "ada@x.com", "555")` constructs; accessors return the inputs.
  - `name_null_or_blank_rejected` (`null`, `"  "`) → `"Customer name is required."` — for both `CreateCustomerRequest` and `UpdateCustomerRequest`.
  - `name_boundary`: 100 chars accepted; 101 chars → `"Customer name must be 100 characters or fewer (got 101)."`.
  - `phone_boundary`: 20 chars accepted; 21 → `"Phone must be 20 characters or fewer (got 21)."`; `null` phone accepted.
  - `email_optional`: `null` and `""` and `"   "` accepted.
  - `email_invalid`: `"not-an-email"` → `"'not-an-email' is not a valid email address (max 100 characters)."`; an otherwise valid email of 101 chars also rejected.
  - `createAccount_nullType_rejected` → `"Account type is required."`.
  - `createAccount_deposit`: `BigDecimal.ZERO` accepted; `new BigDecimal("-0.01")` and `null` → `"Initial deposit must be zero or more."`.

- [ ] **Step 2: Run to verify failure**

Run: `mvn -q test -Dtest=RequestValidationTest`
Expected: compilation FAIL (request types missing).

- [ ] **Step 3: Implement the three records and the shared helper.** Rule order for customers: name required → name length → email → phone (matches today's `createCustomer`). For `CreateAccountRequest`: type check first, then deposit.

- [ ] **Step 4: Run to verify pass**

Run: `mvn -q test -Dtest=RequestValidationTest`
Expected: all tests pass, `Failures: 0, Errors: 0`.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/banking/dto src/test/java/com/banking/dto
git commit -m "feat: add request DTOs with constructor validation"
```

---

### Task 3: Switch `BankOperations`, `BankingOperations`, and `Main` to DTOs

These three change together because the interface change breaks `Main`'s compilation.

**Files:**
- Modify: `src/main/java/com/banking/BankOperations.java`
- Modify: `src/main/java/com/banking/operations/BankingOperations.java` (replace inline validation in `createCustomer`/`createAccount`)
- Modify: `src/main/java/com/banking/Main.java` (`createAccountFlow`, `createCustomerFlow`; imports)
- Test: `src/test/java/com/banking/operations/BankingOperationsTest.java` (replace the disabled stubs for customer/account create/read/update; leave the money-movement stubs disabled)
- Test: `src/test/java/com/banking/MainTest.java` (implement the two create-flow stubs)

**Interfaces:**
- Consumes: Task 1 and Task 2 types.
- Produces (new `BankOperations` signatures; `BankingOperations` implements them):
  - `CustomerDTO createCustomer(CreateCustomerRequest request)`
  - `CustomerDTO updateCustomer(UpdateCustomerRequest request)`
  - `CustomerDTO getCustomerDetails(long customerId)`
  - `AccountDTO createAccount(CreateAccountRequest request)` (no checked exceptions, as today)
  - `AccountDTO getAccountDetails(long accountNumber) throws InvalidAccountException`
  - `AccountDTO updateAccount(long accountNumber, BigDecimal newBalance) throws InvalidAccountException`

- [ ] **Step 1: Write failing `BankingOperationsTest` tests.** Construct with the existing three-repository constructor using `@Mock CustomerRepository`, `@Mock AccountRepository`, `@Mock TransactionRepository` (Mockito 5 can mock these concrete classes; drop the unused JDBC mocks and the class-level `Connection` comment). Tests:
  - `createCustomer_delegatesToRepositoryAndReturnsDto`: stub `customers.create("Ada","ada@x.com","555")` → `Customer(5L,...)`; result equals `new CustomerDTO(5L,"Ada","ada@x.com","555")`.
  - `updateCustomer_delegatesAndReturnsDto`: stub `customers.update(5L,"Ada","ada@x.com","555")`.
  - `getCustomerDetails_returnsDto`: stub `customers.findById(5L)`.
  - `createAccount_delegatesAndReturnsDto`: stub `accounts.create(7L, SAVINGS, new BigDecimal("150.00"))` → a `SavingsAccount`; result is the matching `AccountDTO`.
  - `getAccountDetails_returnsDto` and `updateAccount_returnsDto` (stubs `findByNumber` / `updateBalance`).
  - `getAccountDetails_unknownAccount_propagatesInvalidAccount`: `findByNumber` throws `InvalidAccountException` → same exception propagates.
  - `createCustomer_invalidRequest_neverReachesRepository`: constructing `new CreateCustomerRequest("", null, null)` throws, and `verifyNoInteractions(customers)`.

- [ ] **Step 2: Write failing `MainTest` tests** for the two create flows. Drive through `Main.dispatch(Main.BANK_OP.CREATE_CUSTOMER, bank)` / `CREATE_ACCOUNT` with `InputUtility.setScanner(new Scanner("..."))` scripted input and the existing `@Mock BankOperations bank`; capture `System.out` to assert output; restore scanner and `System.out` in `@AfterEach`.
  - `createCustomer_callsBankCreateCustomer`: input `"Ada\nada@x.com\n555\n"`; `ArgumentCaptor<CreateCustomerRequest>` equals `new CreateCustomerRequest("Ada","ada@x.com","555")`; output contains `"Created:"` when the stub returns a `CustomerDTO`.
  - `createCustomer_invalidInput_printsErrorAndDoesNotCallBank`: input `"\n\n\n"` (blank name); output contains `"Failed to create customer: Customer name is required."`; `verifyNoInteractions(bank)`; no exception escapes.
  - `createAccount_callsBankCreateAccountWithParsedInput`: input `"7\nSAVINGS\n150.00\n"`; captured `CreateAccountRequest` equals `(7L, SAVINGS, new BigDecimal("150.00"))`. (`InputUtility` already re-prompts on bad enum/amount, so request validation errors for accounts can't be triggered via input; no separate invalid test.)

- [ ] **Step 3: Run to verify failure**

Run: `mvn -q test -Dtest='BankingOperationsTest,MainTest'`
Expected: compilation FAIL (old signatures).

- [ ] **Step 4: Implement the interface and `BankingOperations` changes** per the signatures above: delete the inline validation blocks (now owned by the request DTOs), pass request fields to the repository methods, and wrap every returned `Customer`/`Account` with `DtoMapper.toDTO`. Keep the existing logging calls.

- [ ] **Step 5: Implement the `Main` changes.** In both flows, build the request DTO **inside** the existing `try` so its `IllegalArgumentException` is caught and printed with the current messages (`"Error creating account: "` / `"Failed to create customer: "` + `describe(e)`); the variable printed after success is now the returned DTO. Remove now-unused `com.banking.model` imports/wildcard if nothing else in `Main` needs them, and add `com.banking.dto.*`.

- [ ] **Step 6: Run the full suite**

Run: `mvn -q test`
Expected: BUILD SUCCESS, `Failures: 0, Errors: 0` (remaining disabled stubs show as skipped).

- [ ] **Step 7: Confirm no domain leakage**

Run: `grep -n "com.banking.model" src/main/java/com/banking/Main.java src/main/java/com/banking/BankOperations.java`
Expected: the only remaining `model` reference is `Account.AccountType` (the enum is shared with the DTOs by design); no `Customer` or `Account` values are used as types in either file.

- [ ] **Step 8: Commit**

```bash
git add src docs
git commit -m "refactor: use DTOs at the BankOperations boundary"
```
