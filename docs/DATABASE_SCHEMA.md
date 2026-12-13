# Firestore schema

The repository uses `DEFAULT_CLUB_ID = "c1"` and stores club events beneath the club document. User profiles and the directory are separate documents. Firestore is the active data source; Room tables are currently unused by the repository.

```mermaid
erDiagram
  USER ||--|| MEMBER : "uid"
  CLUB ||--o{ EVENT : contains
  EVENT ||--o{ REGISTRATION : has
  MEMBER ||--o{ TASK : assigned
  EVENT o|--o{ TASK : relates
```

| Path | Document key | Important fields | Relationship / access |
| --- | --- | --- | --- |
| `users/{uid}` | Firebase Auth UID | `id`, `email`, `fullName`, `role`, `isAdmin`, `initials`, timestamps | One profile per account; public signup creates `member` only |
| `members/{uid}` | Auth UID for self-created directory profile; repository also supports organizer-created records | `id`, `name`, `email`, `role`, `initials`, `status`, `joinedDate` | Directory record corresponding to a user; organizer can manage others |
| `clubs/{clubId}` | Club identifier, default `c1` | `name` and club metadata | Organizer-controlled metadata |
| `clubs/{clubId}/events/{eventId}` | Generated event ID | `title`, `description`, `date`, `time`, `venue`, `category`, `organizer`, `expectedParticipants`, `registeredCount`, `registrationDeadline`, `status`, `isPublished`, `createdBy`, timestamps | Event belongs to a club; app reads and writes this nested path |
| `clubs/{clubId}/events/{eventId}/registrations/{uid}` | Registering account UID | `id`, `clubId`, `eventId`, `studentUid`, `studentName`, `studentEmail`, `registeredAt`, `status` | One registration per user and event; participant list intended for organizers |
| `tasks/{taskId}` | Generated task ID | `title`, `description`, `assignedMemberId`, `assignedMemberName`, `dueDate`, `priority`, `status`, nullable `eventId`, `createdBy`, timestamps | Optional links to directory member and event; task collection currently top-level |

## Registration transaction

Repository operations read event and registration, validate status/deadline/capacity, then atomically write the registration and increment `registeredCount`. Cancellation changes status to `Cancelled` and decrements the count. Re-registration overwrites the user's cancelled record. These operations are not yet wired to a Compose screen. The count is denormalized; correctness depends on transaction usage and rules constraining matching count changes.

## Model mapping notes

- Model roles normalize to `member`, `organizer`, or recognized legacy privileged labels such as `admin`, `president`, and `coordinator`; authorization helpers and Firestore rules recognize those privileged roles.
- Event dates and task due dates are stored as strings; registration timestamps use Firestore server timestamps and map to epoch milliseconds.
- `registrationDeadlineTimestamp` is additionally written to events, but current app-side validation uses the date string.
- Unrecognized collection paths are denied by the catch-all rule.

## Security rule alignment

Deploy `firestore.rules` as written and validate with the Firebase Emulator Suite before production. Rules protect role fields on self-service profile updates, restrict management writes, and constrain registration documents to the authenticated UID. Keep private admin changes outside the public client.
