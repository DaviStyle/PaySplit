# PaySplit Technical Decisions

This document records significant technical decisions made during the development of PaySplit.

Decisions may be revised as the project evolves. Changes should include a reason and the impact on the system.

## TD-001: Java as the Primary Language

**Status:** Proposed

**Decision:** Use Java as the primary backend programming language.

**Reasoning:**

- Java provides strong typing and mature backend development capabilities.
- Its object-oriented features support clear separation of responsibilities.
- It offers a broad ecosystem for security, persistence, testing, and API development.
- It my most experinced language among most.

## TD-002: Spring Boot as the Backend Framework

**Status:** Proposed

**Decision:** Use Spring Boot to build the PaySplit REST API.

**Reasoning:**

- It provides an established foundation for REST API development.
- It integrates with database persistence, validation, security, and testing tools.
- It supports modular application design and maintainable backend services.

## TD-003: MySQL as the Relational Database

**Status:** Proposed

**Decision:** Use MySQL as the primary relational database.

**Reasoning:**

- It is familiar to me (the developer).
- It supports relational data modeling and transactional operations.
- It provides a foundation for storing users, wallets, beneficiaries, rules, and financial records.

## TD-004: Maven as the Build Tool

**Status:** Proposed

**Decision:** Use Maven for dependency management, building, and testing the application.

**Reasoning:**

- It provides a standardized project structure.
- It manages external dependencies.
- It supports repeatable builds and automated testing.

## TD-005: REST API with OpenAPI Documentation

**Status:** Proposed

**Decision:** Build a REST API documented using OpenAPI.

**Reasoning:**

- The frontend must consume the backend through a clearly defined API.
- OpenAPI provides a structured contract describing endpoints, requests, and responses.
- API documentation supports independent frontend and backend development.
