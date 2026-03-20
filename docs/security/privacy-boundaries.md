# Privacy Boundaries

## Data Categories

- user prompts
- voice transcriptions
- target repository metadata
- analytical summaries
- evidence records
- trace events
- local model routing metadata

## Local Vs External

- local-only by default: prompts, repository analysis, artifacts, model execution via Ollama
- permission-gated external only: documentation lookup and explicit user-approved verification flows

## Privacy Risks To Control

- raw prompt retention in trace or workspace
- storing sensitive project snippets longer than needed
- leaking local paths, credentials, or tokens into logs
- cross-task contamination inside shared workspace folders

## Hardening Direction

- minimize raw artifact retention
- prefer redacted summaries
- isolate task sessions
- keep permission gate mandatory for non-local networking
- define cleanup rules and retention defaults early
