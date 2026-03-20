# Engineering Log

## 2026-03-19

### Phase 1 Foundation

- Created architecture-first documentation set for the IntelliJ plugin platform.
- Fixed module boundaries before writing code so orchestration does not drift into UI classes.
- Established workspace isolation, memory strategy, model routing policy, and test strategy.

### Phase 2-5 Baseline Implementation

- Added Gradle IntelliJ plugin bootstrap files: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.gitignore`.
- Registered plugin entry points in `src/main/resources/META-INF/plugin.xml`.
- Implemented persistent settings and IDE configurable for Ollama endpoint, external lookup gate, retention, and RAM budget.
- Implemented baseline orchestration pipeline with prompt analysis, target resolution, execution planning, workspace creation, repository scan, evidence gating, model routing, and trace publication.
- Added tool window UI with composer, trace panel, RAM panel, artifact panel, and Stop/Pause/Resume/Clear controls.
- Added baseline tests for routing, target resolution, workspace isolation, repository scan, answer gate, control state machine, and plugin.xml registration.

### Verification Notes

- IDE diagnostics report no linter errors in `src/main/kotlin` and `src/test/kotlin`.
- Build baseline aligned to `Java 17` after correcting the initial toolchain mismatch in `build.gradle.kts`.
- Added Gradle wrapper manually from official Gradle 8.10.2 distribution resources because the environment did not have a local `gradle` binary.
- Initial `./gradlew test` on `ideaIC 2024.3` failed during IntelliJ artifact resolution because `gradle-intellij-plugin 1.17.4` could not parse the bundled Kotlin plugin descriptor.
- Retrying on `2024.2.5` still confirmed that `gradle-intellij-plugin 1.x` is unsupported for `242+`, so the platform baseline was moved to the compatible `2024.1.7` / `241` line.
- Replaced experimental `kotlin.io.path.deleteRecursively()` usage in `WorkspaceManagerService` with explicit `java.nio.file.Files` traversal and deletion logic so Kotlin compilation can proceed without opt-in errors.
- Fixed a real RAM-routing bug in `ModelRoutingService`: `qwen3:1.7b` had been misclassified as `7b` because of pattern ordering in memory estimation.
- Verified wrapper bootstrap with `./gradlew --version`.
- Verified tests with `./gradlew test` after the build-matrix and routing fixes: passed.
- Verified package build with `./gradlew build`: passed.
- Verified sandbox startup with `./gradlew runIde`: passed to the point where `build/idea-sandbox/system/log/idea.log` recorded `Loaded custom plugins: Local AI Engineering Platform (0.1.0)`.
- Added an explicit `Agent` tab in the tool window with a visible input area and `Start Agent` button so IDEA users have a clear place to paste a function/request and start execution.
- Fixed `LocalAiOrchestratorService` wiring to use IntelliJ-supported project-service construction. This removes the runtime risk where the tool window could fail when it first requested the orchestrator service.
- Expanded the execution state with `AgentOutputSnapshot` and session-scoped run history so the tool window can render current output and previous runs through the same snapshot channel.
- Added Ollama `/api/generate` streaming support and NDJSON chunk parsing, keeping raw transport details inside the client instead of the UI.
- Upgraded the `Agent` tab into a real execution surface with current output, run history, and streaming-aware control states.
- Added explicit model selection (`Auto` + discovered local models), a visible stream activity indicator, and a `Final answer` / `Diagnostics` split inside the `Agent` tab so user-facing output is separated from execution metadata.
- Added a `Refresh Models` button to rescan local Ollama models on demand and an active-model badge beside the stream indicator so the effective model is always visible during execution.
- Extended the refresh UX with disabled/loading state, discovered-model count, and a last-refresh timestamp so model discovery gives immediate operator feedback without leaving the `Agent` tab.
- Added typed prompt decomposition contracts (`complexity`, `archetypes`, `partitions`, `execution graph`) and upgraded planning from a flat phase list to graph-aware execution metadata.
- Extended orchestration with partition execution, reconciliation, structured synthesis input, and trace-safe prompt handling so large prompts are decomposed before the final Ollama call.
- Added tests for prompt recognition, graph ordering, routing phase profiles, trace-safe synthesis input, and Agent diagnostics projection for graph metadata.
- Fixed a real Agent progress bug: orchestration now publishes intermediate snapshots for prompt recognition, target resolution, planning, workspace prep, scan, partition levels, and reconciliation instead of waiting too long before the next UI-visible update.
- Moved tool window snapshot delivery onto an EDT-friendly path and replaced the misleading pre-stream `Waiting for model output...` text with honest local progress messages for graph/workspace execution.
- Added regression coverage for non-streaming running progress and trace rendering with node identifiers so progress visibility does not regress silently.
- Fixed a real IntelliJ runtime-crash in `MemoryBudgetService`: the light service is now final, and RAM-budget testability was moved from service inheritance to a narrow memory-budget contract used by `ModelRoutingService`.
- Made the Agent text surfaces resilient for large prompts and long answers by moving the composer input and status block onto scrollable panels, and fixed a stale model-refresh snapshot path that could overwrite a completed final response after `response-complete`.
- Polished the Agent UX further by persisting both `OnePixelSplitter` proportions, adding stick-to-bottom auto-scroll for streaming answers without stealing manual scroll position, and using an IntelliJ editor-backed prompt surface in runtime with a safe fallback for lightweight panel tests.
- Fixed a real Agent layout regression where `Final answer`, `Diagnostics`, and `Run history` could collapse out of view under a large composer/status stack; the tab now uses a dedicated top-level vertical splitter so the response workspace remains visible by default.
- Added a dedicated `GlobalAI` product/UX architecture specification that audits the current Agent interaction model and defines a planning-first narrative execution redesign before any large-scale UI implementation begins.
- Added a dedicated `Model Evolution and Replacement` architecture block covering base-model selection, product aliasing, curated dataset building, staged local improvement paths, runtime replacement/rollback, and separable export/import packaging.
- Added the first runtime baseline for `Model Evolution and Replacement`: new model-evolution manifests/config/state, registry and replacement services, curated dataset candidate export, and a visible Agent-side overview block.

### Run lifecycle / tool window

- `buildSearchableOptions` can be skipped for faster sandbox: `-PlocalAi.skipSearchableOptions=true`, or `./gradlew runIdeQuick` (sets the same flag; avoids the extra `traverseUI` helper JVM; trade-off: Settings searchable-options index may not be refreshed for the plugin UI).
- `Local AI` tool window: guard against duplicate `Content`, `content.setDisposer(panel)` after `createContent` so `LocalAiToolWindowPanel.dispose()` runs and `ExecutionTraceService` listeners are removed; dev-only lifecycle logs when `-Dlocal.ai.dev.mode=true`.
- GlobalAI answer viewport: control bar now follows `snapshot.agentOutput.currentStatus` (same source as UI); persisted splitter proportions are clamped so invalid `0` values cannot collapse panels; during `RUNNING`/`PAUSED` the answer area shows live stage + trace text (not only after Ollama streaming); slightly smaller composer height and lower min sizes so the progressive answer region stays visible.
- GlobalAI layout follow-up: separate clamp ranges for vertical vs horizontal splitters (main column never below ~52% width); removed oversized `minimumSize` on diagnostics scroll (was forcing overlap); progressive answer header uses vertical stack instead of `BorderLayout.CENTER` on status; `COMPLETED`/`FAILED`/`STOPPED` scroll answer to **top** so the full text is readable; `COMPLETED` empty body falls back to history `responsePreview`; default main/diagnostics proportion ~82/18.
- GlobalAI tool window **tabbed UI**: **Запрос** (header + composer), **Ответ** (full answer + verdict), **Выполнение** (live processing), **Контекст** (request reference + model evolution), **Диагностика** (RAM/diagnostics/artifacts); auto-switch to **Ответ** on first `STREAMING`/`COMPLETED` transition; removed horizontal/vertical splitter shell in favor of `JTabbedPane`.

### Next Steps

- Extend repository understanding with focused retrieval, richer evidence categories, and synthesis validation.
- Add generation, review, QA, and permission-gated external lookup flows on top of the current baseline.
