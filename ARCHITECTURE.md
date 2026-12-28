# IndustryIQ Architecture

## System context
IndustryIQ is a modular monolith. The backend owns identity, equipment/document metadata, ingestion orchestration, retrieval, troubleshooting, and evaluation. The frontend is a separate React SPA. PostgreSQL stores relational data, full-text vectors, and embeddings. Ollama serves local embedding and chat models.

```mermaid
flowchart LR
  U[Engineer / Admin] --> FE[React + TypeScript]
  FE --> API[Spring Boot REST API]
  API --> SEC[Spring Security / JWT]
  API --> EQ[Equipment & Revision]
  API --> DOC[Document Management]
  DOC --> JOB[Bounded Ingestion Executor]
  JOB --> PDF[PDFBox Page Extraction]
  PDF --> CH[Fixed / Semantic Chunking]
  CH --> EMB[Ollama Embeddings]
  EMB --> DB[(PostgreSQL + pgvector + FTS)]
  API --> RET[Retrieval: Vector / Keyword / Hybrid]
  RET --> RRF[Reciprocal Rank Fusion]
  RRF --> RR[Optional Reranker]
  RR --> CTX[Evidence Context Builder]
  CTX --> LLM[Ollama Chat Model]
  LLM --> CV[Grounded Citation Validator]
  CV --> API
  API --> EVAL[Evaluation Engine]
  EVAL --> DB
```

## Document processing sequence
```mermaid
sequenceDiagram
  actor Admin
  participant API as Document API
  participant DB as PostgreSQL
  participant Worker as Bounded Worker
  participant PDF as PDFBox
  participant Ollama
  Admin->>API: Upload PDF + equipment/revision metadata
  API->>API: Validate size/type and SHA-256
  API->>DB: Persist UPLOADED (unique checksum policy)
  API-->>Admin: 202 Accepted + document ID
  API->>Worker: Enqueue document ID
  Worker->>DB: Mark PROCESSING
  Worker->>PDF: Extract text by page
  PDF-->>Worker: Page text
  Worker->>Worker: Chunk + enrich metadata
  Worker->>Ollama: Generate embeddings
  Ollama-->>Worker: Vectors
  Worker->>DB: Persist chunks/vectors transactionally
  Worker->>DB: Mark COMPLETED
```

## Question-answer sequence
```mermaid
sequenceDiagram
  actor Engineer
  participant API
  participant RET as Retrieval Service
  participant DB as PostgreSQL
  participant LLM as Ollama
  Engineer->>API: Question + selected equipment
  API->>RET: Validated query and filters
  RET->>DB: Vector + full-text retrieval with eligible revisions
  DB-->>RET: Ranked candidate chunks
  RET->>RET: RRF and optional reranking
  RET-->>API: Evidence set
  API->>LLM: Prompt + selected excerpts only
  LLM-->>API: Structured answer with claimed citations
  API->>API: Validate citation IDs against retrieved evidence
  API-->>Engineer: Answer, excerpts, page/revision, evidence status
```

## Key invariants
1. Every chunk points to one document revision and equipment record where applicable.
2. Retrieval applies equipment and revision eligibility before model context construction.
3. A citation is accepted only when its chunk ID was in the retrieval result for that request.
4. Historical revisions remain available; superseded revisions are excluded from current-procedure retrieval by default.
5. An empty or weak evidence set produces an insufficient-evidence response, not fabricated steps.
