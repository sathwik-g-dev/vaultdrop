# VaultDrop — Expiring File & Note Sharing API

A Java 17 & Spring Boot 3.4.3 web application for sharing files (up to 100 MB) and text notes with time-based expiration, atomic download limits, and optional password protection.

**Live Demo:** https://vaultdrop-p0c7.onrender.com

## Tech Stack
- **Backend:** Java 17, Spring Boot 3.4.3, Spring Data JPA, Spring Security (BCrypt), MySQL 8 (H2 for local/test)
- **Frontend:** HTML, CSS, Vanilla JavaScript
- **Testing & Deployment:** JUnit 5, MockMvc, Maven, Docker (Render)

## Key Engineering Features
1. **Atomic Download Limits (`@Transactional` + Conditional `UPDATE`):** Prevents race conditions when concurrent requests hit a one-time link (`maxDownloads = 1`) at the same time.
2. **Disk Streaming (`FileSystemResource`):** Streams uploaded files directly from disk instead of loading `byte[]` into JVM memory, supporting up to 100 MB uploads cleanly.
3. **Optional Link Passwords (`BCryptPasswordEncoder`):** Hashes link-level passwords with BCrypt; open links require no login or account.
4. **Scheduled Expiry Cleanup (`@Scheduled`):** Runs every 60 seconds to delete expired files from disk and remove expired metadata rows from the database.
5. **Storage Abstraction (`StorageService`):** Clean interface separating business logic from `LocalStorageService` (with UUID keys and path-traversal checks).

## API Endpoints
- `POST /api/vault/upload` — Upload a file with `expiryMinutes`, `maxDownloads`, and optional `accessPassword`.
- `POST /api/vault/snippet` — Share a text note with `expiryMinutes`, `maxDownloads`, and optional `accessPassword`.
- `GET /api/vault/info/{token}` — Fetch item metadata (file name, size, remaining downloads, expiry) without consuming a download.
- `POST /api/vault/download/{token}` — Verify expiry and optional password, atomically increment download count, and stream the file or return the note.

## Running Locally
1. With MySQL running on `localhost:3306` (set `DB_USERNAME` and `DB_PASSWORD` if not `root`/`root`):
```powershell
.\run.ps1
```
2. Or run immediately with an embedded local H2 database (no MySQL setup required):
```powershell
.\run.ps1 -LocalH2
```
3. Open `http://localhost:8080`.
