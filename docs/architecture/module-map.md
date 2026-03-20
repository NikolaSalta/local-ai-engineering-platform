# Module Map

## Root Packages

- `com.localai.platform.settings`: persistent settings, configurable UI, Ollama endpoint configuration.
- `com.localai.platform.state`: immutable state models and session snapshots.
- `com.localai.platform.ui`: tool window factory and root UI composition.
- `com.localai.platform.ui.panels`: trace, memory, artifacts, composer, and controls panels.
- `com.localai.platform.actions`: user actions that delegate to services.
- `com.localai.platform.orchestration`: high-level task lifecycle coordination.
- `com.localai.platform.pipeline`: prompt interpretation and execution phase contracts.
- `com.localai.platform.context`: request context and target context models.
- `com.localai.platform.retrieval`: structural scan, representative selection, focused retrieval.
- `com.localai.platform.evidence`: evidence registry and answer gating.
- `com.localai.platform.artifacts`: analytical artifact persistence.
- `com.localai.platform.llm`: Ollama client and discovery models.
- `com.localai.platform.modelrouting`: routing policy and RAM-aware selection.
- `com.localai.platform.generation`: code/test/doc generation flows.
- `com.localai.platform.review`: security, privacy, architecture, quality review modes.
- `com.localai.platform.qa`: QA planning and validation scenarios.
- `com.localai.platform.memory`: memory budgeting and release recommendations.
- `com.localai.platform.microphone`: voice capture and transcription contracts.
- `com.localai.platform.security`: permission gates, safe logging rules, boundary enforcement.
- `com.localai.platform.util`: small shared helpers only.

## Dependency Direction

- `ui -> orchestration, state`
- `actions -> orchestration`
- `orchestration -> pipeline, retrieval, evidence, artifacts, llm, modelrouting, memory, security`
- `pipeline -> context, state`
- `retrieval -> artifacts, context, security`
- `evidence -> artifacts, context`
- `llm -> settings, security`
- `modelrouting -> llm, memory`
- `memory -> state`

## Forbidden Couplings

- `ui -> retrieval`
- `ui -> llm`
- `ui -> security policy internals`
- `retrieval -> ui`
- `evidence -> IntelliJ widget classes`
- `settings -> tool window UI state`
