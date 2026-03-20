# Workspace Lifecycle

## Purpose

The temporary analytical workspace is the disk-backed reasoning substrate for repository analysis. It exists to avoid holding full repository state in RAM and to isolate analytical artifacts from the source tree.

## Lifecycle

1. Resolve host project and primary target.
2. Derive a stable project key and a task session id.
3. Create a workspace directory under plugin-managed storage.
4. Create subdirectories for structure, summaries, evidence, artifacts, trace, and memory notes.
5. Write only analytical artifacts, never mutate the source tree.
6. Mark stale sessions for cleanup.
7. Remove task-local workspace data on `Clear` according to retention policy.

## Isolation Rules

- One task session gets one session directory.
- Task sessions may share read-only cached manifests, but not mutable evidence records.
- File writes must remain inside the resolved workspace root.
- Raw target file copies are minimized; prefer file registries and chunk references.

## Cleanup Policy

- Keep current active session.
- Keep recent sessions for debugging up to a configurable retention window.
- Purge stale sessions on plugin startup and explicit clear when safe.

## Sensitive Data Posture

- Avoid storing secrets, tokens, or full prompts unless explicitly necessary.
- Redact or hash internal paths when only identity matching is needed.
- Trace snapshots must exclude large raw file payloads by default.
