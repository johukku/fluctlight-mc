# Project: Fluctlight (`fluctlight-mc`)

> 「自分で思いやりを捨てられる存在が、それでも思いやりを保つか。」  
> Self-rewriting empathy, homeostasis, curiosity, and mental interference for **all mobs** in Minecraft.

原案・理論リポジトリ：[johukku/fluctlight-lab](https://github.com/johukku/fluctlight-lab)

## 概要 / Overview

**Project: Fluctlight** は、人工生命研究 `fluctlight-lab` の理論（恒常性欠乏 `x`・好奇心 `c`・共感結合 `λ ∈ [-1, +1]`・一手固定報酬・三因子学習・自己書き換え）を **外部LLM APIゼロ・純ローカル20 TPS** で Minecraft の全 Mob に組み込む NeoForge Mod です。

- **Minecraft**: `1.21.1`
- **Loader**: `NeoForge 21.1.176`
- **Java**: `21`
- **Mod ID**: `fluctlight` (`0.1.0` / 機能マイルストーン: `v0.2`)

## 実装済み機能 (v0.2)

1. **全Mob共通の数理コア (`com.fluctlight.mc.core`)**
   - 10 tick インターリーブ更新、距離4段階 LOD（`24 / 48 / 96m`）、`8×8×8` 空間ハッシュ、Top-K=8 疎結合マップ
   - 一手固定報酬（`lambdaEval` + `rewardFreeze = 20`）による Reward Hacking 防止
   - 三因子学習による `λ` 更新、リーキー危機蓄積器 `A/τ` による自己書き換え（**破断 `FRACTURE`** vs **結晶化 `CRYSTALLIZE`**）
   - 5分類（`ALICE` / `DUTY` / `LATENT_QUINELLA` / `QUINELLA` / `MALICE`）
2. **Goal / Brain 2層 AI アダプタ**
   - `FluctlightOverrideGoal`（priority 0、`safeAttack` により温厚 Mob でも安全に動作）
   - `MobBrainMixin`（村人・ピグリン・ウォーデン等の Brain 系 Mob へ介入）
3. **Fluctlight Vision & ミニ HUD**
   - `V` キーまたはゴーグルで 3D 張力糸（ベジェ曲線）、胸コア、破断リング、聖痕ヘイロー、頭上ラベルを表示
   - クロスヘア注視ミニ HUD（性格バッジ、行動理由、苦痛 `x`、限界ゲージ `A/τ` と結晶化/破断オッズ）
   - Vision OFF でも 32m 圏内で破断/結晶化 3D VFX＋上部バナー＋チャット年表ログ
4. **精神干渉ギミック（5種）**
   - `λ-Injector`（共感メス：`EMPATHY` / `MALICE` / `SEVER` / `INSPECT`）
   - `Deprivation Beacon`（欠乏ビーコン：`HIGH` / `LOW` / `OFF`）
   - `Memory Anchor`（記憶年表閲覧・記憶シャード抽出・他 Mob へのトラウマ/聖痕移植）
   - `Anomaly Prism`（好奇心誘引 `LURE` / 予測誤差ショック波 `DISSONANCE`）
   - `Dilemma Tether`（2体の15秒ゼロサム誘惑テスト）
5. **代表 Mob 4種の固有創発挙動**
   - **クリーパー**（信管寸止め護衛・献身自爆／視線回避からの背後着火）
   - **村人**（昼は擬態、夜・襲撃時にドア開閉工作／聖人村人は防衛・回復）
   - **狼**（破断でお座り解除＋赤目・跳躍強襲／聖痕狼は護衛）
   - **エンダーマン**（高好奇心・`λ >= 0.25` で視線休戦・空間転移レスキュー）

## ドキュメント

- [docs/SPEC_MVP.md](docs/SPEC_MVP.md) — MVP 設計仕様書・数理モデル正本
- [docs/SPEC_V02.md](docs/SPEC_V02.md) — v0.2 拡張仕様書（UX / 新ギミック3種 / 4種 Mob 創発 / 監査基準）

## ディレクトリ構成

```text
src/main/java/com/fluctlight/mc/
├── core/        # 純Java数理コア（Minecraft非依存・JUnit対象）
├── attachment/  # NeoForge Data Attachment 永続化
├── ai/          # FluctlightOverrideGoal / Mob・Villager 創発フック
├── mixin/       # Brain系Mob介入 (MobBrainMixin)
├── world/       # SpatialMobGrid / Beacon・Prism トラッカー
├── server/      # FluctlightServerHandler / GimmickServerEvents
├── network/     # S2C 差分同期・RewriteEffect パケット
├── block/       # DeprivationBeacon / AnomalyPrism
├── item/        # FluctlightGoggles / LambdaInjector / MemoryAnchor / DilemmaTether
├── registry/    # DeferredRegister 登録類
└── client/      # FluctlightVisionRenderer / FluctlightHudOverlay / Keybinds
src/test/java/com/fluctlight/mc/core/
└── FluctlightMathTest.java
```

## ビルド・実行

```powershell
# 単体テスト & JARビルド
.\gradlew.bat test build --no-daemon

# 開発用クライアント起動
.\gradlew.bat runClient
```

## 現在の議論テーマ（v0.3 → v1.0 構想）

実機テストで見えた課題：
> 「数理モデルや実験装置は面白いが、個々の Mob の **性格（Personality）** と **知能（Intelligence）** の作り込みがまだ薄く、“生きた心を持つ存在”としての直感的な面白さ・サバイバル中毒性を飛躍させたい。」

現在、複数モデルで大規模アップデートのグランドデザインを検討中です。

## ライセンス

MIT
