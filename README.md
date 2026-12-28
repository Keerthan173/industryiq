# IndustryIQ
**Evidence-Grounded Industrial Troubleshooting & RAG Evaluation Platform**

IndustryIQ is a Java-first modular monolith for equipment-aware document ingestion, traceable industrial troubleshooting, and reproducible RAG retrieval evaluation. It is an engineering decision-support tool, not a certified safety system or substitute for approved procedures and qualified personnel.

## Current state
This repository is in its foundation phase. See [DEVELOPMENT_STATUS.md](DEVELOPMENT_STATUS.md) for verified and pending work. The initial dashboard/schema do not imply that ingestion, RAG, or evaluation is complete.

## Stack
Java 21 · Spring Boot 4.2.1 · Spring AI 2.1.1 · PostgreSQL 17 + pgvector · Ollama · React · TypeScript · Vite · Flyway · PDFBox.

Spring AI 2.1.x aligns with Spring Boot 4.2.x. See the [Spring AI setup guide](https://docs.spring.io/spring-ai/reference/get-started/project-setup.html) and [Spring Boot requirements](https://docs.spring.io/spring-boot/system-requirements.html).

## Prerequisites
JDK 21, Maven 3.9+, Node.js 22.12+, npm, Docker Compose v2, and Ollama.

## Local start (after prerequisites are installed)
```bash
docker compose up -d postgres
cd backend && mvn spring-boot:run
# In another terminal
cd frontend && npm install && npm run dev
```
Backend health: http://localhost:8080/api/v1/health · Frontend: http://localhost:5173

The initial migration provisions a 768-dimensional embedding column. Confirm the selected embedding model's output dimension before enabling ingestion; never pad/truncate vectors silently.

## Safety
Generated recommendations must be tied to retrieved evidence. Insufficient evidence must be stated clearly. Retrieved document text is untrusted input and cannot override system policy. This system does not certify procedures or replace qualified personnel.

## Docs
[Architecture](ARCHITECTURE.md) · [Plan](PROJECT_PLAN.md) · [Status](DEVELOPMENT_STATUS.md) · [Database](docs/database-design.md) · [RAG](docs/rag-pipeline.md) · [Evaluation](docs/evaluation-methodology.md) · [Setup](docs/setup-guide.md) · [API](docs/api-documentation.md) · [Security](docs/security.md) · [Limitations](docs/limitations.md)
