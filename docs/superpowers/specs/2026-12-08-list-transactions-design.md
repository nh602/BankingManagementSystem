# List Transactions for an Account — Design (approved)

**Intent:** Manage Funds can move money but can't show history. Let a user list the ledger entries for an account.

**Goals:** "LIST Transactions" entry in the Manage Funds menu; prompts for account number; prints date, type, amount, reference per entry, newest first; "No transactions found." when empty; unknown account reports the usual `InvalidAccountException` error.

**Non-goals:** paging, date filters, showing transfer counterparty.

**Approaches:** One sensible way — follow the existing layering (repository → service → CLI). Alternatives (querying from CLI/service directly) break that layering.

**Design**
- `Transaction` gains `createdAt` (`LocalDateTime`); `RowMappers` gets a transaction mapper.
- `TransactionRepository.findByAccountNumber(long)`: looks up the account (throws `InvalidAccountException`), returns entries ordered by `created_at DESC, transaction_id DESC`.
- `TransactionDTO` + `DtoMapper.toDTO(Transaction)`.
- `BankService.listTransactions(long)` implemented in `DefaultBankService`.
- `FundsFlows.listTransactions()` + menu entry in `MainMenu`.
- Tests first, following existing patterns in the repository, service and CLI tests.

**Calls made by me:** adding `createdAt` to the model; newest-first ordering; output format.
