# Memory Strategy

## RAM Ownership

Keep only the following live in RAM:

- active execution context
- selected retrieval slices
- current prompt pack
- model selection metadata
- current trace stage summaries

## Disk-Backed Artifacts

Move the following to the workspace:

- structural manifests
- chunk inventories
- summaries
- relationship graphs
- evidence records
- trace snapshots
- memory snapshots
- generation context packs that are no longer active

## High-Memory Mitigations

- cap loaded retrieval chunks per stage
- unload stale prompt packs after stage completion
- prefer compact summaries over raw file payload reuse
- avoid running two heavy models when one is already active
- clear task-local state aggressively on explicit user clear

## RAM Panel Expectations

The RAM panel should show:

- current execution mode
- estimated active model cost
- live in-memory structures
- disk-backed artifact usage
- recommended unload or downgrade actions

## Low-Memory Mode

- switch to smaller analysis routes
- reduce focused retrieval breadth
- avoid background embeddings unless explicitly needed
- delay non-essential artifact hydration
