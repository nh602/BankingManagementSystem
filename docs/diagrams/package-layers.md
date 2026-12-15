# Package layers

Call chain between the application layers, taken from the actual `import com.banking.*`
statements. `Main` wires everything together at startup.

```mermaid
flowchart TB
    Main(["Main<br/><i>startup / wiring</i>"])
    cli["cli<br/><i>menus, console input, flow/</i>"]
    service["service<br/><i>BankService, DefaultBankService</i>"]
    repository["repository<br/><i>Customer / Account / Transaction repos</i>"]
    database["database<br/><i>connection/, jdbc/</i>"]

    Main --> cli --> service --> repository --> database
    Main -.->|"DBConnection::getConnection"| service
```

The shared types (`dto`, `model`, `exception`) are used across the layers, so they are listed
in a table instead of drawn as arrows.

| Package | Depends on | Role |
|---|---|---|
| `cli` | `service`, `dto`, `model`, `exception` | Console menus, input parsing, error reporting; `cli.flow` holds the per-feature flow classes |
| `service` | `repository`, `database`, `dto`, `exception` | `BankService` API; maps repository results to DTOs |
| `repository` | `database`, `model`, `exception` | SQL access and transactions for customers, accounts and the ledger |
| `database` | `model`, `exception` | `database.connection`: connection provider, `DBConnection`, transactions; `database.jdbc`: `Jdbc`, `Binder`, row mappers |
| `dto` | `model` | `dto.request`: request objects; `dto.validation`: field and amount rules; `dto.response`: response DTOs; `DtoMapper` at the root |
| `model` | `exception` | Immutable domain types: `Account`, `Customer`, `Transaction` |
| `exception` | none | Checked business errors and unchecked data/state errors |
