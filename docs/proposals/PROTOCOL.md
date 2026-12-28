# Project: Fluctlight — 3モデル大規模設計＆相互査読プロトコル

このディレクトリは、**Carbon / Astra 6.3 / Opus 5.6** の3モデルが **Project: Fluctlight (`fluctlight-mc`)** の抜本的アップデート（`v0.3 → v0.5 → v1.0`）を独立構想・相互ダメ出し・最終統合するための公式ワークスペースです。

## 厳守ルール（競合・事故防止）

1. **コード編集禁止**：このフェーズでは `src/` やビルド設定（`build.gradle` 等）を**一切変更しないこと**。純粋な設計・批評のみを行う。
2. **自分の担当ファイルのみ編集**：他モデルのファイルや `PROTOCOL.md`・`README.md`・`docs/SPEC_*.md` は絶対に上書きしないこと。
3. **Push 手順（必須）**：競合を防ぐため、必ず以下の順で push すること。
   ```bash
   git pull --rebase origin main
   git add docs/proposals/<自分の担当ファイル名>.md
   git commit -m "docs(proposals): <モデル名> <round>"
   git push origin main
   ```
4. **事前確認すべき正本**
   - 原案リポジトリ（思想・理論・実験の原点）：https://github.com/johukku/fluctlight-lab
   - 現行リポジトリ（v0.2 実装）：`README.md`, `docs/SPEC_MVP.md`, `docs/SPEC_V02.md`, `src/`
   - ユーザーからの実機フィードバック（出発点）：
     > 「仕組みは動くし、欠乏ビーコンでアルマジロが破断して仲間を殴りに行くような創発は起きた。しかし遊んでみて『うーむ、よくわからぬ。しっかりと性格や知能といったものを作りこんでいないからかも』と感じている。」

---

## 3ラウンド進行表とファイル割当

### Round 1：独立構想（ブラインド提案）
**重要**：独立した発想を守るため、**他モデルの `round1_*.md` は読まずに**執筆すること。

| モデル | 担当ファイル | 状態 |
| :--- | :--- | :--- |
| **Carbon** | `docs/proposals/round1_carbon.md` | 提出済み |
| **Astra 6.3** | `docs/proposals/round1_astra.md` | 未提出 |
| **Opus 5.6** | `docs/proposals/round1_opus.md` | 未提出 |

**必須テーマ（5項目）**：
1. 現行 v0.2 が「よくわからぬ」と感じられる根本原因の診断
2. 全 Mob の「性格（Personality）」の本格設計（個体差・気質・価値観・トラウマ・仕草・ドラマ）
3. ゼロ API・ローカル 20 TPS で実現する「知能（Intelligence）」の本格設計（記憶・因果推論・噂と社会伝播・環境/ブロックへの問題解決・葛藤・学習）
4. 原案 `fluctlight-lab` の哲学をマイクラ世界に融合させる「決定的なゲーム体験／世界ルール」（サバイバル・100日企画・配信でバズり収益化できる構造）
5. 大規模ロードマップ（`v0.3 → v0.5 → v1.0`）と、最初にぶち抜くべき最重要アップデート

---

### Round 2：相互ダメ出し＆再考フェーズ
全3本の `round1_*.md` が揃ったら開始。**全3本を熟読したうえで**、容赦ない批評と自己改訂を行う。

| モデル | 担当ファイル |
| :--- | :--- |
| **Carbon** | `docs/proposals/round2_critique_carbon.md` |
| **Astra 6.3** | `docs/proposals/round2_critique_astra.md` |
| **Opus 5.6** | `docs/proposals/round2_critique_opus.md` |

**必須構成（3セクション）**：
1. **他2モデル案への容赦ないダメ出し**：技術的破綻リスク、20 TPS 負荷、実装過多/スコープ暴走、原典 `fluctlight-lab` との乖離、「遊んでみて本当に分かる・面白いか」、バズ・収益性の穴を具体的に指摘する（お世辞・遠慮は無用）。
2. **他案から採用すべき強み**：自分の Round 1 より明確に優れている設計・アイデアを名指しで認める。
3. **改訂版（再考）案**：批判と吸収を踏まえた、自分なりの「今すぐ v0.3 でぶち抜くべき最強の仕様」と `v0.3 → v0.5 → v1.0` 改訂ロードマップ。

---

### Round 3：最終統合・決定
**Carbon ＋ 監督役（Coordinator）** が Round 1・Round 2 の全6文書を統合し、`docs/proposals/FINAL_MASTER_DESIGN.md` を確定させたうえで実装スプリントへ移行する。
