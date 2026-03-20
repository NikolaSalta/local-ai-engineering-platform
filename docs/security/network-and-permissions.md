# Network And Permissions

## Allowed Networking

- Local Ollama access to `127.0.0.1:11434`

## Permission-Gated Networking

- external documentation lookup
- package or ecosystem verification
- repository metadata lookup

## Permission Rules

- deny by default
- require explicit user approval before external requests
- show destination, purpose, and scope in the UI before dispatch
- record approval outcome in trace metadata without storing sensitive payloads

## Safe Defaults

- short timeouts
- bounded retries
- explicit host validation
- no silent fallback to hosted LLMs
- no external network calls from retrieval by default
