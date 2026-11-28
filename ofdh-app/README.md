# OFDH application (Sprint 2 increment)

SaigonBite Online Food Delivery Hub Platform, Team G12 (523H0009). Java 21, Spring Boot 4.1.2, Thymeleaf,
Spring Data JPA + JDBC, PostgreSQL 16 (H2 in PostgreSQL mode for the demo).

| Use case | Role to sign in as | Page |
|---|---|---|
| UC1 Place an order | Customer (Nguyen Minh Anh, Emma Wilson) | `/customer/order` |
| S1 Kitchen handling (support flow) | Kitchen (Do Van Nam, Q1 Hub) | `/kitchen` |
| UC2 Deliver an order | Shipper (Nguyen Van Hung, Le Thanh Son) | `/shipper` |
| UC3 Manage hubs and kitchen capacity | Admin (Tran Quoc Bao) | `/admin/hubs` |
| UC4 Produce management reports | Manager (Pham Thu Ha) | `/manager/reports` |

## 1. Quick start (no database to install)

Needs a JDK 21 or newer (`java -version`). Maven is downloaded by the wrapper.

```bash
cd ofdh-app
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

Open http://localhost:8080 and choose an account. The default profile creates an in-memory H2 database from
`src/main/resources/db/02_create_tables.sql` and `03_sample_data.sql` at every start, so each run begins from the same
data. Stop with Ctrl+C.

To build and run the jar instead:

```bash
./mvnw clean package
java -jar target/ofdh-app-0.3.0.jar
```

## 2. Run the tests (T-01 to T-17)

```bash
./mvnw test
```

29 tests: the 18 test cases T-01 to T-17 (T-02 has a COD and a card variant), the integration scenario IT-01, role
checks (NFR2) and domain unit tests. Reports: `target/surefire-reports/`.

## 3. Run on PostgreSQL 16 (profile `postgres`)

```bash
brew install postgresql@16            # or the installer from postgresql.org
brew services start postgresql@16
psql -d postgres -f src/main/resources/db/01_create_database.sql
PGPASSWORD=ofdh_demo psql -h localhost -U ofdh_app -d saigonbite -f src/main/resources/db/02_create_tables.sql
PGPASSWORD=ofdh_demo psql -h localhost -U ofdh_app -d saigonbite -f src/main/resources/db/03_sample_data.sql
SPRING_PROFILES_ACTIVE=postgres ./mvnw spring-boot:run
```

The connection can be changed with `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. With `DB_INIT=always` the application
recreates the tables and sample data itself; the test suite also passes on PostgreSQL with
`SPRING_PROFILES_ACTIVE=postgres DB_INIT=always ./mvnw test`.

## 4. Demo data and rules

* Times are Asia/Ho_Chi_Minh. The history covers 2 to 28 November 2026; the open kitchen and shipper work is placed
  33 to 55 minutes before the application starts.
* Q3 Hub is full (4 of 4 active orders) and is shown as Busy; Thu Duc Hub is archived but appears in reports.
* Vouchers: `SAVE10` (10 %, max 20,000 VND, min 50,000), `WELCOME20K` (20,000 VND, min 100,000), `OCTOBER5` (expired).
* Mock payment gateway: any card or wallet number is approved except one that ends in `0002`.
* Pricing (A-02 to A-04) is configuration in `application.yml` under `ofdh.pricing`.

## 5. Layout

```
src/main/java/com/saigonbite/ofdh/
  view/        boundary classes (Spring MVC controllers) and CsvExporter
  controller/  use case controllers: PlaceOrderController, DeliveryController, HubAdminController, ReportController
  domain/      entities, PricingPolicy, ReportBuilder, reports, enums of the state machines
  dataaccess/  Spring Data repositories, JdbcReportQueryDao (SQL), DistanceProvider, PaymentGateway
  config/      clock and role check
src/main/resources/db/  01_create_database.sql, 02_create_tables.sql, 03_sample_data.sql
src/main/resources/templates/  Thymeleaf pages
```

Known limits of this increment: the demo sign-in has no password (Spring Security is planned for Sprint 3); the support
flows S2 to S4 (registration, reference data screens, cancellation, complaints and refunds, archiving) are not built yet.
