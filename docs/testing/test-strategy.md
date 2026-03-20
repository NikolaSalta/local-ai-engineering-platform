# Test Strategy

## Goals

- verify plugin wiring
- verify state boundaries
- verify workspace isolation
- verify evidence gating
- verify model routing
- verify traceability and control behavior

## Test Layers

### Unit Tests

- request interpretation contracts
- target resolution logic
- model routing policy
- memory budget evaluation
- answer gate sufficiency rules
- workspace path and cleanup guards
- control state machine transitions

### Service Tests

- Ollama discovery client with mocked responses
- repository manifest generation
- artifact persistence
- trace publication and state projection

### Plugin Tests

- tool window registration
- settings configurable registration
- service availability through IntelliJ container

### Scenario Tests

- host and target isolation
- external permission gate deny-by-default
- clear action removes task-local state
- low-memory routing fallback

## Verification Loop

For each phase:

1. implement the minimal vertical slice
2. update docs in parallel
3. add or update tests
4. build
5. run affected flows
6. record what passed and what still blocks the next phase
