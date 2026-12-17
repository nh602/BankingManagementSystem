# Full project UML

Every class in `src/main`, grouped by layer. Layers run top to bottom: CLI, service, repository,
database, with the domain, DTO and exception packages beside them. Members shown are the public
API; private helpers and constants are omitted. Dashed arrows are "uses", solid arrows with a
diamond or plain head are fields or inheritance.

```mermaid
classDiagram
    direction TB

    %% ───────────────────────── Entry points ─────────────────────────
    namespace entry {
        class Main {
            +main(String[]) void$
            +checkDatabase(ConnectionProvider) boolean$
            +run(Menu) void$
        }
        class DemoDataSeeder {
            +main(String[]) void$
            +reset() void$
            +seed(BankService) void$
        }
    }

    %% ───────────────────────── CLI layer ─────────────────────────
    namespace cli {
        class MainMenu {
            +create(BankService) Menu$
        }
        class Menu {
            +Menu(entries, backLabel)
            +runOnce() boolean
        }
        class MenuEntry {
            <<record>>
            +String label
            +Runnable action
        }
        class ConsoleInput {
            <<utility>>
            +setScanner(Scanner) void$
            +getInput(String) String$
            +getValidatedInput(String, Consumer) String$
            +getIntInput(String) int$
            +getLongInput(String) long$
            +getMoneyInput(String) BigDecimal$
            +getPositiveMoneyInput(String) BigDecimal$
            +getNonNegativeMoneyInput(String) BigDecimal$
            +getEnumInput(String, Class~E~) E$
        }
        class ConsoleOutput {
            <<utility>>
            +println(String) void$
            +printAll(List~String~) void$
            +account(String, AccountDTO) String$
            +customer(String, CustomerDTO) String$
            +transaction(String, TransactionDTO) String$
        }
        class ErrorReporter {
            <<utility>>
            +run(BankAction) void$
            +describe(Throwable) String$
        }
        class BankAction {
            <<interface>>
            +run() void
        }
    }

    namespace cli_flow {
        class AccountFlows {
            -BankService bank
            +create() void
            +read() void
            +update() void
            +delete() void
            +list() void
        }
        class CustomerFlows {
            -BankService bank
            +create() void
            +read() void
            +update() void
            +delete() void
            +list() void
        }
        class FundsFlows {
            -BankService bank
            +deposit() void
            +withdraw() void
            +transfer() void
            +listTransactions() void
            +listAllTransactions() void
        }
    }

    %% ───────────────────────── Service layer ─────────────────────────
    namespace service {
        class BankService {
            <<interface>>
            +createAccount(CreateAccountRequest) AccountDTO
            +deleteAccount(long) void
            +updateAccount(UpdateAccountBalanceRequest) AccountDTO
            +getAccountDetails(long) AccountDTO
            +listAccounts() List~AccountDTO~
            +deposit(DepositRequest) void
            +withdraw(WithdrawRequest) void
            +transfer(TransferRequest) void
            +listTransactions(long) List~TransactionDTO~
            +listAllTransactions() List~TransactionDTO~
            +getBalance(long) BigDecimal
            +createCustomer(CreateCustomerRequest) CustomerDTO
            +deleteCustomer(long) void
            +updateCustomer(UpdateCustomerRequest) CustomerDTO
            +getCustomerDetails(long) CustomerDTO
            +listCustomers() List~CustomerDTO~
        }
        class DefaultBankService {
            -CustomerRepository customers
            -AccountRepository accounts
            -TransactionRepository transactions
            +DefaultBankService(ConnectionProvider)
        }
    }

    %% ───────────────────────── Repository layer ─────────────────────────
    namespace repository {
        class CustomerRepository {
            -ConnectionProvider connections
            +create(String, String, String) Customer
            +update(long, String, String, String) Customer
            +delete(long) void
            +findById(long) Customer
            +findAll() List~Customer~
        }
        class AccountRepository {
            -ConnectionProvider connections
            +create(long, AccountType, BigDecimal) Account
            +updateBalance(long, BigDecimal) Account
            +delete(long) void
            +findByNumber(long) Account
            +findAll() List~Account~
            +getBalance(long) BigDecimal
        }
        class TransactionRepository {
            -ConnectionProvider connections
            +deposit(long, BigDecimal) void
            +withdraw(long, BigDecimal) void
            +transfer(long, long, BigDecimal) void
            +findByAccountNumber(long) List~Transaction~
            +findAll() List~Transaction~
        }
        class NumberGenerator {
            <<utility>>
            +generate() long$
        }
    }

    %% ───────────────────────── Database layer ─────────────────────────
    namespace database {
        class ConnectionProvider {
            <<interface>>
            +getConnection() Connection
        }
        class DBConnection {
            <<utility>>
            +getConnection() Connection$
        }
        class DbTransaction {
            -Connection conn
            -boolean committed
            +begin(ConnectionProvider) DbTransaction$
            +connection() Connection
            +commit() void
            +close() void
        }
        class Jdbc {
            <<utility>>
            +queryOne(conn, sql, binder, mapper) T$
            +queryList(conn, sql, binder, mapper) List~T~$
            +executeUpdate(conn, sql, binder) int$
            +isDuplicateKey(SQLException) boolean$
            +isForeignKeyViolation(SQLException) boolean$
            +isReferencedRowViolation(SQLException) boolean$
            +translate(SQLException, String) DataAccessException$
        }
        class Binder {
            <<interface>>
            +bind(PreparedStatement) void
        }
        class RowMapper~T~ {
            <<interface>>
            +mapRow(ResultSet) T
        }
        class RowMappers {
            <<utility>>
            +RowMapper~Customer~ CUSTOMER$
            +RowMapper~Account~ ACCOUNT$
            +RowMapper~Transaction~ TRANSACTION$
        }
    }

    %% ───────────────────────── Domain model ─────────────────────────
    namespace model {
        class Account {
            <<sealed interface>>
            +accountId() long
            +accountNumber() long
            +customerId() long
            +balance() BigDecimal
            +accountType() AccountType
            +createdAt() Instant
            +minimumBalance() BigDecimal
            +withBalance(BigDecimal) Account
            +deposit(BigDecimal) Account
            +withdraw(BigDecimal) Account
            +overrideBalance(BigDecimal) Account
            +of(type, fields) Account$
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
            ADJUSTMENT_UP
            ADJUSTMENT_DOWN
        }
    }

    %% ───────────────────────── DTOs ─────────────────────────
    namespace dto {
        class DtoMapper {
            <<utility>>
            +toDTO(Customer) CustomerDTO$
            +toDTO(Account) AccountDTO$
            +toDTO(Transaction) TransactionDTO$
        }
        class AmountRules {
            <<utility>>
            +requirePositive(BigDecimal) void$
            +requireMoneyFormat(BigDecimal) void$
        }
        class CustomerFieldRules {
            <<utility>>
            +validate(String, String, String) void$
            +validateName(String) void$
            +validateEmail(String) void$
            +validatePhone(String) void$
            +blankToNull(String) String$
        }
    }

    namespace dto_request {
        class CreateCustomerRequest {
            <<record>>
            +String name
            +String email
            +String phone
        }
        class UpdateCustomerRequest {
            <<record>>
            +long customerId
            +String name
            +String email
            +String phone
        }
        class CreateAccountRequest {
            <<record>>
            +long customerId
            +AccountType accountType
            +BigDecimal initialDeposit
        }
        class UpdateAccountBalanceRequest {
            <<record>>
            +long accountNumber
            +BigDecimal newBalance
        }
        class DepositRequest {
            <<record>>
            +long accountNumber
            +BigDecimal amount
        }
        class WithdrawRequest {
            <<record>>
            +long accountNumber
            +BigDecimal amount
        }
        class TransferRequest {
            <<record>>
            +long fromAccountNumber
            +long toAccountNumber
            +BigDecimal amount
        }
    }

    namespace dto_response {
        class CustomerDTO {
            <<record>>
            +long id
            +String name
            +String email
            +String phone
        }
        class AccountDTO {
            <<record>>
            +long accountNumber
            +long customerId
            +AccountType accountType
            +BigDecimal balance
            +Instant createdAt
        }
        class TransactionDTO {
            <<record>>
            +TransactionType transactionType
            +BigDecimal amount
            +long transactionReference
            +Instant createdAt
        }
    }

    %% ───────────────────────── Exceptions ─────────────────────────
    namespace exception {
        class InvalidAccountException {
            <<checked>>
        }
        class InsufficientBalanceException {
            <<checked>>
        }
        class InvalidCustomerException {
            +noSuchCustomer(long) InvalidCustomerException$
        }
        class DuplicateCustomerException
        class AccountNotEmptyException
        class DataAccessException
    }

    namespace java_lang {
        class Exception {
            <<JDK>>
        }
        class IllegalStateException {
            <<JDK>>
        }
        class RuntimeException {
            <<JDK>>
        }
    }

    %% ═════════════════ Relationships ═════════════════

    %% Entry points
    Main ..> MainMenu : builds menus
    Main ..> DefaultBankService : creates
    Main ..> DBConnection : getConnection
    DemoDataSeeder ..> DefaultBankService : creates
    DemoDataSeeder ..> BankService : seeds via

    %% CLI composition
    MainMenu ..> Menu : creates
    Menu *-- MenuEntry : entries (Menu.Entry)
    MainMenu ..> AccountFlows : wires
    MainMenu ..> CustomerFlows : wires
    MainMenu ..> FundsFlows : wires
    ErrorReporter ..> BankAction

    AccountFlows --> BankService
    CustomerFlows --> BankService
    FundsFlows --> BankService
    AccountFlows ..> ConsoleInput
    CustomerFlows ..> ConsoleInput
    FundsFlows ..> ConsoleInput
    AccountFlows ..> ConsoleOutput
    CustomerFlows ..> ConsoleOutput
    FundsFlows ..> ConsoleOutput
    AccountFlows ..> ErrorReporter
    CustomerFlows ..> ErrorReporter
    FundsFlows ..> ErrorReporter
    ConsoleOutput ..> AccountDTO
    ConsoleOutput ..> CustomerDTO
    ConsoleOutput ..> TransactionDTO

    %% Service
    BankService <|.. DefaultBankService
    DefaultBankService --> CustomerRepository
    DefaultBankService --> AccountRepository
    DefaultBankService --> TransactionRepository
    DefaultBankService ..> DtoMapper
    BankService ..> CreateCustomerRequest
    BankService ..> UpdateCustomerRequest
    BankService ..> CreateAccountRequest
    BankService ..> UpdateAccountBalanceRequest
    BankService ..> DepositRequest
    BankService ..> WithdrawRequest
    BankService ..> TransferRequest

    %% Repository
    CustomerRepository --> ConnectionProvider
    AccountRepository --> ConnectionProvider
    TransactionRepository --> ConnectionProvider
    CustomerRepository ..> Jdbc
    AccountRepository ..> Jdbc
    TransactionRepository ..> Jdbc
    AccountRepository ..> DbTransaction
    TransactionRepository ..> DbTransaction
    AccountRepository ..> NumberGenerator
    TransactionRepository ..> NumberGenerator
    CustomerRepository ..> RowMappers
    AccountRepository ..> RowMappers
    TransactionRepository ..> RowMappers
    CustomerRepository ..> Customer
    AccountRepository ..> Account
    TransactionRepository ..> Transaction

    %% Database
    DbTransaction --> ConnectionProvider
    Jdbc ..> Binder
    Jdbc ..> RowMapper
    RowMappers ..> RowMapper : implements lambdas of
    DBConnection ..> ConnectionProvider : method ref satisfies

    %% Domain
    Account <|.. SavingsAccount
    Account <|.. CurrentAccount
    Account --> AccountType
    Transaction --> TransactionType
    Account "*" --> "1" Customer : customerId
    Transaction "*" --> "1" Account : accountId

    %% DTO mapping and validation
    DtoMapper ..> CustomerDTO
    DtoMapper ..> AccountDTO
    DtoMapper ..> TransactionDTO
    CreateCustomerRequest ..> CustomerFieldRules
    UpdateCustomerRequest ..> CustomerFieldRules
    CreateAccountRequest ..> AmountRules
    UpdateAccountBalanceRequest ..> AmountRules
    DepositRequest ..> AmountRules
    WithdrawRequest ..> AmountRules
    TransferRequest ..> AmountRules

    %% Exceptions
    Exception <|-- InvalidAccountException
    Exception <|-- InsufficientBalanceException
    IllegalStateException <|-- InvalidCustomerException
    IllegalStateException <|-- DuplicateCustomerException
    IllegalStateException <|-- AccountNotEmptyException
    RuntimeException <|-- DataAccessException
    RuntimeException <|-- IllegalStateException
    Jdbc ..> DataAccessException : translates SQLException to
    Account ..> InsufficientBalanceException : throws
    AccountRepository ..> InvalidAccountException : throws
    TransactionRepository ..> InvalidAccountException : throws
    ErrorReporter ..> InvalidAccountException : handles
    ErrorReporter ..> InsufficientBalanceException : handles
```
