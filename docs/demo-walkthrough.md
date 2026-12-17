# 3-Minute Demo & Code Walkthrough Plan

**Total: ~3:00.** Live demo first (~1:30), code second (~1:30). Showing the behavior before the
code gives the audience something concrete to look for when you open the files.

## Before you present (not part of the 3 minutes)


- [ ] Make sure docker is open / Mysql is running
- [ ] Reset and seed: `mvn compile exec:java@seed -Dexec.args="--reset"`
- [ ] **Copy two account numbers from the seeder output.** Ideally one SAVINGS and one CURRENT.
  Note a balance for each (you can check with READ Account).
- [ ] Pick a savings account with a balance a little above 100, so the minimum-balance error is
  easy to trigger.
- [ ] Terminal ready with `mvn compile exec:java` already typed; font large.
- [ ] These tabs open in the editor, in order: `FundsFlows.java`, `TransactionRepository.java`,
  `Account.java`, `docs/diagrams/package-layers.md`.
- [ ] Do one full dry run with a timer. The demo is the part most likely to run long.

---

## Part 1: Live demo (0:00 - 1:30)

| Time | Action | What the audience sees | What to say |
|---|---|---|---|
| 0:00 | Run `mvn compile exec:java` | Main menu: Account Ops / Manage Funds / Customer Ops / Exit | "This is a console banking app in Java with MySQL. It manages customers, accounts, and money movement. I've pre-loaded demo data with a seeder." |
| 0:15 | Account Ops, then **LIST Accounts** | A list of seeded accounts with balances and types | "Two account types, savings and current. Savings must keep a minimum balance of 100; current can go to zero." |
| 0:30 | Manage Funds, then **TRANSFER Funds**: from the savings account, to the current account, a modest amount | `Transferred X from account A to account B.` | "A transfer touches two accounts. Both balance updates and both ledger entries have to succeed together, or none of them do. I'll show how that's done in the code." |
| 0:50 | **LIST Transactions** for the destination account | Newest entry is `TRANSFER_IN`, with a reference number | "Every money movement writes a ledger row. The two sides of a transfer share one reference number, so you can trace them." |
| 1:05 | **WITHDRAW** from the savings account, an amount that would drop it below 100 | `Error: Withdrawal would result in balance below minimum required balance of 100` | "Business rules are enforced, and the user gets a friendly message instead of a stack trace." |
| 1:20 | At an amount prompt, type `abc` or `-5` | Re-prompts immediately | "Input is validated field by field as it's typed." |
| 1:30 | Exit the app | | "Now let me show how that's built." |

**Fallback if the DB or app fails live:** skip straight to Part 2. You can say "the app is
backed by MySQL, which isn't cooperating, so I'll walk through the code." The code walkthrough
stands on its own.

---

## Part 2: Code walkthrough (1:30 - 2:45)

Move from the outside in, following the transfer you just ran.

### 1. `docs/diagrams/package-layers.md` (1:30 - 1:45)
**Show:** the layer diagram `Main -> cli -> service -> repository -> database`.

**Say:** "The code is layered. The CLI only talks to a service interface. The service talks to
repositories. Repositories are the only place SQL lives. Each layer only depends on the one
below it."

### 2. `cli/flow/FundsFlows.java`, `transfer()` (1:45 - 2:00)
**Show:** the `transfer()` method (about 10 lines).

**Say:** "This is what ran when I picked Transfer. It reads input, builds a `TransferRequest`,
and calls the service. It's wrapped in `ErrorReporter.run`, which turns exceptions into the
friendly messages you saw. The UI has no business logic in it."

### 3. `repository/TransactionRepository.java`, `transfer()` (line 74) (2:00 - 2:30)
**This is the core of the demo. Spend the most time here.**
**Show:** `transfer()`, pointing at these things in order:

1. `DbTransaction.begin(connections)` in try-with-resources
2. The two `lockByNumber` calls, using `Math.min` / `Math.max`
3. `from.withdraw(amount)` and `to.deposit(amount)`
4. The two `insertEntry` calls sharing one `reference`
5. `transaction.commit()`

**Say:**
- "Everything happens in one database transaction. If anything throws, closing the try block
  rolls back, so money can't be taken from one account without landing in the other."
- "`lockByNumber` uses `SELECT ... FOR UPDATE`, so two concurrent operations on the same account
  can't read stale balances."
- "I always lock the lower account number first. That means two opposite transfers, A to B and
  B to A, can't deadlock each other."

### 4. `model/Account.java` (line 19, line 74) (2:30 - 2:45)
**Show:** `sealed interface Account permits CurrentAccount, SavingsAccount`, then `withdraw()`.

**Say:** "Accounts are immutable. `withdraw` returns a new account, or throws if the balance would
go below that type's minimum. That's the rule that blocked my withdrawal earlier. It's a sealed
interface with two record implementations, so the compiler knows every account type."

---

## Wrap-up (2:45 - 3:00)

**Say:** "To summarize: a layered Java app on JDBC with transactional money movement, validated
input, and friendly errors. It has unit tests for every layer (`mvn test`), and the diagrams in
`docs/` describe the design. Happy to take questions."

---

## Cut list (if you're running long)

Drop in this order:
1. The invalid-input demo (`abc` / `-5`).
2. The `Account.java` stop. Mention the minimum-balance rule verbally instead.
3. The package diagram. Say the layering aloud while on `FundsFlows.java`.

**Do not cut** the transfer demo or the `TransactionRepository.transfer()` walkthrough. They are
the strongest parts of the project.

## If asked

| Question | Answer / where to look |
|---|---|
| How do you test without a database? | Repositories are tested with mocked JDBC (`src/test/.../support/JdbcMockTest.java`). The service takes its repositories through the constructor, so it can be tested with mocks. |
| Why a service layer? | It lets the CLI depend on an interface (`BankService`), so the UI could be swapped for a web API without touching the repositories. |
| How do you avoid SQL injection? | All SQL is parameterized through the `Jdbc` helper and `Binder` (`database/jdbc/`). |
| Why random account numbers? | Customer-facing numbers (`account_number`) are separate from the internal auto-increment keys (`account_id`) used by foreign keys. See `schema.sql`. |
| What's in `docs/diagrams/`? | Package layers, domain model, and a deposit sequence diagram. |
| What would you add next? | Authentication, an overdraft or interest rule on account types, a REST API on top of `BankService`. |
