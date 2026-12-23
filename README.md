# cp-ledger

Internal double-entry ledger service for the billing platform.

`cp-ledger` owns the `accounts` and `journal_lines` tables and exposes a small
REST surface consumed by the billing worker and the ops console. It is not
internet-facing; callers reach it through the internal mesh and sign requests
with the shared service key.

## Endpoints

| Method | Path                            | Purpose                                  |
|--------|---------------------------------|------------------------------------------|
| GET    | `/api/v1/accounts/search`       | Type-ahead account search (`tenant`, `q`) |
| GET    | `/api/v1/accounts/{code}`       | Exact account lookup by code             |
| POST   | `/api/v1/accounts/entries`      | Post a balanced journal entry (signed)   |
| POST   | `/api/v1/accounts/operators/password` | Rotate an operator password        |
| GET    | `/api/v1/reports/download`      | Download a generated report by file name |
| GET    | `/api/v1/reports/published`     | Fetch a standard published report        |
| POST   | `/api/v1/reports/statements`    | Ingest the partner statement XML feed    |
| GET    | `/api/v1/reports/healthz`       | Readiness probe                          |

## Running locally

```sh
mvn clean package
java -jar target/cp-ledger.jar
```

The service reads its database settings from `src/main/resources/application.properties`.
Point `ledger.db.host` at a local Postgres 15 with the `ledger` database created.

## Building the image

```sh
docker build -t cp-ledger:dev .
docker run --rm -p 8085:8085 cp-ledger:dev
```

## Layout

```
src/main/java/com/codepure/ledger
├── LedgerApplication.java          # Spring Boot entry point + DataSource bean
├── controller/AccountController.java
├── controller/ReportController.java
├── service/LedgerService.java      # plain JDBC data access
├── util/CryptoUtil.java            # hashing + request signing
└── model/Account.java
```

## Notes

- Queries in `LedgerService` are plain JDBC on purpose - the ledger reads are hot
  and an ORM round-trip showed up in profiling.
- The partner statement feed is XML; the parser lives in `ReportController`.
- Report files are written to `/var/lib/cp-ledger/reports` by the nightly job.
