# OFDH application

SaigonBite Online Food Delivery Hub Platform. Java 21, Spring Boot 4.1.2, Thymeleaf, PostgreSQL 16.

Status: project skeleton only. No use case is implemented yet.

## Setup on macOS

```bash
brew install openjdk@21 postgresql@16
```

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
```

```bash
/opt/homebrew/opt/postgresql@16/bin/pg_ctl -D /opt/homebrew/var/postgresql@16 -l /opt/homebrew/var/log/postgresql@16.log start
```

```bash
/opt/homebrew/opt/postgresql@16/bin/createdb saigonbite
```

## Run

```bash
./mvnw test
```

```bash
./mvnw spring-boot:run
```

Then open http://localhost:8080.

The database connection uses `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. Without them it uses the local `saigonbite` database with your macOS user name and no password.
