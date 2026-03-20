# Local AI Engineering Platform

Local-first IntelliJ IDEA plugin platform for repository analysis, evidence-gated engineering workflows, local Ollama routing, temporary analytical workspaces, and traceable execution.

## Goals

- Keep Ollama at `http://127.0.0.1:11434` as the primary AI runtime.
- Use `Java 17` as the baseline runtime and build target.
- Separate UI, orchestration, retrieval, evidence, workspace, memory, and security concerns.
- Build repository understanding incrementally with disk-backed analytical artifacts.
- Expose execution trace, model routing, evidence status, and RAM-aware guidance inside the IDE.
- Keep the platform usable without remote LLM dependencies.

## Delivery Order

1. Architecture and documentation foundation.
2. IntelliJ plugin bootstrap and settings.
3. Ollama discovery, routing, request interpretation, and target resolution.
4. Temporary workspace, retrieval, evidence registry, and answer gate.
5. Traceability panels, RAM panel, execution controls, and validation flows.

## Core Principles

- Accuracy over speed.
- Evidence before synthesis.
- Disk-backed analysis over RAM-heavy state.
- Explicit target isolation.
- Permission-gated external access.
- Documentation and tests evolve with implementation.

## Planned Runtime Structure

- IntelliJ tool window as the main operator surface.
- Explicit `Agent` tab as the primary place to paste a function/request and press `Start Agent`.
- `Agent` tab includes a live output block and session-scoped run history for Ollama streaming responses.
- `Agent` tab also exposes explicit model selection, a stream activity indicator, and a separate diagnostics block next to the final answer surface.
- `Agent` tab includes a `Refresh Models` action and an explicit active-model badge next to the stream indicator.
- `Refresh Models` now exposes loading/disabled state, `Models: N discovered`, and `Last refresh: ...` feedback inside the same Agent surface.
- Large `Agent` prompts now go through explicit recognition, partitioning, execution-graph planning, reconciliation, and structured synthesis instead of one flat model call.
- `Agent` surface now includes a compact `Model evolution` block with product-model alias, recommended evolution path, dataset readiness, and replacement / rollback status.
- Application and project services for stateful platform behavior.
- Temporary analytical workspace outside the source tree.
- Ollama gateway with model discovery and RAM-aware routing.
- Evidence registry and answer gate before final output.

## Verification Expectations

- `./gradlew build`
- `./gradlew test`
- `./gradlew runIde` for sandbox verification when the bootstrap is ready

### Faster local sandbox (`runIde`)

Gradle may run `buildSearchableOptions` before the main IDE sandbox; that launches an extra headless `traverseUI` pass (looks like a second IDE process). To skip it during day-to-day UI work:

```bash
./gradlew runIde -PlocalAi.skipSearchableOptions=true
```

Alias without typing `-P` every time:

```bash
./gradlew runIdeQuick
```

Trade-off: searchable-options index for **Settings search** over this plugin’s configurable UI may be stale or missing until you run a full `./gradlew buildPlugin` / `buildSearchableOptions` without the flag.

## Documentation Map

- `docs/architecture/system-overview.md`
- `docs/architecture/globalai-ux-ui-architecture-spec.md`
- `docs/architecture/model-evolution-and-replacement.md`
- `docs/architecture/module-map.md`
- `docs/architecture/execution-pipeline.md`
- `docs/architecture/workspace-lifecycle.md`
- `docs/architecture/model-routing.md`
- `docs/architecture/memory-strategy.md`
- `docs/architecture/traceability-and-controls.md`
- `docs/security/privacy-boundaries.md`
- `docs/security/network-and-permissions.md`
- `docs/testing/test-strategy.md`
- `docs/roadmap/implementation-phases.md`
- `docs/roadmap/engineering-log.md`
