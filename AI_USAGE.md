# AI usage

## Agent setup

A **single agent**: Claude Code, Anthropic's command-line coding agent, running in my terminal on a local clone of
the repository. It could read and edit files and run shell commands (Maven, Docker, git). I used no sub-agents and
no extra tools.

**How I worked:** I directed the work and made the decisions. Claude did the analysis, implementation and testing
under my direction, and I reviewed every change.

- **My decisions:** Java only; keep `TimeDeposit` and `updateBalance` unchanged; contract-first OpenAPI; tests
  before any refactoring; review before every commit.
- **Production concerns I raised myself, which shaped the design:**
  - thread safety, isolation levels and indexes;
  - a scheduler retrying after a lost response, which led to the idempotency key and the run audit table. I
    insisted on making the key **mandatory**, overriding the agent's first recommendation to keep it optional;
  - putting the correlation id and the idempotency key into the logging context;
  - writing down the load and performance trade-off.
- **What the agent did:**
  - read the brief, the code and its history, and found the rounding traps;
  - proposed design options with their trade-offs;
  - wrote the code, tests and documents;
  - proved the tests work by breaking the code on purpose.

## Model

Claude Opus 5.5 (`claude-opus-5-5`), through Claude Code.

## Cost

Claude Max subscription. I use it for other projects as well, so there is no separate spend for this exercise, and
token usage was not tracked separately.
