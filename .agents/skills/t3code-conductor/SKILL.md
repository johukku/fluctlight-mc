---
name: t3code-conductor
description: Orchestrate external coding agents (Claude Code, Codex, etc.) on Project Fluctlight via the local T3 Code (`t3`) server using isolated git worktrees.
---

# T3 Code Conductor Runbook (`fluctlight-mc`)

Use this skill whenever Antigravity acts as the **Conductor** dispatching coding, audit, or refactoring tasks to local agent subscriptions (Claude Code / Codex) through **T3 Code (`t3 v0.1.18`)**.

## Environment Constants
- **T3 CLI**: `C:\Users\DRAGON\.local\bin\t3.exe` (always prepend `$env:PATH = "$env:USERPROFILE\.local\bin;$env:PATH"` in PowerShell)
- **Local Server**: `http://127.0.0.1:3773` (managed by `t3 service` — check with `t3 service status`, restart with `t3 service restart`)
- **MCP Endpoint**: `http://127.0.0.1:3773/mcp` (`t3 mcp url`)
- **Project**: `fluctlight-mc` (`7c85acf0-97e3-4d9e-b295-6faaa9463a63`) at `C:\Users\DRAGON\.gemini\antigravity\scratch\fluctlight-mc`

## Core Conductor Commands

### List active threads
```powershell
$env:PATH = "$env:USERPROFILE\.local\bin;$env:PATH"
t3 thread list --project 7c85acf0-97e3-4d9e-b295-6faaa9463a63
```

### Launch a thread in an isolated git worktree
Always pass `--worktree main` for parallel editing tasks so threads never collide on the same working copy:
```powershell
$env:PATH = "$env:USERPROFILE\.local\bin;$env:PATH"
$id = t3 thread start 7c85acf0-97e3-4d9e-b295-6faaa9463a63 `
  --title "Short task title" `
  --worktree main `
  --branch "feat/short-slug" `
  --provider codex `
  --model gpt-5.5 `
  "Task brief referencing AGENTS.md and docs/proposals/FINAL_MASTER_DESIGN.md"
```
- Omit `--provider` / `--model` to use the project's default model configured in T3 Code UI.
- Use `--provider claude` once Claude Code is logged in (`claude auth login`).
- Add `--option effort=high` (Claude) or `--option reasoningEffort=high` (Codex) when deeper reasoning is needed.
- Add `--wait --json` to block until completion and receive structured JSON (exits `1` on failure, `2` if waiting for user input).

### Follow up, inspect, reconfigure, and settle
```powershell
t3 thread send $id "Review feedback or next step" --wait
t3 thread show $id --json
t3 thread configure $id --provider claude --model <slug>
t3 thread settle $id
```

## Conductor Verification Workflow
1. **Assign disjoint file ownership** in every brief and remind workers to follow `AGENTS.md`.
2. **Never blindly merge** — inspect the thread's diff in its worktree, verify invariants (no `net.minecraft.client.*` in server code, no `tickCount %`, `safeAttack` only, 20 TPS budgets, reward-hacking safety).
3. **Run Gradle verification** after integrating changes into `main`:
   ```powershell
   .\gradlew.bat test build --no-daemon
   ```
4. **Settle finished threads** (`t3 thread settle $id`) so the active thread board stays clean.
