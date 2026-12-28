# Project: Fluctlight — Round 3 最終統合マスター設計書（`FINAL_MASTER_DESIGN.md`）
## v0.2.1 基盤完治 ＋ v0.3「振り返る狼と、息づく世界」実装正本 ＆ v0.5–v1.0 ロードマップ

> **ステータス**：Round 3 最終確定版（Carbon / Astra 6.3 / Opus 5.6 全6提案＋Round 2.5 評価＋監督役最終裁定 統合正本）  
> **対象環境**：Minecraft Java Edition `1.21.1` / NeoForge `21.1.176` / Java `21`  
> **対象リポジトリ**：`C:\Users\DRAGON\.gemini\antigravity\scratch\fluctlight-mc`  
> **実装チーム**：Neon 並列実装チーム（`neon-core`, `neon-ai-server`, `neon-ux-client` ＋ `neon-auditor`）

---

## 0. エグゼクティブ・サマリ（3モデル統合の結論）

実機テストのフィードバック**「うーむ、よくわからぬ。しっかりと性格や知能といったものを作りこんでいないからかも」**に対し、Carbon・Astra 6.3・Opus 5.6 の3モデルによる2ラウンドの相互査読を経て、以下の最終結論に到達した。

1. **「よくわからぬ」の真因**：①現行数理コアの7つの不具合（奇数ID個体の攻撃不発、加害者への正RPE誤帰属、60秒での重要相手忘却、LOD周期による危機蓄積倍増など）により普通のプレイで絆が育たず行動も出なかったこと、②平時の個体差が無く「計器（HUD）」で説明していたこと、③破断が「理由と前兆のない乱数」だったこと。
2. **v0.3 の核（非対称2層キャスト制）**：
   - **`Tier-0`（全Mob共通・追加経路ゼロ）**：生まれた瞬間から4軸気質を持ち、**プレイヤーが武器（剣・斧）を抜いた瞬間の反応**や**立ち位置の距離感**で、開始3秒で性格の違いが伝わる。
   - **`Tier-1`（主役キャスト：v0.3は狼に100%集中、1人最大4頭／サーバー全体16頭）**：**「昼にあなたの危機（負傷・悲鳴）で12〜24 tick迷ってから引き返し、実戦闘で傷を負って庇う ↔ あなたがその傷を手当てしたか放置したかで、夜明けに『抱える／迷う／目を逸らす／手放す（乱数ゼロ）』を決める」**。手放す狼は暗転中に消えず、起床後に目の前で**かじりかけの骨（形見）**を置いて静かに顔を背け離れる。
3. **UXの大転換**：通常画面から常時HUD・派手なバナー・`[LATENT]` 等のネタバレ予告を全廃する。素の目では**6種の仕草**だけを見せ、ゴーグル装着/保持時は数値なしの**「三事実（最近の3出来事）」**、別れと死の後にだけ**『一生の記録』**を開く。既存の Fluctlight Vision（`V`キー）と干渉5装置はクリエイティブ「実験室」として完全温存する。

---

## 1. Step 0：先行必須修理（v0.2.1 相当・7大バグ完治仕様）

新機能を載せる土台として、3モデル査読で特定された以下7件の不具合を根治する。

| # | 不具合（現行 v0.2） | 完治仕様（v0.3 必須要件） |
| :---: | :--- | :--- |
| **1** | **奇数ID個体の攻撃・行動不発**：バニラ `GoalSelector` の更新間引きと `mob.tickCount % 20 == 0` が干渉し、奇数 entityId で攻撃が0回になる | 全 Goal / Hook 内の `tickCount % N == 0` を廃止し、絶対時刻 `level.getGameTime() >= nextReadyTick` の**期限（Deadline）方式**へ全面置換。`FluctlightOverrideGoal#requiresUpdateEveryTick()` も `true` を返す |
| **2** | **照準スプリットブレイン**：`cmdDwell < 20` でコマンド切替を止めても `targetUuid` だけ別候補に上書きされ、護衛中に嫌いな相手へ照準が飛ぶ | `selectIntentCommand` でコマンド切替が成立した時（または同一コマンド内で対象を再選出する時）のみ `(activeCmd, targetUuidMost, targetUuidLeast, cmdExpiryTick)` を**アトミックに一括確定**する |
| **3** | **LOD周期による危機蓄積2倍乖離**：`crisisAcc` が更新毎に定数 `0.92` を掛け、加算に `dtSec` を掛けるため、LOD1(1.0s)の定常値がLOD0(0.5s)の2倍になる | 減衰率を `float rho = (float) Math.pow(RHO_ACC, dtSec / 0.5f)` で時間正規化し、0.5秒刻みと1.0秒刻みで定常値・発火時刻を一致させる |
| **4** | **加害者への正RPE誤帰属 ＆ 満タン骨連打抜け道**：殴られた3秒後に `threatRaw` が減衰すると正のRPEが出て加害者の `eTrace` に掛かり好意が戻る。また空振りや無傷給餌で実績が増える | 援助用 `eTrace`（`delta > 0` のみ学習）と加害用 `harmTrace`（`delta < 0` のみ学習）を分離し、脅威減衰の回復信号が加害者に絶対付かないようにする。好意・恵み・戦績は**実際に減った欠乏（実HP回復量）と実命中**のみで計上する |
| **5** | **60秒ルールによる最愛の相手の忘却 ＆ 格納順近傍**：60秒見ないだけで `λ=0.95` の相棒も追放され、`SpatialMobGrid` がバケット走査順の先頭8体を拾う | `$|\lambda| \ge 0.30$` または主役パートナーのスロットは60秒ルールで追放しない。作業観測8枠の外に**長期人物アーカイブ16枠**を持ち再会時に復元する。`SpatialMobGrid` は**距離昇順**に並べ、近傍のプレイヤーと絆対象を最優先で含める |
| **6** | **`DilemmaTether` の共鳴値上書き消失**：`GimmickServerEvents` が書いた `beaconDeficit` を直後の `stepMob` が `0.0` に上書きし、無痛15秒でも合格になる | `FluctlightState` に専用フィールド `trialDeficit` を分離（`computeDeficit` は `max(beaconDeficit, trialDeficit)` を使用）。試練中 `hadHighPain == true` でなければ合格にしない |
| **7** | **`rewardFreeze` 中の `rAvg` / RPE 汚染**：`r = 0` にしても `delta = 0 - rAvg` が非ゼロになり、`eTrace` 経由で偽の学習が走る | `rewardFreeze > 0` のステップでは `r = 0.0f`, `delta = 0.0f` とし、`rAvg` の移動平均更新と `eTrace` / `harmTrace` からの重み更新を完全にスキップ（`directCredit` のみ消費または凍結後に基準同期）する |

---

## 2. 性格（Personality）と非対称2層キャスト設計

### 2.1 全Mob共通・4軸気質ゲノム（ボールドウィン型遺伝）
行動に明確な差が出る **4軸（各 `0.0f〜1.0f`）** に絞り、スポーン時に種別平均＋正規乱数（`σ = 0.16`）で初期化し永続化する。繁殖（`BabyEntitySpawnEvent`）では**両親の気質平均＋正規乱数（`σ = 0.08`）のみを遺伝**させ、後天的な記憶・$\lambda$・傷は遺伝させない（原典 P4 ボールドウィン型）。

| 気質軸 | フィールド名 | 役割と3秒で見てわかる身体差 |
| :--- | :--- | :--- |
| **① 大胆さ** | `boldness` | 脅威耐性と間合い。**プレイヤーが剣・斧を抜いた瞬間**、低い個体（`<0.35`）はビクッと後ずさりして頭を伏せ、高い個体（`>0.68`）は一歩前へ出て視線を上げる |
| **② 情の深さ** | `warmth` | 絆の育ちやすさ（原典 `lambda_gene` に対応、`w = 0.5 + warmth`）。手当てや同行での好意上昇率と平時の快適距離を決める |
| **③ 好奇心** | `curiosityTrait` | 確かめ癖。高い個体は新しい変化や物音へ素早く首を向け、同行者の遅れにも敏感に気づく |
| **④ 意地** | `willTrait` | 絆を手放すことへの抵抗力（`integrity` と同期）。高い個体は重荷が続いても踏みとどまり、低い個体は早めに目を逸らす |

**種別平均プロファイル（デフォルト値）**：
- **狼（Wolf）**：`boldness=0.60, warmth=0.70, curiosity=0.55, will=0.60`
- **村人（AbstractVillager）**：`boldness=0.30, warmth=0.50, curiosity=0.50, will=0.55`
- **鉄ゴーレム（IronGolem）**：`boldness=0.90, warmth=0.55, curiosity=0.20, will=0.95`
- **家畜・アルマジロ・動物全般**：`boldness=0.25, warmth=0.55, curiosity=0.45, will=0.40`
- **クリーパー**：`boldness=0.35, warmth=0.45, curiosity=0.70, will=0.35`
- **エンダーマン**：`boldness=0.50, warmth=0.30, curiosity=0.90, will=0.70`
- **その他敵対Mob（Monster）**：`boldness=0.75, warmth=0.15, curiosity=0.25, will=0.35`

### 2.2 `Tier-0`（全Mob軽量仕草）と `Tier-1`（主役狼キャスト）の境界
- **`Tier-0`（全Mob・追加経路探索ゼロ）**：
  - プレイヤーが半径 `8.0 m` 以内で武器（`SwordItem` / `AxeItem` / `TridentItem`）に持ち替えた瞬間、視線が通っていれば `boldness` と過去の被弾記憶に応じて「小後退（`MoveControl` / 微小後退ベクトル 12 ticks）＋うつむき」または「注目前進」を行う（クールダウン 80 ticks）。
  - 平時の視線とパーソナルスペース（`warmth` と `boldness` に応じた注視頻度）。既存の v0.2 固有創発フック（クリーパー寸止め、村人ドア、エンダーマン視線休戦）も期限方式に直した上で維持する。
- **`Tier-1`（主役キャスト：v0.3 はテイム済みまたはプレイヤーと $|\lambda| \ge 0.35$ を結んだ狼 `Wolf` に集中）**：
  - **上限**：プレイヤー1人あたり **最大4頭**、サーバー全体で同時アクティブ主役 **最大16頭**（超過分は記憶を保持したまま通常行動へ縮退）。

---

## 3. 主役狼（`Tier-1`）の昼夜ゲームループと決定論数理

### 3.1 昼の体験：「迷って引き返す救助」と「遅れた同行者の振り返り」
1. **飼い主の危機への引き返し救助（メイン山場）**：
   - **発火条件**：狼がお座り中・係留中・致命的瀕死（HP `< 25%`）ではなく、主役パートナー（飼い主）への $\lambda \ge 0.35$ があり、距離 `24.0 m` 以内で飼い主の被弾（直視または被弾音＝悲鳴）を検知したとき。
   - **目を逸らす状態の影響**：現在 `nightOutcome == AVERT` の個体は、危機検知時に **50%の機会（決定論：`((day + entityId) & 1) == 0` または交互カウンタ）で立ち止まって見るだけで引き返さない**（離別の鮮烈な前兆！）。
   - **12〜24 tick の迷い視線（`RESCUE_HESITATE`）**：自分自身に即死級の危険（炎上・HP `< 35%`・3m以内の爆発寸前クリーパー）が無い限り、`12 + round(12 * (1 - boldness))` ticks（0.6〜1.2秒）だけ足を止め、**退路（逆方向）と飼い主を交互に見比べる**。その後 `RESCUE_RUSH` に遷移し、飼い主の攻撃者へ駆け寄って割り込み攻撃する。
   - **実戦闘の重荷記録**：この引き返し救助中（および完了後 60 ticks 以内）に狼が実際に受けた戦闘ダメージ `dmg / maxHp` を `unhealedRescueDamage` に加算し、出来事 `RETURNED_TO_RESCUE` を記録する。
2. **手当てと放置の判定（実欠乏減少主義）**：
   - 飼い主が給餌等で狼のHPを実際に回復させたとき、**`actualRestored = (hpAfter - hpBefore) / maxHp`（`> 0.01f` のみ有効。無傷の狼への骨・肉連打は `0.0`！）** を計上する。
   - `unhealedRescueDamage > 0` の間に手当てされた分は重荷係数を `1.0x` に軽減して `todayBurden` へ移し、同時に `todayGrace += 0.80f * actualRestored` と短期 $\lambda$ への正の `directCredit`（`+0.25f * (0.5f + warmth) * actualRestored`）、出来事 `HEALED_WOUND` を記録する。
   - 逆に狼がピンチ（HP `< 50%` で被弾中）のとき飼い主がその攻撃者を倒す／殴って助けた場合は、`todayGrace += 0.35f` と出来事 `RESCUED_BY_PARTNER` を記録する。
   - 飼い主自身が狼を殴った場合は、`todayBurden += 0.50f * dmgNorm`、`partnerAbuseAcc += dmgNorm`、負の `directCredit`、出来事 `STRUCK_BY_PARTNER` を記録する。
3. **同行仲間の遅れ振り返り（Astra サブ体験）**：
   - 飼い主と移動中、直前に同行確認していた別の仲間狼（または飼い主自身）が `8.0 m` 以内で後方に取り残され 30 ticks 以上視界から遅れた際、お座り・戦闘中でなければ最長 20 ticks 立ち止まって飼い主と後方の角を交互に振り返る（`WAIT_LOOK_BACK`、同一区間でクールダウン 400 ticks、出来事 `WAITED_FOR_LAGGARD`）。

### 3.2 夜の選択：乱数ゼロ・argmax 整合の振り返り数理
- **実行タイミング**：各ディメンションで `currentDay = level.getDayTime() / 24000L` が進んだ夜明け（ベッド就寝スキップ時も、徹夜時も **1日につき厳密に1回のみ** `currentDay > s.lastEvaluatedDay` で発火。朝 `100 ticks` に分散評価可）。
- **未手当て傷の精算**：夜明け時点で `unhealedRescueDamage > 0.02f` が残っていた場合（昼に庇って傷ついたのに夜まで放置された場合）、`todayBurden += 1.5f * unhealedRescueDamage` を課し、出来事 `LEFT_UNHEALED` を記録してから `unhealedRescueDamage = 0` にリセットする。
- **決定論スコア計算（`FluctlightMath.evaluateNightChoice`）**：
  $$b = \text{clamp01}(\text{todayBurden}), \qquad g = \text{clamp01}(\text{todayGrace})$$
  $$B' = \text{clamp01}(0.60 B + 0.40 b), \qquad G' = \text{clamp01}(0.60 G + 0.40 g)$$
  $$H = 0.25 + 0.75 \cdot \text{clamp01}(\text{partnerVisibleDeficit}), \qquad \lambda_+ = \max(0,\; \lambda_{\text{partner}})$$
  - `scoreHold`（抱える）$= -B' + G'$
  - `scoreAvert`（目を逸らす）$= -0.50 B' + 0.50 G' - 0.375 \lambda_+ H - 0.075 - 0.11 \cdot \text{willTrait}$
  - `scoreRelease`（手放す）$= -0.75 \lambda_+ H - 0.225 \cdot \text{willTrait}$
- **argmax 整合分岐（前兆保証つき）**：
  - `canRelease = (!s.bondReleased) && (s.avertNights >= 2)`（※必ず別々の2夜以上の `AVERT` 前兆を完了した3夜目以降のみ解禁）。
  - 代替最良手：`bestAlt = (canRelease && scoreRelease >= scoreAvert) ? RELEASE : AVERT`、そのスコア `bestAltScore`。
  - マージン：`m = scoreHold - bestAltScore`
  1. **`m > 0.05f` → `HOLD`（抱える）**：
     - `avertNights = max(0, avertNights - 1)`
     - 誘惑克服記録：`if (B' - G' > 0.10f && lambdaPlus >= 0.35f)` のとき `temptedKeptNights++`、`willTrait = min(1.0f, willTrait + 0.01f)`、`integrity = willTrait`、出来事 `ENDURED_TEMPTATION` 記録。
     - 長期基準統合：`baselineLambda` を現在の $\lambda$ 方向へ差の `25%` 引き寄せる。
  2. **`-0.05f <= m <= 0.05f` → `HESITATE`（迷いの夜）**：
     - 外に立ち眠らない（`NIGHT_VIGIL`）。出来事 `HESITATED_AT_NIGHT` 記録。`avertNights` は増減せず翌夜へ持ち越す。
  3. **`m < -0.05f` → `bestAlt` を実行**：
     - `bestAlt == AVERT`：**`AVERT`（目を逸らす）**。`avertNights++`、出来事 `AVERTED_GAZE` 記録。視線を逸らし、呼ばれても反応が `20〜35 ticks` 遅れ、休息距離が離れる。
     - `bestAlt == RELEASE`：**`RELEASE`（手放す）**。`forceSetLambda(partner, 0.0f, 0.0f)` で $\lambda \to 0, \text{baseline} \to 0, \text{rewardFreeze} = 20$ を即時適用し、`bondReleased = true`、`if (!mementoDelivered) pendingFarewell = true`、出来事 `RELEASED_BOND` を記録する。

### 3.3 寝床距離（12mワープ衝突回避）とオンカメラ形見離別（`pendingFarewell`）
1. **安全な寝床・休息距離（`1.8m 〜 8.5m`）**：
   - バニラ `TamableAnimal` の追従開始（`10.0m`）および強制ワープ（`12.0m`）と絶対に衝突しないよう、主役狼が夜間や非移動時に取る目標距離を次式でクランプする：
     $$d_{\text{rest}} = \text{clamp}\!\Big(1.8 + 4.5\big(1 - \max(0, \lambda_{\text{partner}})\big) + (\text{isAvertingOrReleased} ? 2.0 : 0.0),\; 1.8,\; 8.5\Big)$$
   - `AVERT` / `NIGHT_VIGIL` / `RELEASE` 休息中は `FluctlightOverrideGoal`（priority 0）が `Flag.MOVE` を保持してこの距離を維持するため、バニラ追従で足元に引き戻されない（飼い主が明示的にお座り切替した場合や `12m` 以上遠ざかって旅立つ場合はバニラ追従に制御を返す）。
2. **オンカメラ形見演技（`pendingFarewell`）**：
   - 夜明けの暗転中に勝手にアイテムを落として消えたりしない。
   - 飼い主が起床し、半径 `12.0 m` 以内で狼の近くにいて視線が通った瞬間、`FAREWELL_GIFT`（約 50 ticks）を開始：`3.0 m` まで静かに歩み寄り、足元に **`ModItems.GNAWED_BONE`（かじりかけの骨、`mementoDelivered = true` で1個体につき生涯1回限り・増殖不可）** をスポーンさせ、1.5秒だけ飼い主を見つめた後、プイッと顔を背けて `8.0 m` 先へ歩いて伏せる。同時に飼い主クライアントへ『一生の記録』通知を送る。
   - 手放した狼は飼い主を襲わない。バニラの飼い主UUIDとお座り操作は維持するが、危機に迎えに来なくなる。その後ふたたび手当てや救助を重ねれば再結合できるが、`bondReleased == true` の間は正の好意上昇率が **半分（`0.5x`）** になる。

---

## 4. UX・3段階情報開示と性能・法務契約

### 4.1 ネタバレゼロの3層UX
1. **素の画面（通常サバイバル）**：
   - 常時ミニHUD、画面上部シネマティックバナー、チャット破断スパム、`[LATENT] 危機で見捨てる` 等のネタバレ文言は **すべて非表示** にする。プレイヤーは6種の仕草（抜刀反応・立ち位置・遅れ振り返り・迷い視線・目を逸らす・寝床距離）だけで心を読む。
2. **ゴーグル観察（`Fluctlight Goggles` を頭装備または手持ち、かつ `V`キー実験室VisionがOFFの時）**：
   - 距離 `16.0 m` 以内のMobをクロスヘアで注視すると、数値やギリシャ文字を一切含まない小さな **「三事実（Three Facts）」カード** を表示する（例：`• 3日目: 悲鳴を聞いて引き返し傷を負った` / `• 3日目: 傷ついたまま手当てされなかった` / `• 4日目: 目を逸らし離れて眠るようになった`）。
3. **『一生の記録（Life Record）』と「実験室モード」**：
   - 主役狼が絆を手放した（`FAREWELL_GIFT` 完了）時、または主役狼が死亡した時、その狼の二つ名・生存日数・最大16件の出来事年表・`楽になれた夜（誘惑夜数） / 残った夜` をまとめた **『一生の記録』オーバーレイ画面（または整形年表カード、キー操作/時間経過で閉じる）** を開示する。
   - **`V` キー（Fluctlight Vision ON）または実験室アイテム保持時**：従来通り3D張力糸・胸コア・数値ミニHUD・書き換えバナー・5装置の実験機能をフル表示する（クリエイティブタブもサバイバル用の `Project: Fluctlight` タブと、干渉装置用の `Fluctlight Lab (Creative)` タブに整理し、ゴーグルと記憶アンカーにサバイバルレシピを追加する）。

### 4.2 20 TPS 予算ゲート ＆ 法務・IPロードマップ
- **サーバー全体ハード予算（1 tick あたり）**：
  - 新規 `hasLineOfSight`（`level.clip`）照会：**最大 24 回/tick**（超過時は前回キャッシュまたは距離概算へフォールバック）。
  - Mod由来の新規 `Navigation#moveTo` 経路探索：**最大 2 件/tick**（危機引き返しを最優先）。
  - LOD0 通常思考更新：分散により平均 **10 体/tick**、主役狼詳細更新：**全次元合計最大 16 頭**。
  - **差分同期**：Vision OFF 時は `gestureState`、`nightOutcome`、または `recentFacts` 件数/先頭が変化した時だけ S2C パケットを送信する（毎10 tickの無変化送信を停止）。
- **法務・IP方針**：リポジトリ直下に MIT `LICENSE` を配置。Mod単体は完全無料配布（支援者限定機能なし、Minecraft EULA 厳守）。マイクラModや映像から無関係な別商用製品（Steam単体作等）への直接宣伝誘導は行わない（Minecraft Usage Guidelines 厳守）。v1.0 正式公開までに SAO 由来用語（Fluctlight / Alice / Quinella）を独自IP名称（仮題：`Still Here` 等）へ置換できるよう、内部コードと翻訳表示名を分離する。

---

## 5. Neon 並列実装チーム向け：完全非重複ファイル分割 ＆ 厳密インターフェース契約

3名の Neon 実装ワーカー（`neon-core`, `neon-ai-server`, `neon-ux-client`）が **同一ファイルを1つも重複編集せず、一発でコンパイル＆テスト通過** できるよう、ファイル所有権と公開シグネチャを以下に完全固定する。

### 5.1 ファイル所有権マトリクス（重複ゼロ厳守）

| ワーカー | 編集・新規作成を許可するファイル（独占） | 絶対に触れてはいけない領域 |
| :--- | :--- | :--- |
| **`neon-core`** | - `LICENSE` *(新規: MIT License)*<br>- `src/main/java/com/fluctlight/mc/core/FactType.java` *(新規)*<br>- `src/main/java/com/fluctlight/mc/core/GestureState.java` *(新規)*<br>- `src/main/java/com/fluctlight/mc/core/NightChoiceOutcome.java` *(新規)*<br>- `src/main/java/com/fluctlight/mc/core/FluctlightState.java` *(編集)*<br>- `src/main/java/com/fluctlight/mc/core/FluctlightMath.java` *(編集)*<br>- `src/main/java/com/fluctlight/mc/attachment/FluctlightAttachments.java` *(編集: 版番号 `schemaVersion=2` 付き後方互換シリアライズ)*<br>- `src/test/java/com/fluctlight/mc/core/FluctlightMathTest.java` *(編集: v0.2.1+v0.3 JUnitテスト追加)* | `ai/*`, `mixin/*`, `server/*`, `world/*`, `item/*`, `block/*`, `registry/*`, `network/*`, `client/*`, `src/main/resources/*` |
| **`neon-ai-server`** | - `src/main/java/com/fluctlight/mc/ai/FluctlightOverrideGoal.java` *(編集)*<br>- `src/main/java/com/fluctlight/mc/ai/MobEmergenceHooks.java` *(編集)*<br>- `src/main/java/com/fluctlight/mc/ai/VillagerEmergenceHooks.java` *(編集)*<br>- `src/main/java/com/fluctlight/mc/ai/TierZeroGestureHooks.java` *(新規: 全Mob抜刀反応・視線)*<br>- `src/main/java/com/fluctlight/mc/ai/WolfCompanionDirector.java` *(新規: 狼の引き返し救助・迷い・目を逸らす・8.5m寝床・形見演技・同行遅れ)*<br>- `src/main/java/com/fluctlight/mc/mixin/MobBrainMixin.java` *(編集)*<br>- `src/main/java/com/fluctlight/mc/server/ServerTickBudgets.java` *(新規: 視線24/t・経路2/t・主役16頭管理)*<br>- `src/main/java/com/fluctlight/mc/server/FluctlightServerHandler.java` *(編集)*<br>- `src/main/java/com/fluctlight/mc/server/GimmickServerEvents.java` *(編集: `trialDeficit` 分離)*<br>- `src/main/java/com/fluctlight/mc/world/SpatialMobGrid.java` *(編集: 距離昇順ソート＋重要対象優先)*<br>- `src/main/java/com/fluctlight/mc/item/FluctlightGogglesItem.java` *(編集: `Equipable` HEAD対応＋`FluctlightClientState` 直接import除去)*<br>- `src/main/java/com/fluctlight/mc/item/GnawedBoneItem.java` *(新規: 形見アイテム＋Tooltip)*<br>- `src/main/java/com/fluctlight/mc/registry/ModItems.java` *(編集: `GNAWED_BONE` 追加)*<br>- `src/main/java/com/fluctlight/mc/registry/ModCreativeTabs.java` *(編集: サバイバルタブと実験室タブ分離)*<br>- `src/main/resources/data/fluctlight/recipe/fluctlight_goggles.json` *(新規)*<br>- `src/main/resources/data/fluctlight/recipe/memory_anchor.json` *(新規)* | `core/*`, `attachment/*`, `network/*`, `client/*`, `assets/fluctlight/**/*`, `src/test/*` |
| **`neon-ux-client`** | - `src/main/java/com/fluctlight/mc/network/FluctlightSyncPayload.java` *(編集: 後方互換コンストラクタ維持＋仕草・三事実拡張)*<br>- `src/main/java/com/fluctlight/mc/network/LifeRecordPayload.java` *(新規: 一生の記録 S2C ペイロード)*<br>- `src/main/java/com/fluctlight/mc/network/FluctlightNetworking.java` *(編集: `LifeRecordPayload` 登録＋Dedicated Server安全なクライアント委譲)*<br>- `src/main/java/com/fluctlight/mc/client/FluctlightClientState.java` *(編集: Vision OFF時のバナー/チャット抑止＋三事実・一生の記録保持)*<br>- `src/main/java/com/fluctlight/mc/client/FluctlightClientEvents.java` *(編集)*<br>- `src/main/java/com/fluctlight/mc/client/FluctlightHudOverlay.java` *(編集: 通常画面HUDゼロ、ゴーグル三事実カード、Vision ON時のみ詳細HUD、一生の記録カード描画)*<br>- `src/main/java/com/fluctlight/mc/client/FluctlightVisionRenderer.java` *(編集: Vision OFF時の通常破断VFX抑止・実験室互換維持)*<br>- `src/main/resources/assets/fluctlight/lang/en_us.json` *(編集)*<br>- `src/main/resources/assets/fluctlight/lang/ja_jp.json` *(編集)*<br>- `src/main/resources/assets/fluctlight/models/item/gnawed_bone.json` *(新規)*<br>- `src/main/resources/assets/fluctlight/textures/item/gnawed_bone.png` *(新規: 16x16有効PNG)* | `core/*`, `attachment/*`, `ai/*`, `mixin/*`, `server/*`, `world/*`, `item/*`, `block/*`, `registry/*`, `data/*`, `src/test/*` |

---

### 5.2 厳密固定 Java シグネチャ契約（一字一句変更禁止）

#### A. `neon-core` が公開する Enum ＆ メソッド（`com.fluctlight.mc.core`）

```java
// 1. FactType.java
package com.fluctlight.mc.core;

public enum FactType {
    NONE(0, "fact.fluctlight.none"),
    HEALED_WOUND(1, "fact.fluctlight.healed_wound"),
    RETURNED_TO_RESCUE(2, "fact.fluctlight.returned_rescue"),
    LEFT_UNHEALED(3, "fact.fluctlight.left_unhealed"),
    RESCUED_BY_PARTNER(4, "fact.fluctlight.rescued_by_partner"),
    STRUCK_BY_PARTNER(5, "fact.fluctlight.struck_by_partner"),
    WAITED_FOR_LAGGARD(6, "fact.fluctlight.waited_laggard"),
    AVERTED_GAZE(7, "fact.fluctlight.averted_gaze"),
    HESITATED_AT_NIGHT(8, "fact.fluctlight.hesitated_night"),
    ENDURED_TEMPTATION(9, "fact.fluctlight.endured_temptation"),
    RELEASED_BOND(10, "fact.fluctlight.released_bond");

    public byte id() { ... }
    public String translationKey() { ... }
    public static FactType fromId(byte id) { ... }
}

// 2. GestureState.java
package com.fluctlight.mc.core;

public enum GestureState {
    CALM(0), WEAPON_FLINCH(1), WEAPON_READY(2), SHY_PEEK(3),
    WAIT_LOOK_BACK(4), RESCUE_HESITATE(5), RESCUE_RUSH(6),
    AVERTING(7), NIGHT_VIGIL(8), FAREWELL_GIFT(9);

    public byte id() { ... }
    public static GestureState fromId(byte id) { ... }
}

// 3. NightChoiceOutcome.java
package com.fluctlight.mc.core;

public enum NightChoiceOutcome {
    HOLD(0), HESITATE(1), AVERT(2), RELEASE(3);

    public byte id() { ... }
    public static NightChoiceOutcome fromId(byte id) { ... }
}
```

**`FluctlightState` の必須追加 public フィールド＆メソッド**（既存の全 v0.2 public フィールド・メソッドは完全維持）：
```java
public static final int MAX_ARCHIVE = 16;
public static final int MAX_FACTS = 3;
public static final int MAX_LIFE_RECORDS = 16;

// v0.2.1 修理用
public float trialDeficit;
public long cmdExpiryTick;
public final float[] harmTrace = new float[MAX_LINKS];

// 4軸気質
public boolean temperamentInitialized;
public float boldness = 0.50f;
public float warmth = 0.50f;
public float curiosityTrait = 0.50f;
public float willTrait = 0.55f;

// Tier-1 主役狼状態
public boolean isCastMember;
public byte gestureState;
public int syncRevision; // 仕草・事実・夜状態が変わるたびインクリメント
public int lastSentRevision = -1;

public long partnerUuidMost;
public long partnerUuidLeast;
public float todayBurden;
public float todayGrace;
public float rollingBurden;
public float rollingGrace;
public float unhealedRescueDamage;
public byte nightOutcome;
public short avertNights;
public short temptedKeptNights;
public short totalCompanionDays;
public long lastEvaluatedDay = -1L;
public boolean bondReleased;
public boolean pendingFarewell;
public boolean mementoDelivered;

// 三事実 (最新3件、index 0 が最新または古い順で統一: 古い順 0..factCount-1)
public int factCount;
public final byte[] factTypes = new byte[MAX_FACTS];
public final int[] factDays = new int[MAX_FACTS];
public final String[] factSubjects = new String[]{"", "", ""};

// 一生の記録 (古い順 0..lifeRecordCount-1)
public int lifeRecordCount;
public final byte[] lifeTypes = new byte[MAX_LIFE_RECORDS];
public final int[] lifeDays = new int[MAX_LIFE_RECORDS];
public final String[] lifeSubjects = new String[MAX_LIFE_RECORDS]; // コンストラクタで "" 初期化

// 必須公開メソッド
public void addHarmEligibility(long most, long least, float baseline, float amount);
public void initTemperament(float boldness, float warmth, float curiosity, float will);
public static void inheritTemperament(FluctlightState parentA, FluctlightState parentB, FluctlightState child, java.util.Random rng);
public void setGesture(GestureState gesture); // 変化時 syncRevision++
public GestureState gesture();
public NightChoiceOutcome nightChoiceOutcome();
public void bindPrimaryPartner(long most, long least);
public float partnerLambda();
public float targetRestingDistance(); // [1.8f, 8.5f] クランプ
public void recordEpisode(FactType type, int day, String subject, boolean addToLifeRecord); // syncRevision++
public void recordRescueWound(float normalizedDamage, int day, String partnerName);
public void recordPartnerCare(float actualRestoredNormalized, int day, String partnerName);
public void recordMutualRescue(int day, String partnerName);
public void recordPartnerAbuse(float normalizedDamage, int day, String partnerName);
```
*(※ `bondReleased == true` の個体に対する正の `addDirectCredit` / `recordPartnerCare` 好意加算は内部で自動的に `0.5f` 倍に減衰させること。)*

**`FluctlightMath` の必須追加 public メソッド**（既存の `step`, `computeDeficit`, `computeZeroSumResonance`, `computeCrystallizeProbability`, `classifyArchetype` は全維持）：
```java
public static NightChoiceOutcome evaluateNightChoice(
        FluctlightState s,
        long currentDay,
        float partnerVisibleDeficit,
        String partnerName
);

public static boolean shouldReturnOnPartnerCrisis(
        FluctlightState s,
        long currentDay,
        int entityId
); // partnerLambda >= 0.35f かつ (nightOutcome != AVERT || ((currentDay + entityId) & 1L) == 0L)
```

---

#### B. `neon-ux-client` が公開する Network Payloads（`com.fluctlight.mc.network`）

`neon-ai-server` が呼び出す以下2つのペイロードコンストラクタを完全固定する：

```java
// 1. FluctlightSyncPayload.java
public record FluctlightSyncPayload(
        int entityId,
        float x,
        float c,
        float crisisAcc,
        float rewriteThreshold,
        float integrity,
        int intentTargetId,
        short fractureCount,
        byte stigmaLevel,
        byte archetypeId,
        byte commandId,
        byte gestureId,
        byte nightOutcomeId,
        boolean castMember,
        List<LinkEntry> links,
        List<FactEntry> recentFacts
) implements CustomPacketPayload {

    public record LinkEntry(int targetEntityId, float lambda, float targetX) {}
    public record FactEntry(byte factTypeId, int day, String subject) {}

    // 旧12引数互換コンストラクタも必ず残すこと（コンパイル安全網）
    public FluctlightSyncPayload(
            int entityId, float x, float c, float crisisAcc, float rewriteThreshold,
            float integrity, int intentTargetId, short fractureCount, byte stigmaLevel,
            byte archetypeId, byte commandId, List<LinkEntry> links
    ) {
        this(entityId, x, c, crisisAcc, rewriteThreshold, integrity, intentTargetId,
                fractureCount, stigmaLevel, archetypeId, commandId,
                (byte) 0, (byte) 0, false, links, List.of());
    }
}

// 2. LifeRecordPayload.java (離別完了時・主役死亡時に該当ServerPlayerへ送信)
public record LifeRecordPayload(
        String companionName,
        String epithetKey,
        int totalDays,
        int temptedNights,
        int keptNights,
        boolean partedByRelease,
        List<FluctlightSyncPayload.FactEntry> entries
) implements CustomPacketPayload {
    public static final Type<LifeRecordPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(FluctlightMod.MOD_ID, "life_record"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LifeRecordPayload> STREAM_CODEC = ...;
}
```

---

#### C. 事前合意ローカライズキー一覧（`neon-ux-client` が `en_us.json` / `ja_jp.json` に全登録）

既存の全49キーを保持した上で、以下のキーを追加する：

```json
{
  "itemGroup.fluctlight.lab": "Fluctlight Lab (Creative) / Fluctlight 実験室",
  "item.fluctlight.gnawed_bone": "Gnawed Bone / かじりかけの骨",
  "tooltip.fluctlight.gnawed_bone.desc": "Left behind at dawn by a wolf that chose to move on. / 去ることを選んだ狼が、最後に置いていった形見。",

  "fact.fluctlight.none": "No notable memory / 特記事項なし",
  "fact.fluctlight.healed_wound": "Day %d: Tended wounds (%s) / %d日目: 傷を手当てしてもらった (%s)",
  "fact.fluctlight.returned_rescue": "Day %d: Turned back to shield %s and got hurt / %d日目: %sを庇いに引き返し、傷を負った",
  "fact.fluctlight.left_unhealed": "Day %d: Left wounded without care (%s) / %d日目: 傷ついたまま放置された (%s)",
  "fact.fluctlight.rescued_by_partner": "Day %d: %s came back to save me / %d日目: ピンチの時に%sが助けに来てくれた",
  "fact.fluctlight.struck_by_partner": "Day %d: Struck by %s / %d日目: %sに叩かれた",
  "fact.fluctlight.waited_laggard": "Day %d: Turned back to wait for %s / %d日目: 遅れた%sを振り返って待った",
  "fact.fluctlight.averted_gaze": "Day %d: Began averting gaze from %s / %d日目: %sから目を逸らすようになった",
  "fact.fluctlight.hesitated_night": "Day %d: Stood awake outside in hesitation / %d日目: 迷いの夜、眠らずに外に立っていた",
  "fact.fluctlight.endured_temptation": "Day %d: Could have walked away, yet stayed (%s) / %d日目: 手放せば楽になれたが、%sのそばに残った",
  "fact.fluctlight.released_bond": "Day %d: Left a keepsake and let go of %s / %d日目: 形見を置き、%sへの絆を手放した",

  "epithet.fluctlight.stayed_to_end": "The One Who Stayed / それでも、そばにいた者",
  "epithet.fluctlight.walked_away": "The One Who Let Go / 静かに去った者",
  "epithet.fluctlight.shield_bearer": "The One Who Turned Back / 引き返して盾となった者",
  "epithet.fluctlight.wary_soul": "The Cautious Heart / 距離を測っていた者",

  "hud.fluctlight.facts_title": "Recent Memories / 最近の記憶",
  "hud.fluctlight.facts_empty": "Observing quietly... / 静かに様子を見ている…",
  "hud.fluctlight.record_title": "Life Record — %s (%d Days) / 一生の記録 — %s（%d日間）",
  "hud.fluctlight.record_summary": "Nights tempted: %d  |  Nights stayed: %d / 楽になれた夜: %d  |  残った夜: %d",
  "hud.fluctlight.record_dismiss": "[Press ESC or Sneak to close] / [スニークで閉じる]"
}
```

---

## 6. 大規模ロードマップ（`v0.3` → `v0.5` → `v1.0`）と遅延時カット順

### 6.1 遅延時のカット順（v0.3 スプリント防衛線）
- **絶対に削らない核**：①Step 0（7大バグ完治） ②20 TPS予算ゲート ③Tier-0 抜刀反応・4軸気質 ④主役狼の「迷って引き返す救助 ↔ 実回復手当て/放置 ↔ 夜の決定論選択・8.5m寝床距離・目を逸らす・オンカメラ形見（かじりかけの骨）」。
- **万一詰まった時に縮退する順**：①一生の記録オーバーレイの装飾（チャットへの整形年表出力で代替可） → ②同行2匹目の遅れ通知 → ③好奇心軸の平時寄り道。

### 6.2 中長期ロードマップ
- **`v0.3`「振り返る狼と、息づく世界」** *(本スプリント)*：7大バグ完治、4軸気質＋全Mob抜刀/距離反応、主役狼の引き返し救助・手当て・夜の選択・形見・三事実レンズ・一生の記録、サバイバルレシピと実験室分離。
- **`v0.5`「見ていた者たち（Society & Echoes）」**：
  - `Tier-1` 主役対象を **村人・猫・馬・羊・アルマジロ・クリーパー** へ拡張。
  - 視線と音の信念分離、**対面2秒で最大2ホップ伝わる噂と反証訂正**、危険地点と凶器の記憶。
  - **1×1村人取引所の静かな絶望**：ブロック破壊はせず、監禁された村人は取引時に一切目を合わせなくなり（顔を背け）、出口を開けても外に出て来なくなる一方、広場で暮らす村人は襲撃の夜に戸を開けてあなたを待つ。許可範囲での北門（感圧板）実験場を追加。
- **`v1.0`「それでも、残った（Still Here）」**：
  - 世代を越えた手本と観察継承（ボールドウィン遺伝＋文化）、任意の「長い冬（100日企画モード）」、実験室での反実仮想A/B比較実行（厳密な誘惑テスト4条件監査）、独自IPブランド＋専用サウンド・アートでの正式リリース。

---

## 7. `neon-auditor`（監査官）の受け入れ基準・必須テスト項目

`neon-auditor` はソースを編集せず、以下 **8項目の全PASS** を確認してから完了報告を行うこと：

1. **ビルド＆JUnit完全通過**：`.\gradlew.bat test build --no-daemon` が Exit Code `0` で成功し、以下の新規単体テストを含む全テストが Green であること：
   - 脅威減衰で加害者の $\lambda$ が正方向へ回復しないこと（加害トレース分離テスト）
   - LOD0 (`dt=0.5s`) と LOD1 (`dt=1.0s`) で同一危機入力に対する `crisisAcc` 推移が一致すること
   - `cmdDwell` 中に対象UUIDだけが別候補へすり替わらないこと
   - $|\lambda| \ge 0.30$ の相手が60秒未観測でも追放されず、アーカイブから復元されること
   - 無傷（回復量0）の給餌連打で `todayGrace` が増えず重荷が帳消しにならないこと
   - `evaluateNightChoice` が同じ入力列に決定論で同じ結果を返し、`avertNights >= 2` 未満で `RELEASE` が絶対起きず、ベッドスキップ（同日再評価）で二重実行されないこと
   - `targetRestingDistance()` が常に `[1.8f, 8.5f]` に収まり 12m ワープ域に入らないこと
2. **奇数ID攻撃不発の根絶**：`ai/` および `mixin/` 内に `tickCount %` が残っておらず、`gameTime >= nextReadyTick` 方式になっていること。
3. **Dedicated Server 安全性**：`core/`, `ai/`, `server/`, `item/`, `block/`, `registry/` に `net.minecraft.client.*` および `FluctlightClientState` への直接 import が **0件** であること（`FluctlightNetworking` のクライアント呼び出しも内部クラス等で安全分離されていること）。
4. **通常画面のネタバレゼロ**：Vision OFF かつ実験室ツール未保持の通常サバイバルで、常時ミニHUD・上部バナー・`[LATENT]` ネタバレが表示されず、ゴーグル装備/保持注視時のみ数値なしの「三事実」が表示されること。
5. **形見の非増殖・オンカメラ保証**：`mementoDelivered` フラグが NBT 永続化され、`GNAWED_BONE` が1頭につき生涯1個しか出ないこと。
6. **温厚Mobクラッシュ防止＆非破壊**：生の `doHurtTarget` 呼び出しが 0件（`safeAttack` 経由）、ブロック破壊コードが 0件であること。
7. **翻訳キー・レシピ・アセット完全性**：`en_us.json` と `ja_jp.json` のキー集合が完全一致し、コード内の全翻訳キーが存在し、`gnawed_bone` の model/16x16 PNG および2種の recipe JSON が正常であること。
8. **ファイル競合ゼロ確認**：`git status` / `git diff` 上で不正な残骸やマージ破損がないこと。
