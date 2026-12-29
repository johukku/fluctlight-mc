# Underworld AI マスター統合仕様書 (`underworld_ai_master.md`)
基準: `f670d41` (v0.6.2) ｜ 統合・裁定: Carbon High (Claude / Astra / Neon 統合＋独自設計)

## 0. 北極星（SAO アンダーワールド志向の核）
- **本質**: 外部IPの名や見た目ではなく、**「心（`λ`・4軸気質・記憶）を持つ住民が役割と掟（逃げる規範）の中で生き、絆と意志で小さく掟を越える創発世界」**を作る。
- **原点の一場面**: 警報でゴーレムの陰へ逃げた村人が、顔だけ覗かせ、震えて芋をしまう（躊躇）か、味方の窮地に1個だけ投げてすぐ引っ込む。その記憶（`FactType.LENT_A_HAND`）が自警団（v0.7）→衛士・騎士団・軍団（v0.8+）へ育つ。共感HP/速度バフ・地形破壊・有料限定要素は一切禁止（MIT・オリジナルIP改名をv0.8前に完了）。

## 1. 村人の投擲援護仕様（Escape First・非複製・ヘイト安全）
### 1.1 避難最優先と既存競合バグの解消（Astra指摘＋Carbon裁定）
- **二重競合の遮断**: 現行は `PROTECT_ALLY` 発火中の村人が `MindPolicy.reactToThreat` で素手突撃（`SHIELDING`）または `VillagerEmergenceHooks.tickSaintVillager`（無からパン粒子で2HP回復＋敵前接近）へ入り、`SocialPolicy.answersCall` の避難も無視する。
- **優先順位の固定**: 非戦闘員の村人は警報中、`PROTECT_ALLY` による接近・護衛を禁止し必ず避難（`EVADE`）を優先（`STALK_AND_BETRAY` の悪意個体のみ除外）。`PROTECT_ALLY` は安全確保後の投擲意欲 `pluck` 加算にのみ使う。
- **避難先優先順（`VillageLife.takeCover`）**: ①生存ゴーレム背後2.5m（`TacticalMind.behind`）→ ②既知の脱出口（`EscapeMemory`）→ ③脅威と逆方向の自宅（`HOME <= 24m`、扉はバニラ任せ）→ ④近傍遮蔽（`CoverSense`）→ ⑤8m離脱。
- **状態機械 (`society/VillageToss`)**: `ESCAPE` → 安全条件成立で `PEEK (7t)` → 直前再確認し `TOSS (1t)` → 即 `ESCAPE`。
  - `VillagerModel` は腕振りがないため、`CrossedArmsItemLayer`（`MAINHAND` 表示・`dropChance=0`・終了/中断時即クリア）＋視線＋微 `nudge(0.06)` で予備動作を見せる。`PEEK` 中は `BodyController.hold` で自座標 `WALK_TARGET` を維持しパニック上書きを防ぐ。
  - **投擲共通ゲート**: 成人・非睡眠/非取引・`HP >= 60%`・直近 `80t` 被弾なし・自分が敵の `target` でない・距離 `6〜10m`（ゴーレム/遮蔽裏のみ `4〜10m`）・背後に退路あり・敵が味方（村人/ゴーレム/プレイヤー/ペット）を攻撃中（寝た子は起こさない）。
- **意欲判定 (`core/social/AidPolicy`, Pure-Java)**:
  - `pluck = boldness + 0.35*max(0, λ[ward]) + 0.20*warmth + 0.20*(inCover) + 0.05*min(3, recentAllies) - 0.50*(1-hp)`。
  - `pluck >= 0.55` で `LEND_A_HAND`（投擲）、`0.45 <= pluck < 0.55` または射線閉鎖時は **`THINK_BETTER_OF_IT`（物を握って迷い、投げずにしまう仕草）**を発現。威力・射程は全個体同一。

### 1.2 2系統の投げ物・在庫保存則・射線安全（Claude×Astra折衷裁定）
| 種別 | 対象・条件 | 処理・物理・安全設計 |
|---|---|---|
| **差し入れ (Care)** | `2〜6m` の負傷/空腹プレイヤー（満腹`<=14` or `HP<60%`, `λ>=0.20`）または負傷村人（`HP<70%`, `λ>=0.15`） | `TOSS` の瞬間にのみ `getInventory().removeItem(slot, 1)`（準備中消費ゼロ＝死亡/読込解除で消失・増殖なし）。繁殖余剰 **`>= 12 FOOD_POINTS`（農民は種用+1個）** を必ず残す。プレイヤーへは実物 `ItemEntity`（`setTarget(uuid)`）、村人へは1食実消費で `+2 HP`（旧聖人無償回復を置換）。`600t` 以内に実食した時のみ実績計上（スタックNBT汚染なし・1日2回上限）。 |
| **牽制 (Distraction)** | 味方を攻撃中の `VillageLife.isMenace`（点火クリーパー・エンダーマン・ボス・`KB耐性>=0.5` 除外） | **雪玉/`hurt(0)` は厳禁**（敵の `lastHurtByMob`/ターゲットが村人に移り自殺になる）。専用 `TossedItem`（`ThrowableItemProjectile`, `noSave()`, 寿命`40t`, 村同時2/次元6上限）で **`hurt` 非呼出**・微押し出し `0.14*(1-KB_RES)`・`8t` 視線誘導＋移動 `0.5x`（`navigation.stop()` はゾンビ攻撃Goal 20t停止ハメになるため禁止；`CombatActuator` 制御敵には `distractedUntil = now+6t` 付与）。対象免疫 `60t`・個人CD `120t`。`super.onHitBlock` 非呼出（**警鐘の誤打鐘・飾り壺破壊を防止**）、粒子を出して消滅。 |

- **二重誤射防止**: ①発射前に `ThrowLane`（`FireLane`＋短距離放物線頂点検査、村人・ゴーレム・プレイヤー・ペット保護）で `ambient` LOS枠を確認、②飛翔中は `TossedItem#canHitEntity` で `isMenace` 以外を素通し。
- **職業フレーバー（強さ均一・非増殖）**: 農民は実在庫の余剰芋/人参/ビートを消費。他職は警報後600tで回復する3発分の仮想「懐」演出（漁師:生鱈、肉屋:骨、羊飼い:羊毛、司書/製図:迷ってから紙、石工:粘土玉、鍛冶3職:火花粒子の木炭[着火なし]、矢師:羽根、聖職者:差し入れ優先/空瓶、革職人:革片、無職:棒と最速逃走、行商人:ラマ裏避難のみ）。

## 2. 「もそっと感」脱却と20 TPS知能刷新（コード検証済み根本原因→対策）
| 根本原因（現行コード特定） | 20 TPS安全な解決策（既存予算 `<=24` LOS / `<=2` Path / `<=10` LOD0 厳守） |
|---|---|
| **① 初見反応の空白（平均18t/最大37t）**<br>`CortexSenses.reflexes()` に「脅威初視認」ビットが無く `THINK_AMBIENT=20t` 待ち＋`VillageLife.LOOK_OUT=20t`＋`onStartle` の `nudgeUntil=MAX_VALUE` 残留バグ。 | **L0 イベント反射 (`<=16/tick`)**: 「未知→視認 / 40tぶり再視認」の立ち上がりで即時 `reflex` 発火。近距離(`8m`)新規脅威で `lookOutAt` 前倒し。矢通過・弓引き・足音/扉（選別 `VanillaGameEvent` 固定64枠リング）に **`3〜8t` の個体別人間的反応遅延**（0t同期は不自然）で「首→微ステップ」の波を作る。`nudgeUntil = min(until, now+4L)` に修正。 |
| **② Brain種の首10°/t固定と扇風機スキャン**<br>`BodyController.lookAt` がBrain種で速度引数を捨て `LookAtTargetSink` 任せ（180°に18t）。`scan()` が12t固定 `±65°` 往復。 | **L1 緩急・先読み視線**: `MobBrainMixin`（`afterBrain`、`lookControl` 直前）でBrain種にも `LookControl` 速度を直接適用。`speed = clamp(残角*0.45, 4, 上限[危機45/声28/平時12])` のイージング旋回、`Sighting.expectedX/Z` 5t先読み、曲がり角3節点前先見、出入口/仲間視線への非周期スキャン、首胴差`>40°`継続時の微歩胴追従。 |
| **③ カクカク移動・背中見せ横移動・無予備動作殴り**<br>マス中心追従、`continueStep` の `setWantedPosition` が敵に背を向ける、`strike` に構えも `swing()` も無い、一定速度。 | **L1 足取りと構え**: ①`nav.isDone()` 時の短距離回避/射線確保を `BodyController.sidle`（敵注視＋前後・横 `SafeGround.stepTo` 検証付き `MoveControl.strafe`）へ置換。②近接 `strike` を **3段化（構え`6t`→`swing`+`safeAttack 1t`→残心`6t`、総周期20t維持＝見て避けられる公平さ）**。③自経路の平坦直視2〜3節点スキップ（節点更新時のみ・床調査`<=96セル/t`・停滞時即解除）＋角手前 `0.85x` 減速＋逃げ初動/踏み込みの緩急（バニラ種別最高速上限内）。Brain経路の実探索回数も同一予算で計測。 |
| **④ 地形無頓着と単発行動**<br>遮蔽・狭路・明暗の比較が無く、1手ごとに途切れる。 | **L2 空間評価 (`CoverSense`/`GroundScore`) & 短期連鎖 (`TacticChain`)**: LOD0(`<=24m`)限定、既存ambient枠から1t 1本の `clip`（100tキャッシュ）で **遮蔽・狭路(`Ecology.isGap`)・高所(`+1..3m`)・明所** を採点。最長80t・2〜4手の割り込み可能型（村人`陰→覗く→投げる→陰`、狼`正面威嚇→側面回り→同時突撃`、弓手`射撃→遮蔽装填`、ゴーレム`戸口封鎖`）を実行。見失時は `Sighting` 最終地点を探して諦める（「人間らしい見失い」で透視感を消す）。戦闘終了時は未使用の `Observation.Kind.ALL_CLEAR` で安堵とアイコンタクトを連鎖。 |

## 3. 推奨ビルド順序とロードマップ（Step 3 との前後裁定）
- **裁定: `v0.6.3`（機動刷新＋村人投擲）を Step 3（夜・洞窟モンスター）の「前」に実装する。**
  - **理由**: ①L0反射・緩急視線・3段構え・`sidle` は既存の動物・村人・イリジャー全員を即座に生かし、Step 3 モンスターにも初日から適用でき二度手間（10種以上の再調整）を防ぐ。②`TossedItem` はバニラゾンビ等にも即有効で、怪物高度化前に村防衛の手触りを確定できる。

| 段階 | スコープ（1ステップ＝1変化・1検証） | 合格基準（JUnit 5 + GameTest + 実測） |
|---|---|---|
| **v0.6.3a-c**<br>機動基盤 | 計測ログ → L0初見反射(遅延波)・`nudgeUntil`修正 → L1緩急先読み視線(Brain首解放) → `sidle`・3段`strike`・角丸め | 初見反応平均`<=11t`(最小`>=3t`)、村人180°振り向き`<=8t`、横歩き時敵との角度差`<25°`、プレイヤー被ダメ変化`±10%`以内、20 TPS維持。 |
| **v0.6.3d-e**<br>村人投擲 | `AidPolicy`/`SocialAct` 追加 → 避難優先修正＋在庫消費差し入れ（聖人置換）→ `TossedItem` 牽制＋職業懐演出 | `villagerFleesBeforeThrowing`（3mで投擲0）、在庫・床・受取人合計保存則、`tossedPotatoDrawsNoAnger`（敵target不変・鐘不鳴）、5人投擲でもゾンビ前進`>=75%`（ハメ防止）。 |
| **v0.6.4**<br>Step 3 夜怪物 | `Enemy` は `BodyTraits` 除外を維持（他Mod互換）し、L0/L1視線＋`FluctlightOverrideGoal`/`SquadConduct` 拡張で種別戦術（スケルトン遮蔽撃ち移動、クモ高所監視、クリーパー視線停止等）を実装 | 音なし映像で種の癖を判別可能、バニラ比で理不尽な死亡率急増なし、全予算内。 |
| **v0.6.5**<br>Step 4 水・空 | 水棲・飛行区分を `BodyTraits` に分離（地上用角丸め・`sidle` 非適用）。視線・反射波・魚群旋回・アレイ差し入れ運搬を導入 | 落下・窒息・壁めり込み0、魚群の位相差旋回、20 TPS維持。 |
| **v0.7**<br>集落の記憶と改名 | ブロック非配置で `CollectiveKind.SETTLEMENT` 解禁（村の記憶・掟の緩やかな変化・自警団候補・`ALL_CLEAR`）＋**独自ブランド/`mod_id` 改名と旧セーブ移行** | 投擲経験の多い村と臆病な村で説明なしに気風差が分かる、旧IDセーブ無損移行。 |
| **v0.8 → v1.0+**<br>砦・騎士団・軍団 | 村で実績（`LENT_A_HAND`）を積んだ住民が門衛・騎士団・ギルド役職（`Allegiance` 期限任務）へ昇格。物理斥候・野営地・`LEGION` 戦術学習（能力値でなく「型」を学習、`warScale=skirmish` 既定、大型音声は別JAR） | 偵察迎撃〜籠城〜再建の1サイクル完走、遠方未ロード時の仮想増殖0、MSPT `<50ms` (p95)。 |

### 並列実装の非重複ファイル分割（v0.6.3 着手用）
1. **Core (`core/**` + JUnit)**: `AidPolicy`, `GroundScore`, `TacticChain`, `SocialAct`, `SocialPolicy`, `MindPolicy`, `FactType`
2. **Body (`ai/body/**`, `ai/BrainIntentHooks`)**: `Cortex`, `CortexSenses`, `BodyController` (`hold`/`sidle`/緩急視線/3段`strike`), `CombatActuator` (`distractedUntil`)
3. **Society & Entity (`society/**`, `entity/TossedItem`, `registry/ModEntities`, `client/`)**: `VillageLife`, `VillageToss`, `CoverSense`, `ThrownItemRenderer` 登録
4. **Verification (`gametest/**`)**: 機動計測・投擲保存則・ヘイト不変・ハメ防止 GameTest 群
