# 🏦 Core Banking Ledger & Event-Driven Transfer Engine

> An asynchronous, fault-tolerant banking backend built with Spring Boot.

---

##  Overview

Traditional banking systems often run into bottlenecks when thousands of people try to move money at the exact same time. If a system tries to verify balances, update the database, and send an SMS all in one single step, users get stuck staring at loading screens, and databases lock up under the pressure.

This project solves that problem by decoupling the request to send money from the actual processing of the money.

---

##  How It Works (The Journey of a Transfer)

Instead of making the user wait for the database, the system operates like a high-speed assembly line:

### 1.  The Fast Check (API & Redis)

When a user hits the `/transfers/send-funds` endpoint, the API doesn't immediately touch the main database. Instead, it quickly checks Redis (an in-memory cache) to make sure the user hasn't exceeded their daily transfer limit.

### 2.  The Hand-Off (Apache Kafka)

Once cleared, the API drops a transfer event onto a Kafka message queue (`transfer-requests`) and immediately tells the user:

> "Transfer initiated and processing in background."

### 3.  Parallel Processing (Multithreading)

Behind the scenes, multiple worker threads listen to the Kafka topic simultaneously. Because Kafka partitions messages by the sender's account number, transfers for different people happen in parallel, while transfers for the same person happen in strict sequential order.

### 4.  The Ledger Update (PostgreSQL & ACID)

A worker thread picks up the event, verifies the sender actually has the funds, deducts the balance, credits the receiver, and writes a permanent, unchangeable receipt to the `TransactionRecord` ledger.

Everything is wrapped in a `@Transactional` boundary—if any step fails, the entire operation rolls back so money never disappears into thin air.

---

##  Core Engineering Concepts Used

Rather than just relying on basic CRUD operations, this system uses specific financial engineering patterns to protect data integrity:

###  Optimistic Locking (`@Version`)

What happens if two different people send money to the exact same account at the exact same millisecond?

Instead of locking the entire database table (which ruins performance), every account row tracks a version number. If two threads try to update the same account simultaneously, the database rejects the second one to prevent a "Lost Update" bug.

###  Automated Retries (`@Retryable`)

When Optimistic Locking rejects a collision, the system doesn't just give up and fail the user's transfer.

Using Spring Retry, the worker thread pauses for 100 milliseconds, fetches the newly updated account balance and version number, and automatically tries the math again.

###  Unit Testing in Isolation (JUnit 5 & Mockito)

Financial logic is tested without relying on live databases or network connections.

Using Mockito, the `LedgerService` is placed on a "test bench" and fed simulated account scenarios to mathematically prove that balances update accurately and transactions abort safely when funds are insufficient.

---

##  Tech Stack

| Category | Technologies |
|---|---|
| **Backend Framework** | Java 17+, Spring Boot 3.x |
| **Messaging & Streaming** | Apache Kafka (KRaft mode) |
| **Database & ORM** | PostgreSQL, Spring Data JPA / Hibernate |
| **Caching** | Redis |
| **Resilience** | Spring Retry, Spring AOP |
| **Testing** | JUnit 5, Mockito |
| **Infrastructure** | Docker & Docker Compose |

---

##  Getting Started Locally

###  Prerequisites

Make sure you have Java 17+, Maven, and Docker Desktop installed and running on your machine.

### 1.  Spin Up the Infrastructure

The project relies on PostgreSQL, Apache Kafka, and Redis. You can boot all three locally using the provided Docker Compose file:

```bash
docker compose up -d
```

**Verify that all containers are up and healthy:**

```bash
docker ps
```

### 2.  Run the Application

Use the Maven wrapper to start the Spring Boot server:

**Linux / macOS:**

```bash
./mvnw spring-boot:run
```

**Windows:**

```powershell
.\mvnw spring-boot:run
```

The API will be available at:

`http://localhost:8080`

### 3.  Run the Test Suite

To execute the isolated JUnit and Mockito tests and verify the ledger's math and rollback safeguards:

```bash
./mvnw test
```

---

## 🗺️ Roadmap & Upcoming Modules

### Implementation Progress

- [x] Asynchronous REST API & Kafka Event Producer
- [x] Multithreaded Kafka Consumer & ACID Ledger Service
- [x] Unit Testing Suite (Happy Path & Insufficient Funds Rollbacks)
- [x] Optimistic Locking
