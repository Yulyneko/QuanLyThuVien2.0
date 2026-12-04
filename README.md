# QuanLyThuVien - Library Management System

> **Anti-Slop Software Factory Compliant** — Built with Maven, Checkstyle, SpotBugs, PMD, JaCoCo, Testcontainers

## 🏗️ Architecture

```
src/
├── main/
│   ├── java/
│   │   └── quanlythuvien/
│   │       ├── QuanLyThuVien.java          # Main entry + health check
│   │       ├── service/
│   │       │   ├── AuthService.java        # PBKDF2 login, session mgmt
│   │       │   └── QrTokenService.java     # Short-lived QR tokens (BR-50..52)
│   │       └── util/
│   │           └── DatabaseConnection.java # HikariCP pool (configurable)
│   └── resources/
│       ├── logback.xml                     # Structured logging
│       └── schema.sql                      # DB schema (for reference)
└── test/
    ├── java/
    │   └── quanlythuvien/
    │       ├── service/AuthServiceTest.java      # Unit tests (Mockito)
    │       └── util/DatabaseConnectionTest.java  # Integration tests (Testcontainers)
    └── resources/
        └── schema.sql                          # Testcontainers init script
```

## 🚀 Quick Start

### Prerequisites
- **Java 17+** (Temurin/OpenJDK)
- **Maven 3.9+**
- **MySQL 8.0+** (or use Testcontainers for tests)

### Development Setup

Use the Maven Wrapper (`mvnw`/`mvnw.cmd`) as the primary build path; a global Maven
installation is not required (the wrapper downloads Maven 3.9.9 on first run).
Windows commands are shown below.

```powershell
# 1. Clone & enter
cd Do_An_Java

# 2. Configure DB (optional - uses localhost:3307/thuvien by default)
$env:DB_URL = "jdbc:mysql://localhost:3307/thuvien"
$env:DB_USER = "root"
$env:DB_PASSWORD = "yourpassword"

# 3. Run unit tests (integration tests tagged `integration` are skipped without Docker)
.\mvnw.cmd -B test

# 4. Full build with quality gates
.\mvnw.cmd -B clean verify

# 5. Package the web application (WAR)
.\mvnw.cmd -B -DskipTests package
```

The build now produces `target/quanlythuvien-1.0.0-SNAPSHOT.war`
(Servlet 3.1, `javax.servlet` namespace). It runs on both Tomcat 8.5 (XAMPP)
and Tomcat 9; it does not run on Tomcat 10+ (jakarta namespace).

### Deploy the WAR on Tomcat 8.5/9 (Windows, XAMPP)

```powershell
# 1. Package
.\mvnw.cmd -B -DskipTests package

# 2. Copy with the name that defines the context path
Copy-Item target\quanlythuvien-1.0.0-SNAPSHOT.war C:\xampp\tomcat\webapps\quanlythuvien.war

# 3. Start Tomcat (CATALINA_HOME/JAVA_HOME must be set)
C:\xampp\tomcat\bin\startup.bat

# 4. Open http://localhost:8080/quanlythuvien/
#    / redirects to /login, which currently renders the placeholder login page.
```

Notes:
- The WAR is built for Servlet 3.1, so it deploys without descriptor warnings on
  Tomcat 8.5 (XAMPP) and Tomcat 9.
- The script `mvnw.cmd` (Maven Wrapper 3.3.4) downloads Maven 3.9.9 on first run;
  no global Maven installation or PATH change is required.

### Docker (Production)

> Dockerfile sẽ được cập nhật ở Task 15; hiện dùng Tomcat local.

```bash
# Build image
docker build -t quanlythuvien .

# Run with MySQL
docker run -d --name mysql \
  -e MYSQL_ROOT_PASSWORD=secret \
  -e MYSQL_DATABASE=thuvien \
  mysql:8.3

docker run -d --name app \
  --link mysql:db \
  -e DB_URL=jdbc:mysql://db:3306/thuvien \
  -e DB_USER=root \
  -e DB_PASSWORD=secret \
  quanlythuvien
```

## 🛡️ Quality Gates (Anti-Slop Factory Rules)

| Rule | Tool | Gate |
|------|------|------|
| **#3 Plan before build** | ADR docs, PR template | Required before merge |
| **#6 Let agents test** | JUnit 5 + Testcontainers | Unit + Integration tests |
| **#7 Fight slop with lint** | Checkstyle + SpotBugs + PMD | **Fail build on any violation** |
| **#10 Evaluate everything** | JaCoCo | Line ≥ 45%, Branch ≥ 35% (bootstrap) |
| **#11 Unified Forge** | Maven + GitHub Actions | Single pipeline: validate → analyze → test → build → security |
| **#12 Human review matters** | PR template + Required reviewers | No auto-merge |

### Local Quality Checks
```bash
# Fast feedback loop (< 30s)
mvn validate checkstyle:check

# Full static analysis
mvn spotbugs:check pmd:check

# Test with coverage
mvn test jacoco:check@check

# Security scan
mvn org.owasp:dependency-check-maven:check
```

## 📊 GitHub Actions Pipeline

```yaml
# .github/workflows/ci.yml
validate → static-analysis → test → build → dependency-check → pr-gate
```

**Status badges:**
- ![Build](https://github.com/yourorg/quanlythuvien/actions/workflows/ci.yml/badge.svg)
- ![Coverage](https://img.shields.io/badge/coverage-45%25-yellowgreen)
- ![Quality Gate](https://img.shields.io/badge/quality-passing-brightgreen)

## 🗄️ Database Schema

Located at `src/main/resources/schema.sql` (copied to `src/test/resources/` for Testcontainers).

**Core Modules:**
- **TV1**: Documents, Categories, Zones, Shelves, Slots
- **TV2**: Document Copies, Loans, Reservations, Fines, QR Tokens
- **TV3**: Persons (Reader/Librarian/Admin), Auth (PBKDF2)
- **TV4**: Purchase Orders, Suppliers, Budget
- **TV5**: Notifications, Audit Log

**Key Business Rules Enforced in DB:**
- Triggers: QR checkout/return, fine calculation, copy state machine, slot capacity
- Procedures: Account unlock, inspection, reservation expiry
- Views: Availability, Copy location

## 🔧 Configuration

| Property | Default | Description |
|----------|---------|-------------|
| `db.url` | `jdbc:mysql://localhost:3307/thuvien` | JDBC URL |
| `db.user` | `root` | DB username |
| `db.password` | `` | DB password |
| `db.pool.maxSize` | `20` | HikariCP max pool size |
| `db.pool.minIdle` | `5` | HikariCP min idle connections |
| `LOG_DIR` | `logs/` | Log output directory |

## 🧪 Testing Strategy

### Unit Tests (Fast, Isolated)
```bash
mvn test -Dtest=AuthServiceTest
```
- Mockito for DB/external dependencies
- Pure function testing (hashing, validation)
- **Target**: < 5s execution

### Integration Tests (Real DB)
```bash
mvn test -Dtest=DatabaseConnectionTest
```
- Testcontainers spins up real MySQL 8.3
- Schema initialized from `schema.sql`
- **Target**: < 30s execution

### Coverage Report
```bash
mvn jacoco:report
# Open target/site/jacoco/index.html
```

## 📝 Development Workflow

1. **Plan**: Create ADR / update docs before coding
2. **Branch**: `feature/<issue-id>-short-description`
3. **Code**: Write tests first (TDD), then implementation
4. **Validate**: `mvn validate checkstyle:check spotbugs:check pmd:check test jacoco:check@check`
5. **PR**: Fill PR template, request review
6. **Merge**: After CI passes + human approval

## 📚 Anti-Slop Manifesto Compliance

This project follows the [Anti-Slop Manifesto](https://slopmanifesto.com):

| Value | Implementation |
|-------|----------------|
| Outcomes over Outputs | PRs require working feature + tests, not just lines of code |
| Understanding over Speed | ADR docs, code comments, explicit error handling |
| Your thinking over Model's draft | Human writes tests & contracts; agent assists implementation |
| Better work over Easier work | Quality gates block slop; no `// TODO` without ticket |
| Fix the system over Delegate output | CI pipeline catches issues early; root cause in retro |

## 📄 License

Proprietary - Course Project (Do An Java 2026)