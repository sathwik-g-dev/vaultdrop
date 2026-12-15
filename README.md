# VaultDrop — Secure Expiring File & Snippet Sharing Backend

A Java 17 & Spring Boot REST API service (with a minimal web UI) for sharing files and text snippets with automatic time-based expiration, atomic download limits, optional link passwords, and JWT authentication.

## Tech Stack
- **Language & Framework:** Java 17, Spring Boot 3.4.3, Spring Security (JWT + BCrypt), Spring Data JPA
- **Database:** MySQL 8 (H2 in-memory for JUnit integration tests)
- **Testing & Build:** JUnit 5, Mockito, MockMvc, Maven

## Key Engineering Features
1. **Atomic Download Limits (`@Transactional` + Conditional SQL Update):** Prevents race conditions when concurrent requests hit a one-time link (`maxDownloads = 1`) at the same time.
2. **JWT Authentication & BCrypt Hashing:** Protects user accounts and link-level access passwords without storing plain-text credentials.
3. **Scheduled Expiry Cleanup (`@Scheduled`):** Periodically purges expired files from storage and removes expired metadata rows from MySQL.
4. **Storage Abstraction (`StorageService`):** Clean interface separating business logic from `LocalStorageService` (with path-traversal validation), making cloud object storage (e.g., AWS S3) pluggable without changing services.

## Running Locally
1. Ensure MySQL is running on `localhost:3306` (default credentials `root`/`root`, override with `DB_USERNAME` and `DB_PASSWORD`).
2. Run:
```powershell
.\run.ps1
```
3. Open `http://localhost:8080`.
