# Package layers

Call chain between the application layers, taken from the actual `import com.banking.*`
statements. `Main` wires everything together at startup.

```mermaid
flowchart TB
    Main(["Main<br/><i>startup / wiring</i>"])
    cli["cli<br/><i>menus, flows, console input</i>"]
    service["service<br/><i>BankService, DefaultBankService</i>"]
    repository["repository<br/><i>Customer / Account / Transaction repos</i>"]
    database["database<br/><i>Jdbc, DbTransaction, DBConnection</i>"]

    Main --> cli --> service --> repository --> database
    Main -.->|"DBConnection::getConnection"| service
```

The shared types (`dto`, `model`, `exception`) are used across the layers, so they are listed
in a table instead of drawn as arrows.

| Package | Depends on | Role |
|---|---|---|
| `cli` | `service`, `dto`, `model`, `exception` | Console menus, flow classes, input parsing, error reporting |
| `service` | `repository`, `database`, `dto`, `exception` | `BankService` API; maps repository results to DTOs |
| `repository` | `database`, `model`, `exception` | SQL access and transactions for customers, accounts and the ledger |
| `database` | `model`, `exception` | JDBC helpers, connection provider, row mappers, transactions |
| `dto` | `model` | Request objects (with validation) and response DTOs |
| `model` | `exception` | Immutable domain types: `Account`, `Customer`, `Transaction` |
| `exception` | none | Checked business errors and unchecked data/state errors |
