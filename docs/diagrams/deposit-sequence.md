# Deposit walk-through

What happens when a user deposits money. The same shape applies to withdraw; transfer is similar
but locks both accounts inside one transaction.

```mermaid
sequenceDiagram
    actor User
    participant F as FundsFlows
    participant E as ErrorReporter
    participant S as DefaultBankService
    participant T as TransactionRepository
    participant A as AccountRepository
    participant D as DbTransaction
    participant DB as Database

    User->>F: choose "Deposit"
    F->>E: run(action)
    E->>F: action.run()
    F->>User: prompt account number and amount
    User-->>F: number, amount
    F->>F: new DepositRequest(number, amount)<br/>(validates amount > 0)
    F->>S: deposit(request)
    S->>T: deposit(accountNumber, amount)
    T->>D: begin(connections)
    D->>DB: open connection, autocommit off
    T->>A: lockByNumber(conn, accountNumber)
    A->>DB: SELECT ... FOR UPDATE
    DB-->>A: account row
    A-->>T: Account
    T->>T: account.deposit(amount)<br/>returns new Account
    T->>A: saveBalance(conn, updated)
    A->>DB: UPDATE account balance
    T->>DB: INSERT ledger entry (DEPOSIT)
    T->>D: commit()
    D->>DB: COMMIT
    T-->>S: done
    S-->>F: done
    F->>User: "Deposited ..."

    alt InvalidAccountException / IllegalArgumentException
        E->>User: "Error: ..." (friendly message)
    else DataAccessException
        E->>User: "database unavailable" (details logged)
    end
```

> If anything throws before `commit()`, `DbTransaction.close()` rolls the transaction back, so
> the balance update and the ledger entry succeed or fail together. `lockByNumber` uses
> `SELECT ... FOR UPDATE`, so concurrent changes to the same account wait their turn.
