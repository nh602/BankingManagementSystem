# List All Accounts — Design (approved)

**Intent:** Accounts can only be read one at a time by number. Let a user list every account.

**Goals:** "LIST Accounts" as the last entry of Account Ops; prints one account per line; "No accounts found." when empty.

**Non-goals:** paging, filtering by customer/type, totals.

**Approaches:** One sensible way — follow the existing `listCustomers` layering (repository → service → CLI). Querying from the CLI/service directly would break that layering.

**Design**
- `AccountRepository.findAll()`: `SELECT * FROM account ORDER BY account_number`, via `Jdbc.queryList` and `RowMappers.ACCOUNT`.
- `BankService.listAccounts()` returns `List<AccountDTO>`; implemented in `DefaultBankService` with `DtoMapper::toDTO`.
- `AccountFlows.list()` prints each DTO, or "No accounts found.".
- `MainMenu`: new entry "LIST Accounts" in the account menu (so "Go back" moves from 5 to 6).
- Tests first, following the `listCustomers` tests.

**Calls made by me:** ordering by account number; output format mirrors LIST Customers.
