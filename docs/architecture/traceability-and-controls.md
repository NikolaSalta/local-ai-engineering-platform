# Traceability And Controls

## Trace Surface

The user must see:

- a primary `Agent` entry tab with the main input surface
- a dedicated output block for the current model response
- a session-scoped run history for previous agent executions
- active host project
- selected primary target
- task type
- recognized prompt complexity
- partition count and current execution node
- current pipeline stage
- chosen model and fallback status
- reconciliation status
- evidence sufficiency status
- artifacts written
- memory mode and warnings

## Control Surface

- `Start Agent`: submit the pasted function, prompt, or engineering task into the execution pipeline.
- `Stop`: halt active execution safely and mark the run as interrupted.
- `Pause`: keep stable state and suspend forward execution.
- `Resume`: continue from the next valid stage boundary.
- `Clear`: reset task-local state, UI projections, and removable workspace session artifacts.

## Agent Output Surface

- The `Agent` tab is the primary user-facing execution surface.
- Streaming model output should appear there incrementally while the diagnostic tabs stay separated.
- Session history should remain in-memory for the current IDEA session only.
- Diagnostic traces and agent-visible output must stay distinct so the user sees the answer without raw internal transport details.
- The user may explicitly select `Auto` or a discovered Ollama model before starting a run.
- The tab should expose a visible stream activity indicator and keep `Final answer` separate from `Diagnostics`.
- The model selector should expose a `Refresh Models` action so the user can rescan Ollama without reopening the tool window.
- The UI should show an explicit active-model badge near the stream indicator, reflecting the effective model used by the run.
- The refresh action should expose a temporary disabled/loading state while discovery runs.
- The same surface should show compact refresh feedback: `Models: N discovered` and `Last refresh: ...`.
- Large prompts should expose explicit recognition events: prompt recognized, partitions created, parallel branches started/completed, reconciliation started/completed, and final synthesis started.
- Long local stages must publish intermediate progress snapshots; the user should not stay on a stale `queued` or misleading graph-preparation state while repository/workspace work continues.
- Before streaming starts, the answer surface should describe local execution progress honestly rather than claiming it is already waiting on model output.

## State Model

Controls must be backed by a state machine rather than UI flags. The state machine owns what transitions are allowed and which actions become enabled or disabled.

## Diagnostic Safety

- trace should prefer summaries over raw prompt dumps
- trace should expose prompt partitions via labels/counts, not by copying the full user prompt
- trace output should include the active node identifier when it helps explain graph progression
- logs and trace snapshots should avoid secrets and tokens
- internal file paths should only be shown when necessary for debugging
