# Diagrams

These diagrams use **Mermaid**, which GitHub and many Markdown viewers draw automatically.
To export images, paste a diagram into https://mermaid.live and download it as PNG or SVG.

## Layered architecture

```mermaid
flowchart TB
    subgraph Presentation["Presentation layer (ui.*)"]
        LF[LoginFrame / RegistrationFrame]
        AD[AdminDashboardFrame + pages]
        RD[ResidentDashboardFrame + pages]
        DLG[Dialogs]
    end
    subgraph Business["Business logic layer"]
        AUTH[AuthenticationService]
        RS[ResidentService]
        CS[ComplaintService]
        SRS[ServiceRequestService]
        DS[DashboardService]
        REP[ReportService]
        AUD[AuditService]
        SEC[AccessGuard / PasswordHasher / InputValidator]
        subgraph DSA["Custom DSA"]
            HT[CustomHashTable]
            CQ[CircularQueue]
            PQ[BinaryHeapPriorityQueue]
            MS[MergeSort]
            BS[BinarySearch]
        end
    end
    subgraph Data["Data access layer"]
        DAO[UserDAO / ResidentDAO / ComplaintDAO / ServiceRequestDAO / AuditLogDAO]
        CP[ConnectionProvider]
    end
    DB[(MySQL 8)]

    LF --> AUTH
    AD --> RS & CS & SRS & DS & REP & AUD
    RD --> RS & CS & SRS & DS
    DLG --> RS & CS & SRS & AUTH
    RS --> HT & MS
    CS --> PQ & MS
    SRS --> CQ & MS & BS
    REP --> MS & PQ
    AUTH & RS & CS & SRS & DS & REP --> SEC
    AUTH & RS & CS & SRS & DS & REP & AUD --> DAO
    DAO --> CP --> DB
```

## Entity-relationship diagram

```mermaid
erDiagram
    users ||--o| residents : "has profile"
    residents ||--o{ complaints : files
    residents ||--o{ service_requests : submits
    users ||--o{ audit_logs : performs
```

Full column list: [DATABASE_DESIGN.md](../database/DATABASE_DESIGN.md).

## Complaint lifecycle

```mermaid
stateDiagram-v2
    [*] --> Submitted
    Submitted --> UnderReview
    Submitted --> InProgress
    UnderReview --> InProgress
    Submitted --> Resolved
    UnderReview --> Resolved
    InProgress --> Resolved
    Submitted --> Rejected
    UnderReview --> Rejected
    InProgress --> Rejected
    Resolved --> [*]
    Rejected --> [*]
```
(`InProgress` can also move back to `UnderReview`. The only rules are: no return to Submitted,
and Resolved/Rejected are final.)

## Service request lifecycle and intake queue

```mermaid
flowchart LR
    R[Resident submits] -->|enqueue at rear| Q[[Circular intake queue<br/>status: Submitted]]
    Q -->|Accept Next = dequeue front| P[Pending]
    P --> PR[Processing] --> C[Completed]
    Q -. reject .-> X[Rejected]
    P -. reject .-> X
    PR -. reject .-> X
```

## Login sequence

```mermaid
sequenceDiagram
    actor U as User
    participant L as LoginFrame
    participant W as SwingWorker
    participant A as AuthenticationService
    participant D as UserDAO
    participant DB as MySQL
    U->>L: username + password, click Log In
    L->>W: runAsync (button disabled)
    W->>A: login(username, password)
    A->>D: findByUsername
    D->>DB: SELECT ... WHERE username = ?
    DB-->>D: row
    A->>A: BCrypt.checkpw, isActive?
    A->>D: updateLastLogin
    A-->>W: User
    W-->>L: on EDT: open Admin or Resident dashboard
```
