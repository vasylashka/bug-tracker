# Bug Tracker — Offline-First Android App

A production-ready, visually polished offline-first Bug Tracker mobile application modeled after GitHub Issues and Jira Mobile. Built using **Jetpack Compose**, **Material Design 3 (M3)**, **Room Database**, and **Retrofit** with custom OkHttp simulation interceptors.

## Key Architectural Highlights

1. **Offline-First Synchronization Engine**: Uses a local-first Room database to store issues, utilizing custom sync states (`SYNCED`, `PENDING_INSERT`, `PENDING_UPDATE`, `PENDING_DELETE`) to maintain a local outbox queue.
2. **Exponential Backoff Retry Mechanism**: Integrates safe retry logic with exponential backoff on network failures, preventing server stampede while ensuring data consistency.
3. **Draft Auto-Save Persistence**: Automatically caches half-written issue reports into a dedicated Room table on every keystroke, safeguarding user inputs across configuration changes, application crashes, or process deaths.
4. **Interactive Network Simulator**: Features an interactive dashboard to simulate network online/offline transitions, and 500 internal server errors, allowing developers to visually test local queueing, error-handling, and auto-sync retries in real-time.

---

## Architectural Schema

### Local SQLite Database (Room)
- **`issues` Table**:
  - `id`: String (UUID generated offline to prevent server duplication conflicts)
  - `title`: String (Issue Title)
  - `description`: String (Steps to reproduce and details)
  - `priority`: Enum (`LOW`, `MEDIUM`, `HIGH`)
  - `status`: Enum (`OPEN`, `IN_PROGRESS`, `CLOSED`)
  - `createdAt`: Long (Epoch milliseconds)
  - `syncState`: Enum (`SYNCED`, `PENDING_INSERT`, `PENDING_UPDATE`, `PENDING_DELETE`)
  - `syncAttempts`: Int (Counter for failed synchronizations)
  - `lastSyncAttempt`: Long (Timestamp of last attempt)
- **`issue_drafts` Table**:
  - `id`: String ("current_draft" singleton)
  - `title`: String
  - `description`: String
  - `priority`: String
  - `lastUpdated`: Long

### Retrofit Remote Sync API (`BugTrackerApiService`)
- `GET /issues`: Retrieves all server-side issues.
- `POST /issues`: Uploads a newly reported issue.
- `PUT /issues/{id}`: Updates status, priority, or content of an issue.
- `DELETE /issues/{id}`: Deletes an issue on the server.

---

## Git Workflow Strategy

This project follows an industry-standard git branching and release strategy:
- **`main`**: The stable branch containing production-ready code.
- **`feature/offline-sync`**: Completed development branch for Room database, Retrofit models, and MVVM repository synchronization logic.
- **`hotfix/compile-fix`**: Completed emergency branch resolving theme/modifier syntax parameters and resolving imports.
- **Tags**: Release snapshots (e.g. `v1.0`) tag stable codebases.

---

## How to Test the Offline-First Sync
1. Open the application in the Streaming Android Emulator.
2. Click **Add Issue FAB** (+) and type a title. Notice that if you close the dialog or rotate the screen, your input is safely preserved and pre-filled!
3. Click **Report Bug** to submit. The issue is saved in the local list and immediately uploaded to the server (indicated by a green **Synced** badge).
4. Turn **Online State** to **Disconnected** on the Simulator dashboard.
5. Create a new issue ticket. It immediately renders on-screen with an orange **Queued Offline (Pending Post)** badge, showing it is queued locally in Room.
6. Toggle **Simulate 500** to ON, and turn **Online State** back to **Connected**.
7. Click **Retry Sync**. The sync attempts will fail, incrementing the diagnostics error count in the card footer.
8. Turn **Simulate 500** to OFF. The applet will execute an exponential retry or manual retry, successfully uploading all offline-queued tickets to the server and updating their sync badges to green **Synced**!
