# IndustryIQ — Project Plan

## Product goal
An equipment-aware industrial knowledge platform that ingests versioned PDF manuals, retrieves traceable evidence, produces constrained troubleshooting reports, and measures retrieval quality against a curated ground-truth dataset.

## Architecture principles
- Java 21 modular monolith; React/TypeScript frontend.
- PostgreSQL is the system of record and pgvector + PostgreSQL full-text search provide retrieval.
- Ollama keeps inference local; model identifiers and endpoints are configuration.
- Evidence and revision eligibility are enforced before generation.
- Deterministic retrieval metrics are separate from model-judged answer-quality metrics.
- No autonomous machine control and no safety certification claims.

## Phases and acceptance criteria
| Phase | Scope | Exit criteria |
|---|---|---|
| 0. Inspect and plan | Inspect workspace/toolchain; architecture and status docs | Existing assets preserved; constraints recorded; plan and diagrams checked in |
| 1. Foundation | Maven backend, React frontend, PostgreSQL/pgvector, Flyway, Compose, health/error handling | Backend compiles, frontend builds, migration runs, health endpoint responds |
| 2. Core domain | Equipment, documents/revisions, auth/RBAC, DTOs and APIs | CRUD, revision rules, authorization and persistence tests pass |
| 3. Ingestion | PDF validation, checksum, extraction, chunking, bounded async processing, embeddings | Idempotent ingestion and failure/retry behavior verified |
| 4. RAG | Vector/keyword/hybrid retrieval, RRF, optional reranking, constrained generation, citations | Evidence traceability and insufficient-evidence tests pass |
| 5. Evaluation | 50+ ground-truth questions, four experiments, metrics and persisted runs | Reproducible benchmark outputs generated from actual runs |
| 6. Troubleshooting UI | Equipment-scoped problem workflow and source evidence | End-to-end question flow usable |
| 7. Evaluation UI | Comparison, run history and question-level diagnostics | Charts display only persisted measured results |
| 8. Reliability/CI | Test suites, CI, logs, timings and regression checks | CI passes; deterministic quality gates active |
| 9. Final validation | Clean setup, Docker, migrations, tests, full workflows | All supported flows verified and limitations documented |

## Delivery rule
A feature is marked complete only after implementation and a meaningful verification. A configured integration that has not been run is marked unverified, not complete.
