# Execution Pipeline

## Stages

1. `PromptRecognitionStage`
2. `PromptPartitionStage`
3. `TargetResolutionStage`
4. `ExecutionGraphPlanningStage`
5. `WorkspacePreparationStage`
6. `StructuralScanStage`
7. `PartitionExecutionStage`
8. `ReconciliationStage`
9. `EvidenceValidationStage`
10. `ModelRoutingStage`
11. `StructuredSynthesisStage`
12. `TracePublicationStage`

## Rules

- Later stages must not run if earlier mandatory evidence is missing.
- Target resolution happens before any repository access.
- Workspace preparation happens before retrieval writes artifacts.
- Parallel partition execution is allowed only for graph nodes marked safe for concurrent execution.
- Reconciliation must complete before final synthesis starts.
- Model routing happens after evidence sufficiency is known, so the router can choose interpretation, validation, and synthesis profiles with context.

## Pipeline Contracts

- Each stage receives an `ExecutionContext`.
- Each stage produces a typed result and trace event.
- Each stage may emit warnings, missing evidence markers, and memory recommendations.
- Stop and pause signals are checked between stages and inside long-running stage loops.
- Prompt recognition produces typed archetypes, complexity, and semantic partitions.
- Execution planning produces a directed execution graph instead of a flat phase list.
- Structured synthesis receives partition summaries and evidence status rather than the full raw prompt dump.

## Failure Semantics

- Hard failures stop the pipeline and publish diagnostics.
- Recoverable gaps stay in evidence status and appear in the trace.
- Blocking partition failures stop forward synthesis and keep successful branch artifacts for diagnostics.
- External lookups remain blocked unless the permission gate explicitly allows them.
