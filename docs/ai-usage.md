# How AI Was Used in This Project

This project was built with Claude Code as a pair-programming partner. I set the direction and made the design decisions. Claude handled the repetitive refactors, the boilerplate, and the first draft of tests. I reviewed every change before it was committed.

The sections below show five representative uses. Each has real code from this repo's git history and a sample prompt that would get a good result.

1. [Migrating to DTOs](#1-migrating-to-dtos)
2. [Adding logging](#2-adding-logging)
3. [Adding test cases](#3-adding-test-cases)
4. [Requesting a review and summarizing architecture changes](#4-requesting-a-review)
5. [Adding Javadoc for readability](#5-adding-javadoc)

---

## 1. Migrating to DTOs

**Goal:** Stop exposing `Account` and `Customer` model objects across the `BankOperations` boundary. Callers should send request records and get back read-only DTOs. Input validation moves out of the service and into the request constructors.

Commits: `6456920` (response DTOs and `DtoMapper`), `48d6091` (request DTOs), `9eb3cc4` (switch the boundary).

### Before

The interface took loose primitives and returned model objects:

```java
public interface BankOperations {
    public Account createAccount(long customerId, Account.AccountType accountType, BigDecimal initialDeposit);
    public Account updateAccount(long accountNumber, BigDecimal newBalance)
        throws InvalidAccountException;
    ...
    public Customer createCustomer(String name, String email, String phone);
    public Customer updateCustomer(long customerId, String name, String email, String phone);
    public Customer getCustomerDetails(long customerId);
}
```

The implementation did its own validation and returned the model directly:

```java
@Override
public Customer createCustomer(String name, String email, String phone) {
    if (name == null || name.isBlank()) {
        throw new IllegalArgumentException("Customer name is required.");
    }
    if (name.length() > 100) {
        throw new IllegalArgumentException("Customer name must be 100 characters or fewer (got %d)."
            .formatted(name.length()));
    }
    if (email != null && !email.isBlank()
            && (email.length() > 100 || !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))) {
        throw new IllegalArgumentException("'%s' is not a valid email address (max 100 characters)."
            .formatted(email));
    }
    if (phone != null && phone.length() > 20) {
        throw new IllegalArgumentException("Phone must be 20 characters or fewer (got %d)."
            .formatted(phone.length()));
    }
    return customers.create(name, email, phone);
}

@Override
public Customer getCustomerDetails(long customerId) {
    return customers.findById(customerId);
}
```

### After

The interface takes request DTOs and returns response DTOs:

```java
public interface BankOperations {
    public AccountDTO createAccount(CreateAccountRequest request);
    public AccountDTO updateAccount(long accountNumber, BigDecimal newBalance)
        throws InvalidAccountException;
    ...
    public CustomerDTO createCustomer(CreateCustomerRequest request);
    public CustomerDTO updateCustomer(UpdateCustomerRequest request);
    public CustomerDTO getCustomerDetails(long customerId);
}
```

The implementation shrinks to mapping and delegation. Validation now lives in the request constructor, so an invalid request can't exist:

```java
@Override
public CustomerDTO createCustomer(CreateCustomerRequest request) {
    return DtoMapper.toDTO(customers.create(request.name(), request.email(), request.phone()));
}

@Override
public CustomerDTO getCustomerDetails(long customerId) {
    return DtoMapper.toDTO(customers.findById(customerId));
}
```

And the call site in `Main`:

```java
// before
Customer created = bank.createCustomer(name, email, phone);
// after
CustomerDTO created = bank.createCustomer(new CreateCustomerRequest(name, email, phone));
```

### Sample prompt

> Refactor the `BankOperations` interface and its `BankingOperations` implementation so they no longer expose the `Account` and `Customer` model classes.
>
> **Requirements**
> - Add immutable response DTOs (`AccountDTO`, `CustomerDTO`) as Java records in `com.banking.dto`, plus a `DtoMapper` with static `toDTO(...)` methods. Don't include fields callers don't need.
> - Add request records (`CreateAccountRequest`, `CreateCustomerRequest`, `UpdateCustomerRequest`). Each should validate in its compact constructor and throw `IllegalArgumentException` with the same messages the service uses today. Then delete the validation from `BankingOperations`.
> - Change every `BankOperations` method that currently takes more than two related primitives to take a request record, and every method that returns a model to return a DTO. Leave `deposit`/`withdraw`/`transfer` alone for now.
> - Update `Main` and any other callers.
>
> **Constraints**
> - Don't change the repository layer or the models.
> - Do it in small commits: response DTOs, then request DTOs, then the boundary switch.
> - Existing tests must still pass. Move the validation tests to the new request records, and add a `DtoMapperTest`.
> - Run `mvn test` after each commit and tell me what changed before moving on.
>
> Start by reading `BankOperations`, `BankingOperations`, and `Main`. Write a short plan and wait for me to approve it before you edit anything.

**Why it works:** it names the exact files and the package, says what moves where (validation → request constructors), says what stays untouched, sets the commit order, and ends with a verification step and a checkpoint.

---

## 2. Adding logging

**Goal:** Replace silent failures with real logging. Use SLF4J and Logback, write to a rolling file, and keep the console clean because the console is the menu UI. Commits: `833b570` (dependency and `logback.xml`), `2230d24` (log statements).

### Before

`DBConnection` failed without leaving any trace of why. A missing config file was just an exception, and the repositories had no record of what they did:

```java
public final class DBConnection {
    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = DBConnection.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in == null) throw new IllegalStateException("db.properties not found on classpath");
            PROPS.load(in);
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
    ...
}
```

### After

```java
public final class DBConnection {
    private static final Logger log = LoggerFactory.getLogger(DBConnection.class);
    private static final Properties PROPS = new Properties();

    static {
        try (InputStream in = DBConnection.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in == null) {
                log.error("db.properties not found on classpath");
                throw new IllegalStateException("db.properties not found on classpath");
            }
            PROPS.load(in);
        } catch (IOException e) {
            log.error("Failed to read db.properties", e);
            throw new ExceptionInInitializerError(e);
        }
    }
    ...
}
```

The repositories got levelled logging as well, with the account and amount as parameters:

```java
log.info("Created {} account {} for customer {}", accountType, accountNumber, customerId);
log.warn("Insufficient funds: withdrawal of {} from account {} rejected", amount, accountNumber);
log.debug("Rolling back {} on account {}", type, accountNumber);
log.error("Withdrawal failed for account {}", accountNumber, e);
```

Config in `src/main/resources/logback.xml` sends only `WARN` and above to stderr. Everything at `INFO` and above goes to a daily-rolling `logs/banking.log` that keeps 30 days:

```xml
<appender name="CONSOLE" class="ch.qos.logback.core.ConsoleAppender">
  <target>System.err</target>
  <filter class="ch.qos.logback.classic.filter.ThresholdFilter">
    <level>WARN</level>
  </filter>
  ...
</appender>
```

### Sample prompt

> Add logging to the banking app using SLF4J with Logback.
>
> **Setup**
> - Add `logback-classic` to `pom.xml`.
> - Create `src/main/resources/logback.xml`. The console is the interactive menu, so the console appender should go to `System.err` and only show `WARN` and above. A `RollingFileAppender` should write to `logs/banking.log`, roll daily, keep 30 days, and cap total size at 500MB. Both appenders use the same pattern, with timestamp, thread, level, and short logger name.
> - Make sure `logs/` is in `.gitignore`.
>
> **Where to log** (one `private static final Logger log` per class, parameterized messages only, no string concatenation)
> - `INFO`: successful state changes, such as an account or customer created or deleted, or a committed transaction.
> - `WARN`: rejected requests that are expected business outcomes, such as insufficient funds or a duplicate email.
> - `ERROR`: unexpected failures, including `SQLException`s and failed rollbacks. Pass the exception as the last argument so the stack trace is logged.
> - `DEBUG`: request received, retries, rollback start.
> - Cover `DBConnection` startup failures, the repositories, and the service facade.
>
> **Do not** log full customer details, emails, or phone numbers. Account numbers and amounts are fine.
>
> Don't change any behavior. Don't add a log call that changes control flow. Run `mvn test` when you're done and show me a sample of what `banking.log` looks like after one deposit.

---

## 3. Adding test cases

**Goal:** Cover `TransactionRepository.deposit` with mocked JDBC, including the failure paths. These tests come from `src/test/java/com/banking/repository/TransactionRepositoryTest.java` and extend a shared `JdbcMockTest` base class that provides the mocked `conn`, `ps`, and `rs`.

### The test cases

```java
@Test
void deposit_locksAccountAppliesModelSavesBalanceAndRecordsEntry() throws Exception {
    when(rs.next()).thenReturn(true);
    stubAccountRow("CURRENT", 1L, FROM, 7L, "100.00", CREATED);
    when(ps.executeUpdate()).thenReturn(1);

    repo.deposit(FROM, TEN);

    verify(conn).prepareStatement(contains("FOR UPDATE"));
    verify(conn).prepareStatement("UPDATE account SET balance = ? WHERE account_id = ?");
    verify(ps).setBigDecimal(1, new BigDecimal("110.00"));
    verify(ps).setLong(2, 1L);
    verify(conn).prepareStatement("INSERT INTO account_transaction (account_id, type, amount, transaction_reference) VALUES (?, ?, ?, ?)");
    verify(ps).setString(2, "DEPOSIT");
    verify(ps).setBigDecimal(3, TEN);
    InOrder order = inOrder(conn);
    order.verify(conn).setAutoCommit(false);
    order.verify(conn).commit();
    order.verify(conn).setAutoCommit(true);
    order.verify(conn).close();
    verify(conn, never()).rollback();
}

@Test
void deposit_unknownAccount_rollsBackAndThrowsInvalidAccount() throws Exception {
    when(rs.next()).thenReturn(false);

    assertThrows(InvalidAccountException.class, () -> repo.deposit(FROM, TEN));

    verify(conn, never()).prepareStatement(startsWith("UPDATE"));
    verify(conn, never()).prepareStatement(startsWith("INSERT"));
    verify(conn).rollback();
    verify(conn, never()).commit();
    verify(conn).setAutoCommit(true);
}

@Test
void deposit_sqlErrorWhileSaving_rollsBackAndIsWrappedAsDataAccessException() throws Exception {
    when(rs.next()).thenReturn(true);
    stubAccountRow("CURRENT", 1L, FROM, 7L, "100.00", CREATED);
    SQLException boom = sqlError(1);
    when(ps.executeUpdate()).thenThrow(boom);

    DataAccessException e = assertThrows(DataAccessException.class, () -> repo.deposit(FROM, TEN));

    assertTrue(e.getMessage().startsWith("Deposit failed"));
    assertSame(boom, e.getCause());
    verify(conn).rollback();
    verify(conn).setAutoCommit(true);
}

@Test
void deposit_rollbackAlsoFails_originalErrorKeptRollbackSuppressed() throws Exception {
    when(rs.next()).thenReturn(true);
    stubAccountRow("CURRENT", 1L, FROM, 7L, "100.00", CREATED);
    SQLException original = sqlError(1);
    SQLException rollbackFailure = sqlError(2);
    when(ps.executeUpdate()).thenThrow(original);
    org.mockito.Mockito.doThrow(rollbackFailure).when(conn).rollback();

    DataAccessException e = assertThrows(DataAccessException.class, () -> repo.deposit(FROM, TEN));

    assertSame(original, e.getCause());
    assertTrue(java.util.Arrays.asList(original.getSuppressed()).contains(rollbackFailure));
}

@Test
void deposit_connectionUnavailable_isWrappedAsDataAccessException() {
    SQLException boom = sqlError(1);
    TransactionRepository broken = new TransactionRepository(() -> { throw boom; });

    DataAccessException e = assertThrows(DataAccessException.class, () -> broken.deposit(FROM, TEN));

    assertTrue(e.getMessage().startsWith("Deposit failed"));
    assertSame(boom, e.getCause());
}
```

### Sample prompt

> Write JUnit 5 + Mockito tests for `TransactionRepository.deposit(long accountNumber, BigDecimal amount)` in `src/test/java/com/banking/repository/TransactionRepositoryTest.java`.
>
> Read `TransactionRepository`, `Jdbc`, `DbTransaction`, and the existing `JdbcMockTest` base class first. Reuse its mocked `conn`/`ps`/`rs` and its `stubAccountRow` helper. Don't add a real database or a new test dependency.
>
> **Cases to cover**
> 1. Happy path: locks the row with `FOR UPDATE`, saves the new balance, inserts a `DEPOSIT` ledger row, and commits. Verify the order `setAutoCommit(false)` → `commit` → `setAutoCommit(true)` → `close`, and that `rollback` is never called.
> 2. Unknown account: throws `InvalidAccountException`, rolls back, and never issues the `UPDATE` or `INSERT`.
> 3. `SQLException` while saving: rolls back and is wrapped in `DataAccessException`, with the original exception as the cause.
> 4. Rollback itself fails: the original exception stays the cause, and the rollback failure is added as suppressed.
> 5. Connection provider throws: wrapped in `DataAccessException`.
>
> **Conventions**
> - Name tests `method_condition_expectedResult`.
> - One behavior per test, with Arrange / Act / Assert separated by blank lines.
> - Use `assertThrows`, and check the message prefix and cause where relevant.
> - Use `BigDecimal` values, never `double`.
>
> Run `mvn -Dtest=TransactionRepositoryTest test` and paste the result. If a test fails, tell me whether the test or the production code is wrong before you change anything. Don't edit production code to make a test pass without asking me.

---

## 4. Requesting a review

### Sample prompt

> Review the work on this branch against `main` as a senior Java reviewer. Look at the diff plus the files it touches, and focus on the things that matter most for a JDBC banking app:
>
> 1. **Correctness of money handling.** Is `BigDecimal` used everywhere? Are scales and rounding consistent? Can a balance go below the minimum in any path?
> 2. **Atomicity and concurrency.** Is every multi-statement write inside one transaction, with rollback on failure and `autoCommit` restored? Are rows locked in a consistent order so transfers can't deadlock?
> 3. **Layering.** Does the CLI depend only on the service? Does the service depend only on repositories and DTOs? Does anything leak a model or a `SQLException` across a boundary?
> 4. **Error handling.** Are failures thrown as typed exceptions instead of returning `null`? Is anything swallowed? Is the original cause preserved?
> 5. **Logging.** Right levels, parameterized, no PII.
> 6. **Tests.** Which behaviors have no test? Are the mocks asserting behavior or just restating the implementation?
>
> **Output format:** a list grouped by severity (bug, risk, cleanup, nit). Each item gets a `file:line`, one sentence on what's wrong, and a suggested fix. Don't fix anything yet. Finish with a 5-bullet summary of the biggest risks. If you aren't sure something is a bug, say so instead of guessing.

### Summary of what changed during the project

The review items above reflect the priorities that drove the project's architecture changes. Here are the main ones, roughly in the order they happened:

- **Persistence moved out of the facade into repositories.** All SQL went into `AccountRepository`, `CustomerRepository`, and `TransactionRepository`. `BankingOperations` stopped being a pile of stubs and became a thin delegator. Each class now has one reason to change.
- **Shared JDBC plumbing.** `Jdbc` helpers, `RowMappers`, `Binder`, and `ConnectionProvider` replaced repeated try/catch/close boilerplate. Because the connection is injectable, the repositories can be unit-tested with Mockito.
- **Atomic money movement.** `DbTransaction` is an `AutoCloseable` that commits or rolls back. Deposit, withdraw, and transfer lock rows with `SELECT ... FOR UPDATE`, and transfers lock in a fixed order to avoid deadlocks.
- **Money rules belong to the model.** Minimum balance and override rules moved into `Account` and its subclasses. Repositories apply the model's rules instead of re-implementing them.
- **DTOs at the boundary.** Request records validate on construction. Response DTOs hide the models from callers.
- **Exceptions instead of `null`.** Lookups throw `InvalidAccountException` or `InvalidCustomerException`. Database failures are wrapped in `DataAccessException`.
- **Ledger accuracy.** The transfer ledger entry was split into `TRANSFER_OUT` and `TRANSFER_IN`, with a migration (`001_transaction_type_transfer_split.sql`).
- **Renamed and re-homed for clarity.** `BankingOperations` became `service.BankService` / `DefaultBankService`, `AccountNumberGenerator` became `repository.NumberGenerator`, and `InputUtility` became `cli.ConsoleInput`.
- **CLI cleanup.** The one big `Main` REPL was replaced by a data-driven `Menu` and `MainMenu`, with `CustomerFlows`, `AccountFlows`, and `FundsFlows`. Error display went into `ErrorReporter`.
- **Logging and tests.** Logback goes to a rolling file with a quiet console, and a Mockito suite now covers the repositories, JDBC helpers, CLI, and DTOs.

## 5. Adding Javadoc

**Goal:** Make the code easy to navigate and explain, so a question like "where do you handle result sets?" can be answered by opening one class and reading its header. Document the contracts other code depends on. Don't comment every method. Commit `327fa72` (comments only, no code changes).

### Before

`Jdbc.queryOne` had a one-line summary. It didn't say when the method returns `null`, who closes the connection, or what is thrown:

```java
/** Runs a query and maps the first row, or returns null if there are no rows. */
public static <T> T queryOne(ConnectionProvider connections, String sql, Binder binder,
        RowMapper<T> mapper, String errorMessage) {
```

`DbTransaction` explained nothing about how to use it, and `InvalidAccountException` had no comment at all.

### After

The class header says what the class is for and how its overloads differ, and each method states its contract:

```java
/**
 * JDBC helpers shared by the repositories. This is where PreparedStatements and
 * ResultSets are opened, read and closed; repositories supply only the SQL, a Binder
 * for the parameters and a RowMapper for the rows.
 *
 * <p>Every query and update comes in two flavours:
 * <ul>
 *   <li><b>ConnectionProvider overloads</b> open and close their own connection ...</li>
 *   <li><b>Connection overloads</b> run on a connection the caller owns, for use inside a
 *       DbTransaction. They never close it ...</li>
 * </ul>
 */

/**
 * Runs a query on its own connection and maps the first row.
 *
 * @return the mapped first row, or {@code null} if there are no rows (callers decide
 *         whether that is an error)
 * @throws DataAccessException if the query fails
 */
```

`DbTransaction` now shows the pattern in its header, and `BankService` lists which exceptions are checked and which are unchecked:

```java
/**
 * ...Use it in try-with-resources. Closing without a successful commit() rolls back:
 * <pre>{@code
 * try (DbTransaction tx = DbTransaction.begin(connections)) {
 *     // run statements on tx.connection()
 *     tx.commit();
 * }
 * }</pre>
 */
```

### Sample prompt

> Add Javadoc to the most important parts of this project so a new reader can find where things happen and what each piece promises. This is a **comments-only change**.
>
> **Scope** (in priority order)
> 1. `service/BankService` and `DefaultBankService`: the public contract of every operation.
> 2. `database/`: `Jdbc`, `DbTransaction`, `DBConnection`, `RowMappers`, `RowMapper`, `Binder`, `ConnectionProvider`.
> 3. `repository/`: `AccountRepository`, `TransactionRepository`, `CustomerRepository`.
> 4. `exception/`: any exception that has no comment.
>
> Skip `model/`, `dto/`, and `cli/`, and skip getters, records, and private helpers. Leave existing Javadoc alone unless it's wrong or leaves out something a caller needs.
>
> **What every comment must do**
> - **Class header:** say what the class is *for*, where it sits in the layering (CLI → service → repository → `Jdbc`), and what it deliberately doesn't do. A reader should be able to answer "where is X handled?" from the header alone.
> - **Public methods:** state the contract, not the implementation. That means what it returns (including `null` or an empty list), which ledger entries it writes, and who owns and closes the connection.
> - **`@throws`:** list each exception with the *condition* that triggers it. Say whether it's checked or unchecked. Don't write "if an error occurs".
> - **Non-obvious behaviour:** explain *why*. Examples are lock ordering in `transfer`, `FOR UPDATE`, the retry loop in `create`, and rollback-on-close in `DbTransaction`.
> - Add a short `{@code}` usage example only where the correct usage isn't obvious (`DbTransaction`).
>
> **Accuracy rules**
> - Read each method body before documenting it. Verify every claim against the code, such as minimum balances in `Account`, which exception is actually thrown, and what gets rolled back. If the code and your assumption disagree, trust the code.
> - If you find behaviour that looks like a bug, don't document it as intended. List it for me at the end.
> - Don't invent behaviour, and don't restate the method name (`/** Gets the id. */` is noise).
>
> **Style**
> - First sentence is a summary ending in a period. Use `{@link}` for types and `{@code}` for values and SQL. Use `<p>`, `<ul>` and `<pre>` only where they help.
> - Match the existing one-line `/** ... */` style where a single line is enough.
> - Don't change any code, imports, or formatting outside comments.
>
> **Verify**
> - Run `mvn test` (all tests must still pass) and `javadoc -Xdoclint:all` over `src/main/java`. There must be no *errors*, such as broken `{@link}` references or malformed HTML. Missing-`@param` style warnings are acceptable.
> - Commit as `docs: ...`, separate from any build changes, and stage only the files you changed.
> - End with a short list of files documented, anything you found that looks wrong, and anything you left out on purpose.

**Why it works:** it defines what "important" means and names the layers in order. It says what to skip, so the result isn't a wall of boilerplate. It tells Claude to document the contract rather than the implementation, and to check each claim against the code, because a wrong comment is worse than none. It also makes the change comments-only and gives a way to prove it with the tests and `javadoc`. To preview the output, run `mvn javadoc:javadoc` and open `target/reports/apidocs/index.html`.

---

## Working agreement

- I describe the goal, constraints, and what must not change. Claude reads the code first and proposes a plan.
- Changes land in small commits on a branch (`dto-refactor`, `arch-cleanup`, `list-accounts`, and others), and I merge after I've reviewed them.
- Tests run after every change. If a test fails, I decide whether the test or the code is wrong.
