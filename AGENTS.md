# PaySplit Engineering Rules

## 1. Project Principles

- Prefer correctness and reliability over unnecessary complexity.
- Build incrementally and keep the implementation understandable.
- Follow the project requirements and avoid unapproved scope expansion.
- Every significant technical decision should have a clear justification.

## 2. Technology

- Java 21 LTS
- Spring Boot 4
- Maven
- PostgreSQL (Neon in production), Flyway migrations
- Spring Data JPA
- Spring Security
- OpenAPI / Swagger

## 3. Financial Integrity

- Never use floating-point types for monetary values.
- Represent money using integer minor units and an explicit currency.
- Financial operations must be transactional where appropriate.
- Maintain an auditable ledger.
- Never allow duplicate payouts because of retries or repeated requests.
- Validate allocation rules before processing salary splits.

## 4. Security

- Never commit passwords, API keys, tokens, or provider secrets.
- Validate all incoming request data.
- Protect user-specific resources with authorization checks.
- Avoid exposing sensitive personal or financial information in logs.
- Use secure authentication and session/token handling.

## 5. Development Workflow

- Implement features incrementally.
- Write tests for important business logic.
- Investigate errors before applying fixes.
- Record significant bugs and lessons in error.txt.
- Use meaningful Git commit messages.
- Keep documentation updated as the application evolves.
- Explain significant implementation and architectural decisions.

## 6. API Standards

- Use consistent REST API conventions.
- Version the API.
- Document endpoints, request bodies, responses, and errors.
- Maintain OpenAPI documentation.
- Keep the API contract clear for frontend developers.

## 7. Definition of Done

A feature is not complete until:

- Its implementation works as intended.
- Relevant tests pass.
- Input validation and security are considered.
- Errors are handled appropriately.
- Documentation is updated where necessary.
- Changes are committed to Git.

## 8. How to run and test

- Run locally with no provider keys: `SPRING_PROFILES_ACTIVE=sandbox DB_PASSWORD=paysplit ./mvnw spring-boot:run`
- Tests: `./mvnw test` (H2, PostgreSQL mode). Set `TEST_DB_URL` to run them on real Postgres.
- Full journey: `LOG=app.log ./scripts/smoke-test.sh`. Check the docs against the live API: `scripts/check-api-docs.py`.
- Every money movement goes through `LedgerService.post` inside a transaction. Never update balances directly.
