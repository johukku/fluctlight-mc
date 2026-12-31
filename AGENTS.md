# AGENTS.md — Flickermark (`fluctlight-mc`)

This file governs all coding agents operating on this repository (Antigravity, Claude Code, Codex, and T3 Code workers).

## Project Identity
- **Mod**: Flickermark (`mod_id = flickermark`, `Minecraft 1.21.1`, `NeoForge 21.1.176`, `Java 21`, `build\libs\flickermark-0.7.0.jar`)
- **Former name**: Project: Fluctlight (`mod_id = fluctlight`, up to v0.6.5). The Java package stays `com.fluctlight.mc`. `LegacyNames` aliases every registered id and takes over the old server config, so older worlds keep working. Never rename the path of a registered id or the `fluctlight_*` keys in persistent NBT without a migration.
- **Origin**: https://github.com/johukku/fluctlight-lab
- **Master Design Spec**: `docs/proposals/FINAL_MASTER_DESIGN.md` (read before making architectural or gameplay changes)
- **Previous Specs**: `docs/SPEC_MVP.md`, `docs/SPEC_V02.md`

## Mandatory Verification
Before reporting any code change complete, run:
```powershell
.\gradlew.bat test build --no-daemon
```
Confirm:
- All JUnit 5 tests in `src/test/java/com/fluctlight/mc/core/` pass (`0 failures, 0 errors`).
- `build\libs\flickermark-0.7.0.jar` compiles cleanly.

## Non-Negotiable Engineering Invariants
1. **Pure-Java Math Core**: `src/main/java/com/fluctlight/mc/core/**` must have **zero Minecraft/NeoForge imports** so JUnit tests run standalone and logic stays portable.
2. **Dedicated Server Safety**: Common/server/AI/item/block/network code must **never** directly load `net.minecraft.client.*` or `FluctlightClientState`. Guard client dispatch behind `FMLEnvironment.dist == Dist.CLIENT` or `@EventBusSubscriber(value = Dist.CLIENT)`.
3. **Passive Mob Safety**: Never call `mob.doHurtTarget(...)` directly outside `FluctlightOverrideGoal#safeAttack`, which checks `Attributes.ATTACK_DAMAGE` and falls back to `damageSources().mobAttack(mob)`.
4. **No Modulo Timing Bugs**: Never gate gameplay/AI cooldowns on `tickCount % N` (breaks on odd entity IDs / staggered updates). Use absolute `gameTime >= nextReadyTick` deadlines.
5. **20 TPS Global Budgets**: Respect the `ServerTickBudgets` caps of the active `FluctlightConfig.PerformanceTier` (line-of-sight checks / mod-initiated pathfinds / LOD0 updates per tick: `STANDARD` 24/2/10, `HIGH` [default] 64/6/24, `UNLEASHED` 128/12/48), with zero unbudgeted bypasses. While more than 60 soldiers are under arms, `BattleRelief` raises the caps with their number (at most 5x, never above 320/30/120); they stay hard caps. Avoid full-world entity scans or per-tick allocations.
6. **Reward-Hacking Prevention**: External `λ` interventions and self-rewrites must go through `forceSetLambda` / synchronized `lambdaEval` with `rewardFreeze = 20` (skip `rAvg` updates and keep `delta = 0` while frozen).
7. **Gameplay & Legal Boundaries**:
   - No destructive block edits, no HP/speed combat buffs from empathy/stigma, no mandatory forced winter or damage-sharing taxes in survival mode.
   - Normal survival HUD stays spoiler-free (gestures first, goggles show Three Facts without raw numbers, Life Record opens on parting/death). Keep laboratory Vision (`V`) and the 5 lab devices separated.
   - Free distribution under MIT `LICENSE`. Follow Minecraft EULA & Usage Guidelines (no supporter-only gameplay features; no direct promotional funneling from mod footage to an unrelated paid Steam product).

## T3 Code Worktree & Collaboration Rules
- When multiple agents work in parallel inside T3 Code, each thread runs in its own Git worktree (`--worktree main`) with strictly disjoint file ownership.
- Claude Code threads are explicitly permitted to spawn subagents with full file-editing, research, and review permissions (assign disjoint file sets to parallel subagents; serialize Gradle runs at integration time).
- Do not modify files outside your assigned scope or overwrite another thread's work.
- Keep commits small, focused, and clearly scoped; never force-push `main`.

## Long-Term Vision (Post-v0.7)
- Read `docs/proposals/nations_round2_master.md` first: it is the current master blueprint for nations, mounted knights, legions and campaigns.
- Keep `Collective` / `Allegiance` / `Observation` abstractions clean and extensible for future expansion into a rich light-novel / fantasy living world (knight orders, guilds, fortified cities, evolving legions) without tying the codebase to any external IP.
- Keep default `warScale = skirmish`, and keep future large audio assets in a separate companion JAR. The rename to `flickermark` is done (v0.7a); new persistent ids belong in that namespace.
