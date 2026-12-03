# PaySplit

A backend system that automatically allocates incoming salary payments into savings wallets and beneficiary transfers based on user-defined financial rules.

## Overview

PaySplit helps users manage how their salary is distributed when it arrives.

Users can create wallets, register beneficiaries, and configure allocation rules that determine how incoming salary is divided between their financial goals and intended recipients.

The system is designed to provide reliable, secure, and auditable salary allocation through a documented REST API.

## Technology Stack

| Technology        | Purpose                                    |
| ----------------- | ------------------------------------------ |
| Java 25 LTS       | Primary programming language               |
| Spring Boot       | Backend application framework              |
| Maven             | Build automation and dependency management |
| MySQL             | Relational database                        |
| Spring Data JPA   | Database persistence and ORM               |
| Spring Security   | Authentication and authorization           |
| Git               | Version control                            |
| GitHub            | Source code hosting                        |
| Postman           | API testing                                |
| OpenAPI / Swagger | API documentation                          |

## Project Objectives

- Build a secure and reliable salary allocation backend.
- Allow users to create savings wallets and beneficiaries.
- Support configurable fixed-amount and percentage-based salary allocation rules.
- Automatically process confirmed incoming salary payments.
- Maintain an accurate, auditable financial ledger.
- Prevent duplicate financial operations through idempotency.
- Provide a documented REST API for frontend integration.
- Integrate with real payment and identity verification sandbox providers.
- Include automated tests, setup instructions, and deployment documentation.

## Project Status

Under development.
