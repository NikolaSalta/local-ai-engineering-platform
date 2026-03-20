# Model Routing

## Local-First Rule

All primary model execution goes through local Ollama at `http://127.0.0.1:11434`.

## Role Profiles

- Light prompt decomposition: `qwen3:1.7b`, fallback `deepseek-r1:1.5b`
- Repository analysis: `qwen2.5-coder:7b`, fallback `deepseek-coder:6.7b`
- Heavier code generation: `qwen2.5-coder:14b`, fallback `qwen-coder-local:latest`
- Validation and deeper reasoning: `deepseek-r1:8b`, fallback `qwen2.5:14b`
- Embeddings: `qwen3-embedding:0.6b`, fallback `nomic-embed-text:latest`
- OCR and vision: `qwen3-vl:2b`, fallback `moondream:latest`

## Routing Inputs

- Task type
- Execution phase (`interpretation`, `validation`, `synthesis`)
- Required precision
- Expected context size
- Repository scale
- Latency tolerance
- RAM budget
- Availability of local models

## Safety Rules

- Do not switch to external providers implicitly.
- Do not select a model larger than the active RAM budget allows.
- Record the chosen route and fallback reason in trace metadata.
- Sanitize context packs before they are sent to the model runtime.
- Prefer deterministic local prompt recognition before model invocation; synthesis should consume structured partition summaries rather than a raw large prompt dump.
