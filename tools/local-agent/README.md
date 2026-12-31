# Local coding-agent workflow

This directory provides prompts and scripts for continuing this repository with
Ollama-compatible local models. The prompts enforce the repository's phase gates
and must not skip technical gates or merge multiple roadmap phases. Continue
sequentially without approval pauses when the user requests continuous work.

## Recommended models

| Role | Model | Purpose |
|---|---|---|
| Primary coder | `qwen3-coder-instruct:30b` | Architecture, implementation, multi-file edits |
| Fast fallback | `deepseek-coder-v2-lite:16b` | Strong coding fallback when 30b is too slow |
| Daily helper | `llama3.2:3b` | Small fixes, summaries, build-log triage |
| Mechanical helper | `qwen2.5-coder:1.5b` | Formatting, names, generated repetitive text |
| Codebase search | `nomic-embed-text` | Embeddings for local RAG |
| Optional search | `qwen3-embedding` | Higher-quality embeddings if hardware permits |

## Recommended setup

```powershell
ollama pull qwen3-coder-instruct:30b
ollama pull deepseek-coder-v2-lite:16b
ollama pull llama3.2:3b
ollama pull qwen2.5-coder:1.5b
ollama pull nomic-embed-text
```

Do not pull or load the embedding models as coding agents. Use them only through
a RAG tool or embedding index.

## Run one phase

From the repository root:

```powershell
.\tools\local-agent\run-phase.ps1 -Phase P1
```

With a specific model:

```powershell
.\tools\local-agent\run-phase.ps1 -Phase P2 -Model llama3.2:3b
```

## Start with the 1.5b model

Use the 1.5b model only for a small mechanical task or as a bootstrap prompt:

```powershell
ollama run qwen2.5-coder:1.5b "Read the repository instructions in tools/local-agent/SYSTEM.md and tools/local-agent/phases/P1.md. Do not edit files. Produce a numbered implementation checklist for P1, with one checklist item per file or small file group. Keep each item under 20 words. Mark P1 gate items separately."
```

Then run the implementation prompt with a stronger model:

```powershell
.\tools\local-agent\run-phase.ps1 -Phase P1 -Model llama3.2:3b
```

For actual P1 implementation, prefer `deepseek-coder-v2-lite:16b` or
`qwen3-coder-instruct:30b`; `qwen2.5-coder:1.5b` is too small for reliable
multi-file Android changes.

Create repository-specific Ollama model names:

```powershell
.\tools\local-agent\create-models.ps1
```

This creates `pelak-primary`, `pelak-review`, `pelak-fast` and
`pelak-mechanical`, each with the repository system prompt. Optionally create
embedding model aliases:

```powershell
.\tools\local-agent\create-models.ps1 -CreateEmbeddingModels
```

The primary model default is `qwen3-coder-instruct:30b`. The script injects the
current specifications, reference review, handoff and phase prompt; it avoids
sending the entire repository into the model context. Verify prompt assembly
without invoking a model with `.\tools\local-agent\test-run-phase.ps1`. Verify
model definitions and temporary-file cleanup without creating models using
`.\tools\local-agent\test-create-models.ps1`.

## Practical loop

1. Start from a clean intended branch and inspect `git status`.
2. Run P1 only.
3. Save the model's proposed patch, apply it with a coding tool or agent, and run
   the narrow verification command.
4. Review the diff yourself.
5. Commit only approved changes.
6. Continue when requested and when prerequisites are met; do not bypass the
   P4 gate or unresolved decisions. The P4 gate is now GO for the owner's
   personal, non-commercial scope under signed risk acceptance; accuracy,
   latency and RAM are NOT MEASURED, and public/commercial use remains unauthorized.

The script does not approve a phase and does not move to P5 after P4. P4 must
produce evidence and record the gate decision; P11 requires real devices.

