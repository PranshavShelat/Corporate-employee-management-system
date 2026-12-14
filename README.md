# CEMS: Corporate Employee Management System

A role-based HR web application built with **Spring Boot**, **Spring Data JPA** and **Thymeleaf**, backed by **MySQL**. CEMS handles day-to-day workforce operations: user accounts, departments, projects, attendance, leave and payroll. It was built as an **Object-Oriented Analysis & Design (OOAD)** mini-project, and its code applies GoF design patterns, GRASP principles and SOLID principles.

![Java](https://img.shields.io/badge/Java-17-orange?logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.3-6DB33F?logo=springboot)
![MySQL](https://img.shields.io/badge/MySQL-8.x-4479A1?logo=mysql&logoColor=white)
![Thymeleaf](https://img.shields.io/badge/Thymeleaf-3.1-005F0F?logo=thymeleaf)
![Maven](https://img.shields.io/badge/Build-Maven-C71A36?logo=apachemaven)

---

## Table of Contents

- [Features](#features)
- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Domain Model](#domain-model)
- [Design Patterns](#design-patterns)
- [GRASP Principles](#grasp-principles)
- [SOLID Principles](#solid-principles)
- [Getting Started](#getting-started)
- [Usage](#usage)
- [HTTP Endpoints](#http-endpoints)
- [Project Structure](#project-structure)
- [Known Limitations & Roadmap](#known-limitations--roadmap)

---

## Features

CEMS has three roles. Each role sees its own dashboard after login.

### Administrator
| Area | Capabilities |
|---|---|
| **User management** | Create Employee or Manager accounts, delete users, and view the full roster with department and project assignments |
| **Departments** | Create and delete departments (with location), and assign employees to a department |
| **Projects** | Create, rename, **clone** and delete projects, and assign employees to projects (many-to-many) |
| **Attendance** | View all clock-ins and completed shifts with computed hours worked |
| **Leave** | Approve or reject pending leave requests. Rejected days go back to the employee's leave balance |
| **Payroll** | Generate a monthly salary slip for any employee (basic pay → tax → net pay) |

### Employee
- **Clock in / clock out** once per day. Hours worked are calculated automatically.
- **Apply for leave**, with validation for date order, available balance (20 days by default) and overlap with existing pending or approved requests.
- View **leave request history** and its status.
- View **assigned projects** and update their progress (0–100%).
- View **salary slips**.

### Manager
- Everything an Employee can do, plus a **Manager Portal** that lists every member of the manager's department.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.2.3 (Spring Framework 6.1) |
| Web / MVC | Spring Web MVC, embedded Apache Tomcat 10.1 |
| View / UI | Thymeleaf 3.1 (server-side rendering), HTML5, CSS3, vanilla JavaScript |
| Persistence | Spring Data JPA, Hibernate ORM 6.4 (Jakarta Persistence) |
| Database | MySQL 8 (`mysql-connector-j` 8.3) |
| Boilerplate reduction | Project Lombok 1.18 |
| Build tool | Apache Maven |
| Session management | Servlet `HttpSession` |

See [`requirements.txt`](requirements.txt) for the full list of prerequisites and pinned versions. [`pom.xml`](pom.xml) is the authoritative dependency manifest.

---

## Architecture

CEMS follows a classic **layered MVC architecture**:

```
┌───────────────────────────────────────────────────────────┐
│  View          templates/index.html  (Thymeleaf)          │
├───────────────────────────────────────────────────────────┤
│  Controller    CemsController        (Spring @Controller) │
├───────────────────────────────────────────────────────────┤
│  Domain        models/*   +   patterns/*                  │
│                (JPA entities, Factory, Strategy, Builder, │
│                 Prototype)                                │
├───────────────────────────────────────────────────────────┤
│  Persistence   *Repo interfaces      (Spring Data JPA)    │
├───────────────────────────────────────────────────────────┤
│  Database      MySQL  (schema auto-managed by Hibernate)  │
└───────────────────────────────────────────────────────────┘
```

- **Model:** JPA entities in `cems.models` hold both state and domain behaviour, such as calculating hours or generating a salary.
- **View:** a single Thymeleaf template that renders the login screen or the right dashboard for the session's role.
- **Controller:** `CemsController` maps each HTTP request to a domain operation and uses the Post/Redirect/Get pattern.
- **Persistence:** one Spring Data `JpaRepository` per aggregate. Hibernate creates and updates the schema automatically (`ddl-auto=update`).

---

## Domain Model

```mermaid
classDiagram
    direction LR
    class User {
        <<abstract>>
        Long id
        String username
        String password
        String role
    }
    class Employee {
        String name
        String phone
        int leaveBalance = 20
        createLeaveRequest(reason, start, end) LeaveRequest
    }
    class Manager {
        int teamSize
    }
    class Department {
        Long id
        String deptName
        String location
    }
    class Project {
        Long id
        String title
        int progressPercent
        clone() Project
    }
    class LeaveRequest {
        Long id
        String type
        LocalDate startDate
        LocalDate endDate
        String status
    }
    class AttendanceRecord {
        Long recordId
        LocalDate date
        LocalTime timeIn
        LocalTime timeOut
        float hoursWorked
        calculateHours()
    }
    class SalarySlip {
        Long id
        String month
        double basicPay
        double tax
        double netPay
        generate(TaxStrategy)
    }
    class TaxStrategy {
        <<interface>>
        calculateTax(basicPay) double
    }
    class LowTaxStrategy

    User <|-- Employee
    Employee <|-- Manager
    Department "1" <-- "*" Employee : belongs to
    Employee "*" -- "*" Project : assigned to
    Employee "1" *-- "*" LeaveRequest
    Employee "1" *-- "*" AttendanceRecord
    Employee "1" *-- "*" SalarySlip
    SalarySlip ..> TaxStrategy : uses
    TaxStrategy <|.. LowTaxStrategy
```

**Inheritance mapping:** `User` → `Employee` → `Manager` uses JPA `SINGLE_TABLE` inheritance. All users live in one `users` table, and a `user_type` discriminator column tells the subtypes apart.

---

## Design Patterns

| Pattern | Category | Where | How it is used |
|---|---|---|---|
| **Factory** (Simple Factory) | Creational | [`patterns/UserFactory.java`](src/main/java/cems/patterns/UserFactory.java) | `createUser(role)` returns a `Manager` or an `Employee` based on the role the admin chooses. The controller never calls `new` on a user subtype. |
| **Builder** | Creational | [`models/SalarySlip.java`](src/main/java/cems/models/SalarySlip.java) → `SalarySlip.Builder` | Fluent construction: `new SalarySlip.Builder().withEmployee(e).withBasicPay(p).build()`. The builder also defaults the month to the current month. |
| **Prototype** | Creational | [`models/Project.java`](src/main/java/cems/models/Project.java) → `clone()` | Implements `Cloneable`. **Clone Project** copies an existing project, clears its ID so it is saved as a new row, resets progress to 0% and adds a "(Clone)" suffix. |
| **Strategy** | Behavioural | [`patterns/TaxStrategy.java`](src/main/java/cems/patterns/TaxStrategy.java), [`patterns/LowTaxStrategy.java`](src/main/java/cems/patterns/LowTaxStrategy.java) | `SalarySlip.generate(TaxStrategy)` delegates tax calculation to a pluggable algorithm. `LowTaxStrategy` applies a flat 10%. |

Architectural and framework patterns the application also relies on:

| Pattern | Where |
|---|---|
| **MVC** | Thymeleaf view, `CemsController`, JPA models |
| **Repository** | `EmployeeRepo`, `DepartmentRepo`, `ProjectRepo`, `LeaveRepo`, `AttendanceRepo`, `SalarySlipRepo` |
| **Dependency Injection / Inversion of Control** | Spring injects repositories and `UserFactory` into the controller |
| **Singleton** (container-managed) | Spring beans (`@Controller`, `@Component`, repositories) are singleton-scoped by default |
| **Post/Redirect/Get** | Every `@PostMapping` handler returns `redirect:/` |

---

## GRASP Principles

| Principle | Where | Explanation |
|---|---|---|
| **Creator** | `Employee.createLeaveRequest(...)` | `Employee` aggregates and owns its `LeaveRequest`s, so it creates them and sets the owner, dates and `PENDING` status. |
| **Information Expert** | `AttendanceRecord.calculateHours()`, `SalarySlip.generate()` | The object that holds the data does the calculation. The attendance record has `timeIn` and `timeOut`, and the salary slip has `basicPay`. |
| **Controller** | `CemsController` | One non-UI object receives system events from the UI and delegates to domain objects and repositories. |
| **Polymorphism** | `TaxStrategy` / `LowTaxStrategy`, `User` → `Employee` → `Manager` | Behaviour varies by type rather than by conditionals. Tax rules are swapped through the interface, and a `Manager` is used wherever an `Employee` is expected. |
| **Pure Fabrication** | `UserFactory`, the `*Repo` interfaces | These classes don't represent domain concepts. They exist to keep creation and persistence out of the entities. |
| **Indirection** | Repositories, `TaxStrategy` | An intermediary decouples the controller from the database and `SalarySlip` from specific tax rules. |
| **Protected Variations** | `TaxStrategy` interface | New tax regimes can be added without changing `SalarySlip`, because the variation point sits behind a stable interface. |

---

## SOLID Principles

| Principle | Application in CEMS |
|---|---|
| **S: Single Responsibility** | Each entity models one concept. Each repository handles persistence for one aggregate. `UserFactory` only creates users, and each `TaxStrategy` only computes tax. |
| **O: Open/Closed** | `SalarySlip` is closed to modification but open to extension. To add a new tax regime such as `HighTaxStrategy`, you implement `TaxStrategy` without touching existing code. |
| **L: Liskov Substitution** | `Manager` extends `Employee` and can stand in for it anywhere: login, leave, attendance, payroll and persistence. Any `TaxStrategy` implementation can be passed to `generate()`. |
| **I: Interface Segregation** | `TaxStrategy` is a narrow, single-method interface. Repositories are split per entity rather than combined into one "god" DAO. |
| **D: Dependency Inversion** | `SalarySlip` depends on the `TaxStrategy` abstraction, not a concrete class. The controller depends on repository **interfaces**, and Spring injects their implementations at runtime. |

---

## Getting Started

### Prerequisites

| Tool | Version | Check |
|---|---|---|
| JDK | **17 or 21** | `java -version` |
| Maven | 3.6.3+ | `mvn -v` |
| MySQL Server | 8.0+ | `mysql --version` |

> **Note:** Use JDK 17 or 21. The Lombok version pinned by Spring Boot 3.2.3 (1.18.30) doesn't support JDK 22 and later, and compilation will fail.

<details>
<summary>macOS quick install (Homebrew)</summary>

```bash
brew install openjdk@17 maven mysql
brew services start mysql
```
</details>

### 1. Clone the repository

```bash
git clone https://github.com/PranshavShelat/Corporate-employee-management-system.git
cd Corporate-employee-management-system
```

### 2. Create the database

```sql
CREATE DATABASE cems;
```

Hibernate creates and updates every table automatically on startup, so you don't need a schema script.

### 3. Configure database credentials

Don't put your password in [`src/main/resources/application.properties`](src/main/resources/application.properties): that file is committed. Instead, create `application-local.properties` in the project root. It is gitignored, and the app imports it at startup if it is present:

```properties
spring.datasource.username=<your-mysql-user>
spring.datasource.password=<your-mysql-password>
```

Or set environment variables, which take precedence over both files:

```bash
export SPRING_DATASOURCE_USERNAME=root
export SPRING_DATASOURCE_PASSWORD='your-password'
```

### 4. Run the application

```bash
mvn spring-boot:run
```

To build and run an executable JAR instead:

```bash
mvn clean package
java -jar target/cems-0.0.1-SNAPSHOT.jar
```

### 5. Open the app

Go to **http://localhost:8080**.

---

## Usage

1. **Sign in as the administrator** with username `admin` and password `admin`.
2. Create a few **departments** and **projects**.
3. Create **Employee** and **Manager** accounts under *Create System User*.
4. **Assign** users to departments and projects.
5. Log out, then **sign in as an employee** to clock in and out, apply for leave or update project progress.
6. Sign back in as the admin to **approve or reject leave** and **generate salary slips**.
7. Sign in as a **manager** who has a department to see the *Manager Portal* team list.

---

## HTTP Endpoints

All state-changing operations are HTML form `POST`s that redirect to `/`.

| Method | Path | Used by | Purpose |
|---|---|---|---|
| `GET` | `/` | All | Login page or role-specific dashboard |
| `POST` | `/login` | All | Authenticate and start a session |
| `GET` | `/logout` | All | Invalidate the session |
| `POST` | `/add-user` | Admin | Create an Employee or Manager (via `UserFactory`) |
| `POST` | `/delete-user` | Admin | Delete a user and their dependent records |
| `POST` | `/add-department` | Admin | Create a department |
| `POST` | `/delete-department` | Admin | Delete a department and unassign its members |
| `POST` | `/assign-department` | Admin | Assign an employee to a department |
| `POST` | `/add-project` | Admin | Create a project |
| `POST` | `/rename-project` | Admin | Rename a project |
| `POST` | `/clone-project` | Admin | Duplicate a project (Prototype) |
| `POST` | `/delete-project` | Admin | Delete a project and its assignments |
| `POST` | `/assign-project` | Admin | Assign an employee to a project |
| `POST` | `/update-leave` | Admin | Approve or reject a leave request |
| `POST` | `/generate-salary` | Admin | Generate a salary slip (Builder + Strategy) |
| `POST` | `/clock-in` | Employee / Manager | Record today's clock-in |
| `POST` | `/clock-out` | Employee / Manager | Record clock-out and compute hours |
| `POST` | `/apply-leave` | Employee / Manager | Submit a leave request |
| `POST` | `/update-project` | Employee / Manager | Update progress on an assigned project |

---

## Project Structure

```
Corporate-employee-management-system/
├── pom.xml                              # Maven build & dependencies
├── requirements.txt                     # Human-readable prerequisites / versions
├── README.md
└── src/main/
    ├── java/cems/
    │   ├── CemsApp.java                 # Spring Boot entry point
    │   ├── CemsController.java          # MVC controller (GRASP Controller)
    │   ├── EmployeeRepo.java            # ┐
    │   ├── DepartmentRepo.java          # │
    │   ├── ProjectRepo.java             # │ Spring Data JPA repositories
    │   ├── LeaveRepo.java               # │
    │   ├── AttendanceRepo.java          # │
    │   ├── SalarySlipRepo.java          # ┘
    │   ├── models/
    │   │   ├── User.java                # Abstract base (SINGLE_TABLE inheritance)
    │   │   ├── Employee.java            # GRASP Creator
    │   │   ├── Manager.java
    │   │   ├── Department.java
    │   │   ├── Project.java             # Prototype pattern
    │   │   ├── LeaveRequest.java
    │   │   ├── AttendanceRecord.java    # Information Expert
    │   │   └── SalarySlip.java          # Builder + Strategy context
    │   ├── patterns/
    │   │   ├── UserFactory.java         # Factory pattern
    │   │   ├── TaxStrategy.java         # Strategy interface
    │   │   └── LowTaxStrategy.java      # Concrete strategy (10%)
    │   └── services/
    │       └── EmployeeService.java     # Service-layer scaffold (not yet wired in)
    └── resources/
        ├── application.properties       # DB & JPA configuration
        └── templates/
            └── index.html               # Thymeleaf UI (all dashboards)
```

---

## Known Limitations & Roadmap

CEMS is an academic prototype. These items would need attention before production use:

- **Security**
  - Authorization is enforced only in the UI. The server doesn't check the session role on admin endpoints. Next step: Spring Security with role-based access control.
  - Passwords are stored in plain text and the admin credentials are hard-coded (`admin` / `admin`). Next step: hash passwords with BCrypt and seed the admin from configuration.
  - There is no CSRF protection. Spring Security would provide it.
  - Keep database credentials out of version control by using environment variables or a secrets manager.
- **Architecture**
  - `CemsController` handles every feature. Split it into feature controllers backed by services, finishing the existing `EmployeeService`.
  - `LowTaxStrategy` is hard-coded in the controller. Choose the strategy by salary bracket or configuration, for example with a `TaxStrategyFactory`.
  - Login scans all users. Add a `findByUsername` derived query.
- **Data integrity**
  - Stop a leave request from being rejected twice, which currently refunds its days twice.
  - Replace Lombok `@Data` on bidirectional JPA entities with explicit `equals`, `hashCode` and `toString`, to avoid recursive calls.
- **Quality**
  - Add unit and integration tests (`spring-boot-starter-test` is already declared).
  - Add the Maven Wrapper (`mvnw`) so builds don't need a local Maven installation.
