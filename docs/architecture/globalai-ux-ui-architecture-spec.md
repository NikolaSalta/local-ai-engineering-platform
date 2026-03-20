# GlobalAI UX/UI Architecture Specification

## 1. Architect Review of Current GlobalAI UX/UI

### 1.1 Current Design Flaws

- Текущий `Agent` выглядит как набор технических панелей, а не как единая инженерная execution system.
- Пользователь видит `input`, `status`, `trace`, `artifacts`, но не видит цельный narrative path от вопроса к вердикту.
- Текущая вкладочная модель `Agent / Trace / RAM / Artifacts` заставляет переключаться между разными представлениями одного и того же прогона.
- `Final answer` и `Diagnostics` существуют как поверхности, но не организованы как главная газетная полоса результата и внутренней инженерной работы.
- `Start Agent` запускает backend flow, но UX не превращает это действие в явно наблюдаемый lifecycle.

### 1.2 Current Interaction Flaws

- Взаимодействие начинается как `paste -> Start`, но не показывает явного слоя понимания запроса до исполнения.
- У пользователя нет ощущения, что система сначала интерпретировала запрос, затем предложила план, и только потом начала действовать.
- Нет explicit pre-execution checkpoint для задач на код, архитектуру, файлы, API и системный дизайн.
- History, diagnostics и trace не формируют непрерывный narrative; они разнесены и воспринимаются как отладочные остатки.

### 1.3 Current State-Flow Flaws

- `ExecutionSnapshot` силён как backend snapshot, но UX отображает его как набор полей, а не как life-cycle story.
- `stage`, `currentNodeId`, `partitionCount`, `evidenceStatus` уже есть, но не конвертируются в человеко-понятные narrative blocks.
- Control flow построен вокруг `RUNNING / STREAMING / PAUSED / COMPLETED`, но пользовательский mental model не совпадает с этими техническими статусами.
- Один глобальный snapshot недостаточен для качественного разделения:
  - draft request,
  - interpreted request,
  - plan options,
  - selected plan,
  - execution feed,
  - final verdict.

### 1.4 Current Planning Flaws

- В системе уже есть `PromptAnalysisService`, `ExecutionPlannerService`, partitions и graph execution, но они почти не представлены пользователю.
- Planning-first логика существует внутри оркестрации, но отсутствует как отдельная UX-стадия.
- Для code-related задач сейчас нет обязательной UX-фазы:
  - architecture reading,
  - module structure,
  - class design,
  - dependency mapping,
  - file generation plan.

### 1.5 Current Execution-Visibility Flaws

- Текущий UX не даёт ощущения «живого исполнения вниз по ленте».
- Пользователь видит текстовые статусы и trace events, но не видит semantic progression.
- Промежуточные результаты не живут как отдельные раскрываемые блоки.
- Нет понятного разделения между:
  - what the system understood,
  - what the system plans,
  - what the system is doing now,
  - what the system already knows,
  - what the final verdict is.

### 1.6 Current Transparency Gaps

- Почему текущий UX не даёт доверия:
  - потому что система не демонстрирует reasoning path как продуктовый сценарий;
  - потому что пользователь видит технические панели, а не объяснённое движение к результату;
  - потому что финальный результат не визуализирован как кульминация инженерной работы.
- Почему пользователь не понимает, что система его поняла:
  - потому что распознавание запроса не рендерится как отдельный блок `Request Understanding`;
  - потому что decomposition и selected plan скрыты в trace, а не вынесены в главный narrative.
- Почему `Start` не воспринимается как реальный запуск процесса:
  - потому что после старта не появляется понятная цепочка смысловых шагов;
  - потому что не создаётся явный execution feed;
  - потому что этапы не материализуются как отдельные карточки и не образуют историю работы.
- Почему текущая модель панелей не даёт живого опыта:
  - вкладки дробят контекст;
  - layout ориентирован на технические блоки, а не на осмысленную инженерную ленту;
  - нет pinned command layer + progressive feed below.
- Почему текущая система плохо подходит для архитектурного и кодового planning:
  - planning живёт внутри orchestration, но отсутствует как UX surface;
  - code generation не начинается с architecture-first decomposition в UI;
  - нет super-deep planning режима.
- Почему текущий интерфейс не объясняет промежуточные шаги:
  - intermediate outputs не имеют собственных visual contracts;
  - trace содержит события, но не превращает их в readable engineering newspaper.

### 1.7 Current Panels: Needed vs Excess

Нужны:

- `Input Composer`
- `Command / Control layer`
- `Request Understanding`
- `Plan Options`
- `Selected Plan`
- `Execution Feed`
- `Intermediate Findings`
- `Final Result`
- `Final Verdict`
- компактный `Diagnostics drawer`

Избыточны в текущем виде:

- отдельная вкладка `Trace` как главный carrier narrative;
- `RAM` и `Artifacts` как изолированные технические табы без связи с основным execution flow;
- дублирующие status blocks, повторяющие diagnostics.

### 1.8 Problem Matrix

| Layer | Confirmed Problem | Practical Impact |
|---|---|---|
| Product | Нет visible journey от запроса к вердикту | Нет доверия к процессу |
| UX | Planning скрыт внутри backend | Пользователь не понимает, что система сначала думает |
| UI | Основной surface дробится на tabs/splitters | Потеря контекста между шагами |
| State Flow | Один snapshot проецируется слишком плоско | Невозможно отделить understanding, planning и execution |
| Transparency | Trace есть, но narrative отсутствует | Есть техническая телеметрия, нет объяснения работы |
| Code Generation Experience | Нет architecture-first pre-code layer | Генерация кода выглядит преждевременной |

## 2. Product-Level UX Redesign Concept

### 2.1 Target User Experience

GlobalAI должен работать не как chat shell, а как инженерный execution newspaper.

Пользователь должен пройти путь:

1. Ввести запрос.
2. Увидеть, как система поняла запрос.
3. Увидеть варианты планов.
4. Увидеть рекомендованный план и причину выбора.
5. Увидеть архитектурную структуру решения.
6. Увидеть активное исполнение по шагам.
7. Увидеть промежуточные результаты.
8. Увидеть итоговый инженерный отчёт и вердикт.

### 2.2 Product Doctrine

Новая doctrine:

`understanding -> options -> selected plan -> architecture -> execution -> validation -> final result -> final verdict`

Продуктовые promises:

- system shows understanding before action;
- system shows architecture before code;
- system shows work before verdict;
- system preserves transparency over raw speed;
- system turns hidden orchestration into visible engineering narrative.

### 2.3 Newspaper-Scroll Execution Concept

Главный UX должен быть одним вертикальным execution feed.

После нажатия `Start` вниз появляются блоки:

1. `User Request`
2. `Request Understanding`
3. `Task Decomposition`
4. `Plan Options`
5. `Selected Plan`
6. `Architecture View`
7. `Module Design`
8. `Class Design`
9. `Dependency Mapping`
10. `Execution Feed`
11. `Intermediate Findings`
12. `Generated Fragments`
13. `Validation Notes`
14. `Final Result`
15. `Final Verdict`

Каждый блок:

- имеет identity;
- может обновляться;
- может быть свёрнут/развёрнут;
- связан с этапом lifecycle;
- сохраняет narrative continuity.

### 2.4 Final Verdict Experience

Финальный результат должен быть не маленьким сообщением, а большим engineering sheet.

Финальный итоговый слой должен содержать:

- итоговое понимание задачи;
- итоговую архитектуру;
- итоговый план;
- итоговую реализацию или рекомендацию;
- список файлов/изменений/действий;
- итоговый вердикт;
- remaining risks / unknowns / validation notes.

## 3. UI/UX Architecture Specification

### 3.1 Top-Level Layout

Новая главная поверхность должна быть однооконной и вертикальной.

#### Pinned Header Layer

- `GlobalAI Header`
- active target / project / execution mode
- model policy badge
- planning depth selector
- start / stop / pause / resume

#### Pinned Input Layer

- `Input Composer`
- large multiline request surface
- optional target selector
- plan depth selector
- execution mode selector

#### Main Narrative Feed

Ниже pinned слоёв идёт вертикальная прокручиваемая лента execution blocks.

#### Secondary Drawers / Side Surfaces

Вместо равноправных вкладок:

- `Trace`
- `RAM`
- `Artifacts`

они становятся secondary surfaces:

- collapsible right-side drawer;
- bottom diagnostics drawer;
- optional per-block details panel.

### 3.2 Panel Hierarchy

Обязательные панели:

- `HeaderCommandBar`
- `InputComposerPanel`
- `PlanningDepthSelector`
- `ExecutionControlBar`
- `ModelEvolutionOverviewPanel`
- `RequestUnderstandingPanel`
- `TaskDecompositionPanel`
- `PlanOptionsPanel`
- `SelectedPlanPanel`
- `ArchitectureViewPanel`
- `ModuleViewPanel`
- `ClassPlanningPanel`
- `DependencyViewPanel`
- `ExecutionFeedPanel`
- `IntermediateResultPanel`
- `GeneratedFragmentsPanel`
- `ValidationNotesPanel`
- `FinalResultPanel`
- `FinalVerdictPanel`

### 3.2.1 Panel Responsibilities

| Panel | Responsibility | Pinned / Feed / Drawer |
|---|---|---|
| `HeaderCommandBar` | контекст запуска, режим, target, model policy | Pinned |
| `InputComposerPanel` | ввод запроса и настройка запуска | Pinned |
| `PlanningDepthSelector` | выбор `Fast / Balanced / Deep / Super-Deep` | Pinned |
| `ModelEvolutionOverviewPanel` | выбранная product model, evolution path, dataset readiness, rollback status | Pinned/Feed bridge |
| `RequestUnderstandingPanel` | показать, как система поняла запрос | Feed |
| `TaskDecompositionPanel` | показать разбиение на рабочие единицы | Feed |
| `PlanOptionsPanel` | показать альтернативные execution plans | Feed |
| `SelectedPlanPanel` | зафиксировать выбранный путь и его rationale | Feed |
| `ArchitectureViewPanel` | high-level architecture reading | Feed |
| `ModuleViewPanel` | module boundaries и responsibilities | Feed |
| `ClassPlanningPanel` | class responsibilities и contracts | Feed |
| `DependencyViewPanel` | связи, order, lifecycle, data flow | Feed |
| `ExecutionFeedPanel` | живой прогресс по шагам исполнения | Feed |
| `IntermediateResultPanel` | repository findings и generated intermediate outputs | Feed |
| `GeneratedFragmentsPanel` | preview кодовых/текстовых фрагментов | Feed |
| `ValidationNotesPanel` | validation, evidence sufficiency, review notes | Feed |
| `FinalResultPanel` | большой итоговый инженерный отчёт | Feed |
| `FinalVerdictPanel` | короткий итог и action list | Feed |
| `DiagnosticsDrawer` | trace, raw events, model diagnostics | Drawer |
| `RamDrawer` | RAM budget, memory mode, warnings | Drawer |
| `ArtifactsDrawer` | workspace artifacts, evidence files | Drawer |

### 3.3 Reveal Model

- `Request Understanding` раскрывается сразу после `Start`.
- `Plan Options` появляется только когда система построила варианты.
- `Selected Plan` появляется при выборе/автовыборе плана.
- `Architecture View` обязателен для architecture/code tasks.
- `Execution Feed` начинается только после planning phase.
- `Final Result` появляется после validation/synthesis.
- `Final Verdict` всегда последний и визуально самый сильный блок.

### 3.4 Scroll Model

- Один основной vertical scroll для narrative feed.
- Pinned header/input всегда видимы.
- Каждый крупный блок имеет собственную локальную scroll area только при необходимости.
- Автоскролл должен следовать за активным execution block, но не мешать ручной навигации пользователя.

### 3.5 Mapping Current Surfaces To New Structure

| Current Surface | New Place | Why |
|---|---|---|
| `Agent` | становится main shell + narrative feed | это должен быть главный product surface |
| `Trace` | уходит в `DiagnosticsDrawer` | trace важен, но не должен ломать narrative |
| `RAM` | уходит в `RamDrawer` + small badges in feed | RAM нужен как support signal, не как отдельный центр UX |
| `Artifacts` | уходит в `ArtifactsDrawer` + block links | артефакты должны быть связаны с конкретными блоками |
| `Final answer` | превращается в `FinalResultPanel` | итог должен быть крупным и структурным |
| `Diagnostics` | остаётся secondary diagnostics layer | diagnostics полезны, но не равны результату |

### 3.6 Dedicated Product Block: Model Evolution And Replacement

`GlobalAI` должен иметь отдельный product block для развития собственной локальной инженерной модели.

Этот блок не равен обычному model selector. Его назначение:

- выбрать primary evolving base model;
- назначить internal product alias;
- показать current product model version;
- показать readiness training/adaptation dataset;
- показать selected evolution path;
- показать replacement status, fallback и rollback readiness;
- показать export/import/package state.

Этот блок должен быть виден как отдельный architectural capability layer внутри нового UX, а не прятаться в settings.

## 4. Planning System Architecture

### 4.1 Planning-First Requirement

Перед execution система обязана пройти UX-visible planning layer.

Минимальный pipeline:

1. `Interpret Request`
2. `Show Understanding`
3. `Generate Plan Options`
4. `Recommend Plan`
5. `Explain Recommendation`
6. `Enter Execution`

### 4.2 Plan Options Layer

Пользователь должен видеть:

- `Fast Plan`
- `Balanced Plan`
- `Deep Plan`
- `Super-Deep Plan`

Для каждого плана:

- purpose;
- expected cost/time;
- expected evidence depth;
- expected output format;
- why it fits this request.

### 4.3 Super-Deep Planning

Для code-related задач `Super-Deep Plan` обязан строить:

- architecture view;
- subsystem view;
- module view;
- class view;
- dependency view;
- file plan;
- implementation sequence;
- validation sequence.

### 4.4 Code Planning Layer

Перед генерацией кода система обязана показать:

- `Architectural Reading of Request`
- `Solution Structure`
- `Modules to Create/Change`
- `Classes and Responsibilities`
- `Dependencies`
- `Files Plan`
- `Generation Sequence`
- `Validation Sequence`

Только потом разрешён переход к generation.

## 5. Execution Rendering Architecture

### 5.1 Start Flow

После `Start`:

1. фиксируется `User Request`;
2. появляется `Request Understanding`;
3. появляется `Task Decomposition`;
4. появляются `Plan Options`;
5. отмечается `Selected Plan`;
6. рендерится `Architecture Preparation`;
7. начинается `Execution Feed`.

### 5.2 Execution Feed Model

`Execution Feed` должен показывать:

- active step;
- completed steps;
- paused/blocked steps;
- waiting dependencies;
- generated intermediate outputs.

Каждый execution item:

- title;
- state;
- explanation;
- produced artifacts/findings;
- related plan section.

### 5.3 Intermediate Result Rendering

Промежуточные результаты должны рендериться как content blocks, а не как строки trace:

- repository findings;
- architectural mismatches;
- docs alignment notes;
- candidate module structure;
- generated code fragments;
- validation observations.

### 5.4 Final Result Rendering

`Final Result`:

- human-readable engineering report;
- full synthesis of all blocks;
- structured sections by concern.

`Final Verdict`:

- short decisive conclusion;
- recommended next actions;
- confidence / gaps / unresolved issues.

### 5.5 Ideal Execution Narrative

Идеальный execution narrative должен выглядеть так:

1. Система фиксирует пользовательский запрос как объект работы.
2. Система своими словами показывает понимание задачи.
3. Система показывает decomposition и варианты plan-of-work.
4. Система явно выбирает или рекомендует путь.
5. Для code tasks система показывает architecture/module/class/dependency preparation.
6. Только после этого начинается execution.
7. По мере работы вниз добавляются evidence-backed intermediate blocks.
8. Финальный отчёт собирает все ветки в единый engineering result.
9. Последний блок формулирует verdict и следующий action list.

## 6. State And Event Flow Architecture

### 6.1 Target State Model

Нужны отдельные слои:

- `ComposerState`
- `PlanningState`
- `ExecutionFeedState`
- `IntermediateArtifactsState`
- `FinalResultState`
- `VerdictState`
- `DiagnosticsState`

### 6.2 Event Flow

События:

- `RequestSubmitted`
- `RequestInterpreted`
- `PlanOptionsProduced`
- `PlanSelected`
- `ArchitecturePrepared`
- `ExecutionStepStarted`
- `ExecutionStepUpdated`
- `ExecutionStepCompleted`
- `IntermediateResultProduced`
- `ValidationProduced`
- `FinalResultProduced`
- `FinalVerdictProduced`

### 6.3 State Transition Model

```mermaid
flowchart TD
    draftState[DraftRequest] --> interpretedState[InterpretedRequest]
    interpretedState --> optionsState[PlanOptionsReady]
    optionsState --> selectedState[PlanSelected]
    selectedState --> architectureState[ArchitecturePrepared]
    architectureState --> executionState[ExecutionRunning]
    executionState --> validationState[ValidationRunning]
    validationState --> resultState[FinalResultReady]
    resultState --> verdictState[FinalVerdictReady]
```

### 6.4 Controls Behavior

- `Start`:
  - creates a new run shell;
  - opens planning-first lifecycle;
  - begins narrative feed.
- `Pause`:
  - pauses execution feed updates;
  - keeps planning/result blocks visible.
- `Resume`:
  - resumes from current execution block.
- `Stop`:
  - marks current block as interrupted;
  - preserves already produced narrative.
- `Clear`:
  - clears current run surface;
  - does not destroy persistent product preferences.

### 6.5 Gap Between Current And Target State Model

Текущий `ExecutionSnapshot` остаётся полезным orchestration foundation, но для нового UX его недостаточно без projection layer.

Нужен переход:

- from: один backend snapshot как источник почти всех UI полей;
- to: layered UI projections, где один execution run материализуется в набор narrative blocks.

Практически это означает:

- не ломать текущий backend graph/orchestration;
- добавить projection services;
- отделить raw execution facts от user-facing narrative blocks.

## 7. Implementation Roadmap

### Phase 1. Product Spec To UI Skeleton

- ввести новые UX contracts;
- создать new agent shell;
- сохранить текущий orchestration backend как foundation.

### Phase 2. Planning-First Surface

- request understanding;
- task decomposition;
- plan options;
- selected plan.

### Phase 3. Architecture-First Panels

- architecture view;
- module view;
- class view;
- dependency view;
- file plan.

### Phase 4. Execution Narrative Feed

- progressive block rendering;
- active step model;
- intermediate findings blocks;
- validation blocks.

### Phase 5. Final Result / Verdict

- large final result sheet;
- separate verdict layer;
- actions/files/changes summary.

### Phase 6. Legacy Surface Cleanup

- убрать дублирование status/trace;
- перевести trace/ram/artifacts в secondary drawers;
- очистить старый tab-first interaction model.

### 7.1 Validation Gates Between Phases

| Phase | Validation Gate |
|---|---|
| 1 | new shell открывается без регрессии старого старта |
| 2 | request understanding и plan options реально видны до execution |
| 3 | для code prompts появляется architecture-first блоковая цепочка |
| 4 | execution feed живёт без tab switching |
| 5 | итоговый результат читается как один engineering sheet |
| 6 | secondary drawers не ломают primary narrative |

## 8. Only After All Above: Code Implementation Plan

### 8.1 Concrete UI Classes

Новые кандидаты:

- `GlobalAiShellPanel`
- `NarrativeFeedPanel`
- `RequestUnderstandingBlock`
- `PlanOptionsBlock`
- `SelectedPlanBlock`
- `ArchitectureViewBlock`
- `ExecutionStepBlock`
- `IntermediateResultBlock`
- `FinalResultBlock`
- `FinalVerdictBlock`

### 8.2 Concrete State Classes

- `PlanningProjection`
- `PlanOptionViewModel`
- `NarrativeFeedItem`
- `ExecutionStepViewModel`
- `FinalVerdictViewModel`
- `CodePlanningProjection`
- `ProductModelConfig`
- `ModelVersionManifest`
- `TrainingRunManifest`

### 8.3 Concrete Service / Adapter Layer

- `ExecutionSnapshot -> NarrativeProjectionAdapter`
- `PlanningProjectionService`
- `ExecutionFeedProjectionService`
- `VerdictProjectionService`
- `ModelSelectionService`
- `ProductModelAliasService`
- `TrainingDatasetBuilderService`
- `TrainingDataFilterService`
- `ModelEvolutionPlannerService`
- `LocalModelRegistryService`
- `ModelReplacementService`
- `ModelExportImportService`

### 8.4 Concrete Existing Files To Change First

- [src/main/kotlin/com/localai/platform/ui/panels/Panels.kt](/Users/nikolay/Desktop/20.3.26_NEW_4.6/src/main/kotlin/com/localai/platform/ui/panels/Panels.kt)
- [src/main/kotlin/com/localai/platform/ui/LocalAiToolWindowPanel.kt](/Users/nikolay/Desktop/20.3.26_NEW_4.6/src/main/kotlin/com/localai/platform/ui/LocalAiToolWindowPanel.kt)
- [src/main/kotlin/com/localai/platform/state/ExecutionModels.kt](/Users/nikolay/Desktop/20.3.26_NEW_4.6/src/main/kotlin/com/localai/platform/state/ExecutionModels.kt)
- [src/main/kotlin/com/localai/platform/orchestration/ExecutionServices.kt](/Users/nikolay/Desktop/20.3.26_NEW_4.6/src/main/kotlin/com/localai/platform/orchestration/ExecutionServices.kt)
- [src/main/kotlin/com/localai/platform/pipeline/PromptServices.kt](/Users/nikolay/Desktop/20.3.26_NEW_4.6/src/main/kotlin/com/localai/platform/pipeline/PromptServices.kt)

### 8.5 Validation Points

Перед переходом к реализации нужно отдельно подтвердить:

- target block hierarchy;
- planning-first lifecycle;
- code-task architecture-first behavior;
- final verdict structure;
- migration path от текущего `Agent` UI к новой shell architecture.

## 9. Direct Answers To Mandatory Questions

### 9.1 Why current UX does not create trust

Потому что он показывает внутренние куски системы, но не показывает объяснённый инженерный путь.

### 9.2 Why the user does not feel understood

Потому что распознавание запроса и decomposition не вынесены в главную UI-ленту.

### 9.3 Why Start is not perceived as a real process start

Потому что после старта не возникает materialized execution lifecycle с последовательными смысловыми блоками.

### 9.4 Why current windows/panels do not feel alive

Потому что они статичны, фрагментированы и не выстраиваются в единый feed.

### 9.5 Why current system is weak for architecture/code planning

Потому что planning layer технически есть, но продуктово не существует.

### 9.6 Why intermediate steps are not explained

Потому что они выходят в trace events, а не в narrative content blocks.

### 9.7 What ideal execution narrative should look like

Как vertical execution newspaper: understanding, planning, architecture, execution, validation, verdict.

### 9.8 Which panels are really needed

Нужны narrative blocks и compact drawers; не нужны равноправные technical tabs как основной UX.

### 9.9 What planning-first UX should look like

Как обязательный pre-execution stage с plan options, recommended plan и depth-aware preparation.

### 9.10 What final verdict layer should look like

Как короткий decisive block после полного final result sheet.
