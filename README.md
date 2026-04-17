# Wallet System — 3Line Limited Backend Assessment

A simple Wallet System built with Spring Boot that supports user creation, account generation, wallet funding, and intra-bank fund transfers.

---

## Table of Contents

- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [Setup Instructions](#setup-instructions)
- [Running the Application](#running-the-application)
- [API Documentation](#api-documentation)
- [H2 Database Console](#h2-database-console)
- [Assumptions](#assumptions)
- [Design Decisions](#design-decisions)

---

## Tech Stack

| Technology | Version | Purpose |
|---|---|---|
| Java | 17+ | Core language |
| Spring Boot | 3.5.0 | Application framework |
| Spring Data JPA | — | ORM / database abstraction |
| H2 Database | — | In-memory database |
| Lombok | — | Boilerplate reduction |
| Maven | — | Build tool |

---

## Project Structure

```
src/main/java/com/example/test/
├── controller/
│   └── WalletController.java       # REST endpoints
├── dto/
│   ├── ApiResponse.java            # Generic response wrapper
│   ├── CreateUserDto.java          # User creation request
│   ├── DoTransDto.java             # Transfer request
│   ├── FundAccountDto.java         # Fund account request
│   └── UserAccountResponse.java    # User + account response
├── enums/
│   └── TransactionType.java        # DEBIT / CREDIT
├── model/
│   ├── Account.java                # Account entity
│   ├── Transaction.java            # Transaction history entity
│   ├── User.java                   # User entity
│   └── WalletBalance.java          # Wallet balance entity
├── repo/
│   ├── AccountRepo.java
│   ├── TransactionRepo.java
│   ├── UserRepo.java
│   └── WalletBalanceRepo.java
├── service/
│   ├── DoService.java              # Business logic implementation
│   └── ServiceCall.java            # Service interface
└── TestApplication.java            # Application entry point
```

---

## Setup Instructions

### Prerequisites

- Java 17 or higher installed
- Maven 3.6+ installed
- Git installed

### Clone the Repository

```bash
git clone https://github.com/<your-username>/<your-repo-name>.git
cd <your-repo-name>
```

### Install Dependencies

```bash
mvn clean install
```

---

## Running the Application

```bash
mvn spring-boot:run
```

The application starts on **port 9090**.

```
http://localhost:9090
```

> The H2 in-memory database is auto-created on startup — no external database setup is required.

---

## API Documentation

Base URL: `http://localhost:9090/api/wallet`

---

### 1. Create User & Account

Creates a new user and auto-generates a 10-digit wallet account number with zero starting balance.

**POST** `/api/wallet/create-user`

**Request Body:**
```json
{
  "firstName": "John",
  "lastName": "Doe",
  "email": "john.doe@example.com",
  "phoneNumber": "08012345678"
}
```

**Response:**
```json
{
  "success": true,
  "message": "User and account created successfully",
  "data": {
    "userId": 1,
    "firstName": "John",
    "lastName": "Doe",
    "email": "john.doe@example.com",
    "phoneNumber": "08012345678",
    "accountNumber": "3748291056",
    "balance": 0,
    "createdAt": "2026-04-16T10:00:00"
  }
}
```

---

### 2. Fund Account

Credits an account with a specified amount (top-up / initial funding).

**POST** `/api/wallet/fund`

**Request Body:**
```json
{
  "accountNumber": "3748291056",
  "amount": 5000.00
}
```

**Response:**
```json
{
  "success": true,
  "message": "Account funded successfully",
  "data": "Account 3748291056 credited with 5000.00. New balance: 5000.00"
}
```

---

### 3. Transfer Funds

Transfers funds between two wallet accounts. Both accounts must exist and the sender must have sufficient balance.

**POST** `/api/wallet/transfer`

**Request Body:**
```json
{
  "fromAccount": "3748291056",
  "toAccount": "9182736450",
  "amount": 1000.00
}
```

**Response:**
```json
{
  "success": true,
  "message": "Transfer successful",
  "data": "Transferred 1000.00 from 3748291056 to 9182736450"
}
```

---

### 4. Check Balance

Returns the current balance and account details for a given account number.

**GET** `/api/wallet/balance/{accountNumber}`

**Example:** `GET /api/wallet/balance/3748291056`

**Response:**
```json
{
  "success": true,
  "message": "Account details retrieved",
  "data": {
    "userId": 1,
    "firstName": "John",
    "lastName": "Doe",
    "email": "john.doe@example.com",
    "phoneNumber": "08012345678",
    "accountNumber": "3748291056",
    "balance": 4000.00,
    "createdAt": "2026-04-16T10:00:00"
  }
}
```

---

### 5. Transaction History(Optional)

Returns all debit and credit entries for a given account, ordered by most recent first.

**GET** `/api/wallet/transactions/{accountNumber}`

**Example:** `GET /api/wallet/transactions/3748291056`

**Response:**
```json
{
  "success": true,
  "message": "Transactions retrieved",
  "data": [
    {
      "id": 1,
      "accountNumber": "3748291056",
      "ownerName": "John Doe",
      "amount": 1000.00,
      "type": "DEBIT",
      "narration": "Transfer to 9182736450",
      "reference": "a1b2c3d4-e5f6-...",
      "createdAt": "2026-04-16T10:05:00"
    }
  ]
}
```

---

### Error Responses

All endpoints return a consistent error format:

```json
{
  "success": false,
  "message": "Insufficient balance. Available balance: 500.00",
  "data": null
}
```

---

## H2 Database Console

The in-memory H2 database console is available at:

```
http://localhost:9090/h2-console
```

| Field | Value                                                         |
|---|---------------------------------------------------------------|
| Driver Class | `org.h2.Driver`                                               |
| JDBC URL | `jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE` |
| User Name | `sa`                                                          |
| Password | `password`                                                    |

**Tables:**
- `USERS` — registered users
- `ACCOUNT` — wallet accounts linked to users
- `WALLET_BALANCE` — current balance per account
- `TRANSACTIONS` — full debit/credit history

---

## Assumptions

1. **Single currency** — all balances and transfers are treated as a single currency (no FX conversion).
2. **No authentication** — the assessment scope did not require security/auth. In production, Spring Security with JWT would be added.
3. **In-memory database** — H2 is used for simplicity. All data resets on application restart. A persistent database (PostgreSQL/MySQL) would be used in production.
4. **Account number generation** — account numbers are randomly generated 10-digit numeric strings. Collision is handled with a retry loop (max 10 attempts).
5. **Initial balance** — every newly created account starts with a zero balance. A separate `/fund` endpoint is provided to credit accounts.
6. **Email uniqueness** — each user must have a unique email address. Duplicate registration is rejected.

---

## Design Decisions

### Layered Architecture
The project follows a strict Controller → Service → Repository separation. All business logic lives in the service layer; controllers only handle HTTP routing and status codes.

### Atomic Transfers with `@Transactional`
The `doIntraTransfer` method is wrapped in a single `@Transactional` boundary. If any step fails (balance check, save, etc.), the entire operation rolls back — preventing partial debits or credits.

### Pessimistic Locking to Prevent Race Conditions
Wallet rows are locked using `@Lock(LockModeType.PESSIMISTIC_WRITE)` during transfers. This prevents two concurrent requests from both passing a balance check before either debit completes. Locks are acquired in a consistent lexicographic order on account numbers to prevent deadlocks.

### Shared Transaction Reference
Every transfer produces two `Transaction` records (one DEBIT, one CREDIT) that share a UUID `reference` field. This makes it straightforward to trace both sides of any single transfer.

### Generic `ApiResponse<T>` Wrapper
All endpoints return a consistent `{ success, message, data }` envelope, making the API predictable and easy to consume from any client.

### Swagger Doc for Apis
http://localhost:9090/swagger-ui/index.html#/

### Application Test
Using MockitoTest to write test scenerios for few implementations
