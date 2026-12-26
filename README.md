# IncidentOps AI

IncidentOps AI is a multi-module Java 21 platform combining four practical AI engineering patterns in one cohesive system: asynchronous structured incident triage over RabbitMQ, role-filtered runbook RAG with source citations on PostgreSQL `pgvector`, a tool-calling operational assistant with human-in-the-loop escalation guards, and a standalone Picocli developer CLI sharing the core AI library.

> [!NOTE]
> Built with **Java 21**, **Gradle (Kotlin DSL)**, **LangChain4j**, **Spring Boot 3**, **RabbitMQ**, **PostgreSQL 16 + `pgvector`**, **Picocli**, and **Ollama** by default (with an `api` profile for external OpenAI-compatible providers).

![IncidentOps AI CLI Demo](docs/assets/demo.gif)

## Architecture

```mermaid
flowchart LR
    subgraph "ops-cli (Picocli)"
        CLI["LogAnalyzerCommand"]
    end

    subgraph "ai-core (Pure Java + LangChain4j)"
        Classifier["IncidentClassifier"]
        RagChain["RunbookRagService"]
        Assistant["IncidentAssistant"]
        LogAnalyzer["LogAnalyzer"]
        Models["Structured Records & Model Factory"]
    end

    subgraph "ops-server (Spring Boot 3)"
        Rest["REST Controllers"]
        Producer["RabbitMQ Producer"]
        Worker["RabbitMQ Consumer + Retry/DLQ"]
        Tools["Java @Tool Services"]
        Repo["Spring Data / JDBC + PgVectorStore"]
    end

    subgraph "Infrastructure (Docker Compose)"
        RMQ["RabbitMQ + Management UI"]
        PG["PostgreSQL + pgvector"]
        LLM["Ollama (default) / External API"]
    end

    CLI --> LogAnalyzer
    CLI -.->|"optional --submit HTTP"| Rest
    Rest --> Producer
    Producer --> RMQ
    RMQ --> Worker
    Worker --> Classifier
    Worker --> Repo
    Rest --> RagChain
    Rest --> Assistant
    Assistant --> Tools
    Tools --> Repo
    RagChain --> Repo
    Models <--> LLM
```

## Incident & Assistant Lifecycle

```mermaid
sequenceDiagram
    actor Client
    participant API as ops-server REST API
    participant RMQ as RabbitMQ (incidents.ingest)
    participant Worker as IncidentIngestWorker
    participant AI as LangChain4j (Ollama / API)
    participant DB as PostgreSQL (pgvector)
    participant DLQ as RabbitMQ (incidents.dlq)

    Client->>API: POST /api/incidents
    API->>DB: Save Incident (PENDING)
    API->>RMQ: Publish IncidentIngestMessage
    API-->>Client: 202 Accepted

    RMQ->>Worker: Deliver message (prefetch=1)
    Worker->>AI: Classify into IncidentClassification record
    alt Valid classification
        Worker->>DB: Save CLASSIFIED fields + vector(384) embedding
        Worker-->>RMQ: ACK
    else Retries exhausted
        Worker->>DB: Mark status = FAILED
        Worker-->>RMQ: NACK -> incidents.dlq
    end
```

## Database Schema

```mermaid
erDiagram
    INCIDENTS {
        uuid id PK
        varchar status
        varchar reporter
        varchar source
        text raw_description
        varchar category
        varchar severity
        varchar affected_service
        text summary
        jsonb suggested_tags
        vector embedding
        timestamptz created_at
        timestamptz updated_at
    }

    INCIDENT_ESCALATIONS {
        uuid id PK
        uuid incident_id FK
        varchar target_team
        text reason
        varchar confirmed_by
        timestamptz created_at
    }

    RUNBOOK_DOCUMENTS {
        uuid id PK
        varchar title
        varchar source_path UK
        varchar service_name
        varchar access_level
        varchar content_hash
        timestamptz indexed_at
    }

    RUNBOOK_CHUNKS {
        uuid id PK
        uuid document_id FK
        int chunk_index
        text content
        jsonb metadata
        vector embedding
    }

    CHAT_MESSAGES {
        uuid id PK
        varchar session_id
        varchar role
        text content
        timestamptz created_at
    }

    INCIDENTS ||--o{ INCIDENT_ESCALATIONS : "has"
    RUNBOOK_DOCUMENTS ||--o{ RUNBOOK_CHUNKS : "contains"
```

## Quick Start

### 1. Start Infrastructure (PostgreSQL + `pgvector`, RabbitMQ, Ollama)

If Ollama runs natively on your host, start PostgreSQL and RabbitMQ only:

```bash
docker compose up -d postgres rabbitmq
```

Or include the Dockerized Ollama profile and pull lightweight CPU-friendly models suited for 10–16 GiB RAM machines:

```bash
docker compose --profile ollama up -d
docker exec -it incidentops-ollama ollama pull qwen2.5:3b
docker exec -it incidentops-ollama ollama pull all-minilm
```

> [!TIP]
> On machines with 16+ GiB RAM or a GPU, you can switch `INCIDENTOPS_AI_CHAT_MODEL=qwen2.5:7b` for stronger JSON/tool-calling reliability, or activate the external API profile via `--spring.profiles.active=api` with `INCIDENTOPS_AI_API_KEY`.

### 2. Run Verification Suite

Requires JDK 21 and Docker (for Testcontainers):

```bash
./gradlew check
```

### 3. Run the Backend Server

```bash
./gradlew :ops-server:bootRun
```

RabbitMQ Management UI is available at `http://localhost:15672` (default credentials `incidentops` / `incidentops`), and Actuator health/metrics at `http://localhost:8080/actuator/health` and `/actuator/metrics`.

### 4. Build and Run the CLI (`ops-cli`)

```bash
./gradlew :ops-cli:installDist
./ops-cli/build/install/ops-cli/bin/ops-cli analyze-log /path/to/app.log --service orders-service
```

Analyze from `stdin`, print JSON, and submit directly as an incident:

```bash
cat app.log | ./ops-cli/build/install/ops-cli/bin/ops-cli analyze-log - --service orders-service --submit --reporter dev@example.com
```

Short terminal commands for interacting with `ops-server` using default settings (`INCIDENTOPS_SERVER_URL`, `INCIDENTOPS_ROLE`, `INCIDENTOPS_SESSION_ID`, `INCIDENTOPS_REPORTER`, `INCIDENTOPS_ACTOR`):

```bash
# Ask runbook RAG (optional --service, --role, --top-k)
ops-cli ask "How do I diagnose HikariCP pool exhaustion?" --service orders-service --role DEV

# Chat with the operational assistant (uses default session 'cli-session')
ops-cli chat "Check orders-service status and escalate active DB incident to dba-oncall." --role SRE
ops-cli chat "Confirm escalation" --role SRE --confirm

# Submit an incident and wait for AI classification
ops-cli report "Orders service fails with HikariPool-1 timeout" --wait

# Check one incident or list recent incidents
ops-cli status
ops-cli status <incident-uuid>
```

## API Reference

| Method & Path | Purpose | Success Status |
| :--- | :--- | :--- |
| `POST /api/incidents` | Queue an incident for async LLM classification | `202 Accepted` |
| `GET /api/incidents/{id}` | Retrieve incident details and structured classification | `200 OK` |
| `GET /api/incidents?status=&severity=&service=` | List filtered incidents | `200 OK` |
| `POST /api/runbooks` | Index or re-index a runbook (replaces stale chunks) | `201 Created` |
| `POST /api/rag/query` | Query runbooks with role-filtered RBAC and citations | `200 OK` |
| `POST /api/assistant/chat` | Chat with the `@Tool` agent (confirmation-guarded escalations) | `200 OK` |

Errors follow RFC 7807 `ProblemDetail` (`400 Bad Request`, `404 Not Found`).

### Example Requests

Submit an incident:

```bash
curl -X POST http://localhost:8080/api/incidents \
  -H 'Content-Type: application/json' \
  -d '{
    "reporter": "alice@example.com",
    "source": "API",
    "rawDescription": "Orders service fails with HikariPool-1 - Connection is not available after 30000ms."
  }'
```

Index a runbook and query via RAG:

```bash
curl -X POST http://localhost:8080/api/runbooks \
  -H 'Content-Type: application/json' \
  -d '{
    "title": "Orders DB Pool Runbook",
    "sourcePath": "runbooks/orders-db.md",
    "serviceName": "orders-service",
    "accessLevel": "DEV",
    "content": "Inspect pg_stat_activity for idle-in-transaction sessions and verify leakDetectionThreshold."
  }'

curl -X POST http://localhost:8080/api/rag/query \
  -H 'Content-Type: application/json' \
  -d '{
    "question": "How do I diagnose HikariCP pool exhaustion?",
    "serviceName": "orders-service",
    "role": "DEV",
    "topK": 4
  }'
```

Chat with the operational assistant (two-step human confirmation for escalation):

```bash
curl -X POST http://localhost:8080/api/assistant/chat \
  -H 'Content-Type: application/json' \
  -d '{
    "sessionId": "op-42",
    "role": "SRE",
    "message": "Check orders-service status and escalate the active DB incident to dba-oncall.",
    "confirmedAction": false
  }'
```
