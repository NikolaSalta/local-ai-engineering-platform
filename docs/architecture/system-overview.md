# System Overview

## Mission

The platform is a local-first IntelliJ plugin that interprets engineering requests, resolves the active target, builds repository understanding in stages, routes work to local Ollama models, and only releases strong conclusions after evidence validation.

## Top-Level Components

- `ui`: tool window, composer, trace panel, artifact panel, RAM panel, control bar.
- `settings`: persistent plugin settings and Ollama connection configuration.
- `state`: project session state and execution state snapshots.
- `orchestration`: task lifecycle and cross-service coordination.
- `pipeline`: request interpretation and phase execution pipeline.
- `retrieval`: staged repository scanning and focused retrieval.
- `evidence`: evidence registry, contradiction tracking, answer gate.
- `artifacts`: disk-backed analytical artifact store.
- `llm` and `modelrouting`: Ollama access, model discovery, routing policy.
- `memory`: RAM budget estimation and release guidance.
- `security`: permission gate, boundary checks, safe logging policy.

## Architectural Boundaries

- UI never owns orchestration logic.
- Orchestration never reads raw UI state directly.
- Retrieval writes analytical state to disk-backed workspace artifacts.
- Evidence gate decides whether synthesis may proceed.
- Security policy constrains network, file, and logging behavior across layers.

## Execution Shape

1. User enters prompt or voice transcription.
2. Prompt is analyzed and classified.
3. Target is resolved explicitly.
4. Execution strategy is planned.
5. Temporary analytical workspace is prepared.
6. Retrieval phases collect evidence.
7. Evidence gate validates sufficiency.
8. Model routing selects local Ollama backend.
9. Output, artifacts, trace, and memory advice are surfaced in the UI.
