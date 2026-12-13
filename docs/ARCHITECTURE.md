# Architecture

## Runtime shape

```mermaid
flowchart LR
  Activity[MainActivity] --> App[ClubTrackApplication]
  Activity --> Nav[MainAppNavGraph]
  Nav --> Screens[Compose screens]
  Screens --> VMs[Feature ViewModels]
  VMs --> Repo[ClubRepository]
  VMs --> AuthManager[AuthManager]
  AuthManager --> Repo
  Repo --> Auth[Firebase Auth]
  Repo --> DB[Cloud Firestore]
  VMs --> Planner[AiPlannerEngine]
  Planner --> AI[Firebase AI Logic]
  Planner --> Local[Local fallback plan]
```

`ClubTrackApplication` initializes Firebase and owns one `ClubRepository` and `AuthManager`. `MainActivity` creates screen-scoped ViewModels via factories. Compose observes StateFlows and calls ViewModel actions. The repository exposes Firestore snapshot listeners as `Flow<Resource<...>>`, plus suspend methods for writes. Auth state gates data listeners.

## Package map

| Package | Responsibility |
| --- | --- |
| `data/auth` | Input validation and user-facing Firebase Auth error translation |
| `data/repository` | Firestore paths, snapshot mapping, transactions, authorization checks and auth/profile synchronization |
| `data/models` | User, member, event, registration, task, club and event-plan data types |
| `data/ai` | Firebase AI Logic request, JSON parsing and deterministic local fallback |
| `data/db`, `data/dao` | Room database definitions; currently not connected to the active repository flow |
| `ui/navigation` | Login/register and main dashboard container, tabs, event detail and planner routes |
| `ui/screens` | Compose presentation for dashboard, events, details, tasks, directory, auth, and planner |
| `ui/viewmodels` | Screen state, filtering, operation orchestration and repository calls |
| `ui/components`, `ui/theme` | Shared components and Material theme |

## Navigation

```mermaid
stateDiagram-v2
  [*] --> Login: no Firebase user
  [*] --> Dashboard: Firebase session exists
  Login --> Register: create account
  Register --> Dashboard: profile creation succeeds
  Login --> Dashboard: sign in succeeds
  Dashboard --> Events: bottom tab
  Dashboard --> Tasks: bottom tab
  Dashboard --> Members: bottom tab
  Dashboard --> EventDetail: select event
  Dashboard --> CreateEvent: organizer action
  Dashboard --> AIPlanner: planner action
  Dashboard --> Login: logout or auth state cleared
```

The main container hosts the four bottom tabs. Event detail, event creation, and AI planner are separate navigation destinations. Auth state changes redirect to login when the session is cleared.

## State and synchronization

`ClubRepository` listens to Firebase Auth state and only attaches the member/event/task/profile Firestore listeners while a UID is active. Writes use coroutine `await()`, and repository event registration/cancellation methods use Firestore transactions to update the registration document and event count together. Those methods currently have no Compose/ViewModel entry point. Errors are returned as `Result` or `Resource.Error`; ViewModels combine repository streams with local search/filter/submission state.

Room schemas and DAOs exist, but no repository code invokes them. They should not be described as offline persistence or synchronization.

## Permissions

UI capability flags are derived from the signed-in user for directory administration. Repository methods also check organizer status for privileged writes. `firestore.rules` is the authoritative client-access boundary and should be tested against the actual deployed rules. Public registration always assigns `member`; promotions need a trusted admin operation.
