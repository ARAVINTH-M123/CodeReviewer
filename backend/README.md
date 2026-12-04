# Backend

Spring Boot REST API using Spring Data JPA and PostgreSQL. Flyway manages the
PostgreSQL schema under `src/main/resources/db/migration`.

## Configuration

Copy `.env.example` to `.env` and set `DB_PASSWORD`, `JWT_SECRET`,
`SEED_ADMIN_EMAIL`, and `SEED_ADMIN_PASSWORD`. The application imports `.env`
when launched with `backend/` as the working directory. Do not commit `.env`.

For the GitHub App integration, set `GITHUB_APP_ID`, `GITHUB_APP_CLIENT_ID`,
`GITHUB_APP_SLUG`, and `GITHUB_APP_INSTALLATION_URL`. Keep the private key out
of Git; local development can use the `classpath:` path in `.env.example`, while
production should use a protected external file path or secret manager. GitHub
webhook requests are accepted at `POST /api/github/webhook`; set the same
random webhook secret in the GitHub App settings and `GITHUB_WEBHOOK_SECRET`.
The GitHub App Setup URL for local testing is
`http://localhost:3000/settings/github`.

The default database is `jdbc:postgresql://localhost:5432/codereviewer` with
username `postgres`. Create the database before starting the service.

For local webhook forwarding, run `npx smee-client --url <your-smee-channel> --path /api/github/webhook`
while the backend is listening on port 8080. Replace the channel URL with your
own Smee endpoint; do not commit it.

## Run and test

From this directory, run `.\mvnw.cmd spring-boot:run` to start the API or
`.\mvnw.cmd test` to run the test suite. Tests use an isolated in-memory H2
database; the application itself uses PostgreSQL.
