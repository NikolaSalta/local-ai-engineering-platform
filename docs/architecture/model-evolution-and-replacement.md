# Model Evolution And Replacement

## Цель

Система должна не только использовать локальные модели через `Ollama`, но и уметь развивать собственную product-specific local model line для `GlobalAI`.

Этот capability block должен отвечать за:

- выбор базовой локальной модели;
- внутренний product alias;
- сбор и фильтрацию качественных training/adaptation artifacts;
- staged improvement path;
- локальную замену runtime model;
- fallback и rollback;
- export/import и repository-friendly distribution metadata.

## Product Rule

Эволюция модели должна быть честной и staged.

Система не должна притворяться, что full fine-tuning уже бесплатен или прост.

Порядок зрелости:

1. prompt/context optimization;
2. retrieval-backed improvement;
3. curated dataset assembly;
4. lightweight adaptation;
5. only then runtime replacement.

## A. Candidate Base Model Options

### Candidate 1. `qwen2.5-coder:14b`

- сильный кандидат для architecture/code/planning workloads;
- высокий quality ceiling;
- дорогой по RAM и latency;
- плохой кандидат для дешёвого постоянного локального дообучения на слабых машинах.

### Candidate 2. `qwen-coder-local:latest`

- уже выглядит как natural engineering-runtime candidate;
- удобен как product-facing coding model;
- quality зависит от того, что реально стоит за alias;
- reproducibility хуже, если alias не зафиксирован манифестом.

### Candidate 3. `qwen2.5-coder:7b`

- лучший баланс между code quality, локальной доступностью и шансом на реалистичную adaptation strategy;
- дешевле для inference и потенциальной LoRA-style adaptation;
- проще для staged local rollout.

### Candidate 4. `deepseek-coder:6.7b`

- приемлем для code-centric задач;
- ниже ceiling для planning-heavy / architecture-heavy synthesis;
- может быть fallback engineering base.

### Candidate 5. `deepseek-r1:8b`

- хорош для deeper reasoning/validation;
- хуже как единый primary coding/product model;
- полезнее как secondary validator/support model, чем как core evolving engineering base.

## B. Recommended Primary Base Model

Рекомендуемый базовый кандидат: `qwen2.5-coder:7b`.

Почему:

- лучшее соотношение между engineering relevance и локальной реализуемостью;
- подходит и для planning/code/design задач, и для последующей staged adaptation;
- дешевле по RAM, чем `14b`, поэтому realistic как primary evolving product model;
- проще держать как default local runtime на обычных машинах;
- остаётся совместимым с hybrid strategy, где тяжёлые модели используются как support/validation tier.

Запасной путь:

- если приоритет максимальное качество inference без ранней adaptation, использовать `qwen2.5-coder:14b` как premium runtime;
- если приоритет reproducible product identity, фиксировать exact digest/tag, а не `latest` alias.

## C. Internal Product Model Naming Strategy

### Naming Rule

Внутреннее имя должно отделять:

- base model;
- product alias;
- evolved version;
- compatibility line.

### Recommended Naming

- product alias: `globalai-engineering-base`
- first evolving alias: `globalai-engineering-v1`
- adapted line: `globalai-engineering-v1-lora`
- stable rollout alias: `globalai-default`

### Naming Constraints

- имя не должно зависеть от случайного `latest`;
- alias должен ссылаться на `ModelVersionManifest`;
- alias должен быть переключаемым без ручной правки десятков конфигов.

## D. Training / Adaptation Data Sources

Подходящие источники:

- validated user prompts;
- validated request understanding blocks;
- validated plan options;
- selected plans;
- architecture explanations;
- module/class/dependency decompositions;
- validated code generation plans;
- validated code outputs после успешной проверки;
- code review outputs;
- QA planning outputs;
- security review outputs;
- final result / final verdict blocks;
- corrected answers after human iteration;
- successful execution traces, но только после очистки и структурирования.

### Preferred Structured Example Families

#### Planning Examples

- input: user request
- intermediate: interpretation + plan options + selected plan
- output: validated engineering plan

#### Architecture Examples

- input: code-related request
- intermediate: architecture/module/class/dependency view
- output: validated architecture-first answer

#### Code Generation Examples

- input: request + plan + file plan
- output: validated code change summary or generation artifact

#### Review Examples

- input: scope + repository context
- output: defensive review with proven issues / likely risks / next steps

## E. Unsafe Data To Exclude

Нельзя использовать без фильтрации:

- low-quality answers;
- hallucinated outputs;
- unvalidated generations;
- prompts/results with secrets or tokens;
- raw logs;
- raw noisy traces;
- internal absolute paths when not necessary;
- private repository excerpts not approved for retention;
- failed runs without corrective resolution;
- intermediate transport payloads sent to/from models;
- low-confidence outputs;
- partially generated code without validation result.

## F. Possible Improvement Paths

### Option A — Prompt / Context Optimization Only

- использовать текущие модели без изменения весов;
- улучшать поведение через planning, routing, retrieval, context packs;
- самый дешёвый и безопасный путь;
- quality gain ограничен orchestration quality.

### Option B — Response Memory / Retrieval-Augmented Improvement

- собирать validated Q/A и structured exemplars;
- хранить их локально как curated knowledge base;
- подмешивать через retrieval;
- даёт заметный рост без model training;
- лучший первый шаг после Option A.

### Option C — Fine-Tuning / LoRA-Style Adaptation

- выбрать один base model;
- собрать curated dataset;
- выполнить realistic adaptation, предпочтительно lightweight;
- получить derived engineering model;
- требует hardware discipline, dataset governance и rollback plan.

### Option D — Separate Internal Product Model

- зафиксировать product-specific derivative;
- назначить stable product alias;
- вести отдельную product model line;
- хорошо для long-term product identity;
- сложнее по versioning и distribution.

### Option E — Hybrid Runtime Model Strategy

- держать несколько локальных моделей;
- одну развивать как primary engineering model;
- остальные оставить как support models для routing, validation, reasoning;
- самый практичный целевой вариант после зрелости системы.

### Option Comparison

| Option | Feasibility | RAM Cost | Complexity | Quality Gain | Privacy/Security | Maintainability | Reproducibility |
|---|---|---|---|---|---|---|---|
| A | Very High | Low | Low | Medium | High | High | High |
| B | High | Low-Medium | Medium | Medium-High | High if local curated storage | High | High |
| C | Medium-Low | High | High | High | Medium unless dataset hygiene strict | Medium | Medium |
| D | Medium | Medium-High | High | High | Medium | Medium | High if manifest-driven |
| E | Medium-High | Medium-High | High | High | High if routing local-only | Medium | High |

## G. Recommended First Path

Рекомендуемый staged path:

1. `Option A`
2. `Option B`
3. pilot `Option C` only on curated subsets
4. then `Option E`

Почему:

- проект уже строит planning/routing/evidence architecture, значит быстрый выигрыш даёт не retraining, а better structured use;
- локальная adaptation без качественного dataset governance опасна и дорога;
- retrieval-backed improvement даёт product benefit раньше и безопаснее;
- hybrid strategy лучше соответствует уже существующей routing architecture.

## H. Replacement / Rollback Strategy

### Replacement Flow

1. Base model registered in `LocalModelRegistryService`.
2. Product alias created in `ProductModelAliasService`.
3. New evolved version described in `ModelVersionManifest`.
4. Candidate model activated in shadow or opt-in mode.
5. Validation runs compare base vs evolved behavior.
6. `ModelReplacementService` promotes evolved model to default.

### Rollback Flow

- хранить `previousDefaultModelId`;
- хранить validation summary for promoted version;
- rollback must be one-step alias reassignment;
- keep base model manifest immutable;
- if evolved model underperforms, switch `globalai-default` back to previous stable alias.

### Fallback Rule

- production default alias -> evolved model
- fallback alias -> original stable base
- support routing models remain untouched

## I. Export / Import / Local Packaging Strategy

### Local Packaging Options

#### Package Form 1. Manifest-Only Package

- metadata package;
- references existing Ollama/base model;
- contains alias, manifests, filters, prompts, dataset descriptors;
- simplest reproducible package.

#### Package Form 2. Derived Model Package

- evolved local model artifacts;
- version manifest;
- install/load scripts;
- checksum metadata;
- suitable when a derived runtime is actually built.

#### Package Form 3. Hybrid Package

- registry metadata + retrieval memory + prompt packs + optional adapted weights;
- best for staged rollout.

### Import / Export Requirements

- export must generate model metadata manifest;
- import must validate local paths and checksums;
- install path must stay local-first;
- application must be able to reference external model directory;
- model artifact must remain separable from app binary.

## J. GitHub / Repository Representation Strategy

### Recommended Repository Structure

```text
model/
  manifests/
    product-model.yaml
    versions/
      globalai-engineering-v1.yaml
  datasets/
    manifests/
      dataset-v1.yaml
      dataset-v1-redaction-policy.yaml
  pipelines/
    adaptation-plan.yaml
    evaluation-plan.yaml
  scripts/
    install-model.sh
    export-model.sh
    import-model.sh
  docs/
    model-selection.md
    model-evolution-playbook.md
```

### Repository-Ready Artifacts

- `product-model.yaml`
- `model-version metadata`
- `training dataset manifest`
- `training run manifest`
- `adaptation pipeline config`
- `export/import scripts`
- `bootstrap instructions`

### GitHub Rule

- large binary weights не должны слепо коммититься в основной repo;
- repo должен хранить manifests, loaders, checksums, instructions;
- binary distribution должна быть отдельной и optional.

## K. Risks / Constraints / Hardware Considerations

### Realistic Constraints

- full fine-tuning locally может быть нереалистичен;
- even LoRA-style adaptation требует careful hardware sizing;
- `14b` adaptation заметно тяжелее `7b`;
- dataset curation и redaction важнее, чем быстрый запуск training loop.

### Main Risks

- polluted dataset from noisy traces;
- leakage of private prompts/project content;
- false confidence from unvalidated examples;
- model drift after adaptation;
- non-reproducible aliasing through `latest`;
- rollback friction if manifests not explicit.

### Hardware Direction

- primary baseline target: inference-friendly local machine;
- adaptation path should assume staged, optional, possibly externalized local training host;
- product must work fully without training capability;
- model evolution subsystem cannot become a mandatory runtime dependency for everyday use.

## L. Implementation Plan For The Model Evolution Subsystem

### Phase 1. Selection And Governance

- add `ModelSelectionService`
- add `ProductModelAliasService`
- add `ProductModelConfig`
- define base model selection policy
- define alias/version manifest structure

### Phase 2. Dataset Governance

- add `TrainingDatasetBuilderService`
- add `TrainingDataFilterService`
- define quality thresholds
- define redaction policy
- define provenance/audit trail

### Phase 3. Evolution Planning

- add `ModelEvolutionPlannerService`
- compare Options A-E per machine profile
- recommend staged path instead of immediate training

### Phase 4. Local Registry And Replacement

- add `LocalModelRegistryService`
- add `ModelReplacementService`
- implement default/pending/fallback/rollback model states

### Phase 5. Export / Import

- add `ModelExportImportService`
- add `ModelVersionManifest`
- add `TrainingRunManifest`
- add install/export/import workflow

### Phase 6. UX Integration

- show current product model in `ModelEvolutionOverviewPanel`
- show dataset readiness and current evolution path
- show pending replacement / rollback status
- expose manifests and package status through drawer/details UI

## Architectural Block

### Services

- `ModelSelectionService`
- `ProductModelAliasService`
- `TrainingDatasetBuilderService`
- `TrainingDataFilterService`
- `ModelEvolutionPlannerService`
- `LocalModelRegistryService`
- `ModelReplacementService`
- `ModelExportImportService`

### State / Manifest Objects

- `ProductModelConfig`
- `ModelVersionManifest`
- `TrainingRunManifest`

## Filtering Rules

### Quality Thresholds

- only `validated` outputs;
- only runs with sufficient evidence;
- only outputs with explicit acceptance or successful verification;
- exclude low-confidence or contradictory outputs;
- assign dataset score per example.

### Required Metadata Per Example

- source run id;
- task type;
- validation outcome;
- human-corrected or not;
- sensitivity classification;
- redaction status;
- dataset version;
- inclusion decision reason.

## Separate Documentation Required

Нужно поддерживать отдельные docs:

- base model selection note;
- model evolution options note;
- dataset filtering and privacy note;
- replacement and rollback playbook;
- export/import and distribution note;
- local hardware constraints note.
