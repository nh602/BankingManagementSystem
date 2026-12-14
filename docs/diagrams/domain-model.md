# Domain model

`Account` is a sealed interface with two record implementations. Balance changes return a new
immutable instance (`withBalance`) and the caller persists it.

```mermaid
classDiagram
    direction TB

    class Account {
        <<sealed interface>>
        +accountId() long
        +accountNumber() long
        +customerId() long
        +balance() BigDecimal
        +accountType() AccountType
        +createdAt() Instant
        +withBalance(BigDecimal) Account
        +deposit(BigDecimal) Account
        +withdraw(BigDecimal) Account
        +of(...) Account$
    }

    class AccountType {
        <<enumeration>>
        SAVINGS
        CURRENT
        +minimumBalance() BigDecimal
        +requireMinimum(BigDecimal) void
    }

    class SavingsAccount {
        <<record>>
    }

    class CurrentAccount {
        <<record>>
    }

    class Customer {
        <<record>>
        +long id
        +String name
        +String email
        +String phone
    }

    class Transaction {
        <<record>>
        +long transactionId
        +long accountId
        +TransactionType transactionType
        +BigDecimal amount
        +long transactionReference
        +Instant createdAt
    }

    class TransactionType {
        <<enumeration>>
        DEPOSIT
        WITHDRAW
        TRANSFER_OUT
        TRANSFER_IN
        OPENING_DEPOSIT
    }

    Account <|.. SavingsAccount
    Account <|.. CurrentAccount
    Account --> AccountType : accountType
    Transaction --> TransactionType : transactionType
    Account "*" --> "1" Customer : customerId
    Transaction "*" --> "1" Account : accountId
```
