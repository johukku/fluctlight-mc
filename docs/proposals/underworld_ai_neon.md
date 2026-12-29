# Underworld AI・機動刷新プロポーザル (`fluctlight-mc`)

## 1. 村人の投擲援護（逃走最優先）
- **行動優先順位（Escape First）**:
  - `VillageLife#takeCover` を絶対最優先とし、`danger距離 < 6.0m`・被弾直後・避難先未到達時は投擲を完全禁止（ゴーレム背後退避・ドア閉鎖・離脱を最優先）。
  - 退避完了（`SocialAct.LOOK_UP` 相当）または距離 `6.0〜13.0m` で遮蔽/高所/ゴーレム越しを確保できた瞬間のみ、立ち止まりすぎない短いモーションで1発援護し即再退避へ戻る。
- **2系統の投擲（牽制 vs ケア）**:
  - **牽制・怯み（Distraction/Stagger）**: 敵へ非致死の軽量投擲（実質ダメージ `0〜1`、軽ノックバック＋一瞬の視線逸らし・移動テンポ阻害）。前衛の反撃隙と味方の逃走時間を稼ぐ。
  - **ケア・補給（Care）**: HP `< 70%` の味方・プレイヤーへ食料投擲演出。着弾時に実HP減少分のみ `1.5〜2.5HP` 回復＋軽微な満腹補助、`s.helpedCount++`（`LivingHealEvent` の満タン無効仕様と整合）。
- **職業フレーバー（バニラ資産再利用・非破壊）**:
  - 農民＝ジャガイモ牽制／パン・ベイクドポテト回復、肉屋＝肉片牽制／焼き肉回復、鍛冶・石工＝小石・鉄屑の強めノックバック牽制。
  - 司書・聖職者＝紙束牽制＋鐘/警告の伝達距離延長（`VillageDefense.EARSHOT` 拡張）。爆発・火炎・毒霧・ブロック改変は一切なし。
- **気質・λゲート（Pure-Java `core/mind/VillagerThrowPolicy`）**:
  - `boldness < 0.35` は純逃走固定。`warmth >= 0.50` かつ対象 `λ >= 0.35` でケア優先、`boldness >= 0.45` かつ村/味方 `λ >= 0.20` で安全圏からの牽制投擲を解禁。
  - 既存 `VillagerEmergenceHooks` の `STALK_AND_BETRAY` 個体は援護せずドア妨害を維持。絶対 `gameTime` クールダウン（牽制 `50〜80t`・ケア `100〜140t`、剰余禁止）。
- **射線安全（`FireLane` 徹底）**:
  - 発射直前に `FireLane.isBlockedBy`（`CAREFUL_HALF_WIDTH` 適用）で村人・ゴーレム・高λ味方を判定。射線被り時は投げず即中止し、誤爆やゴーレム敵対事故を防止。
- **アイテム非複製 & サーバー安全**:
  - 拾得可能な `ItemEntity` は一切生成せず、専用の非回収プロジェクタイル（着弾時 `ItemParticleOption`＋効果音で消滅）を使用。
  - 食料ケアは `Villager#getInventory()` の実消費を原則とし、在庫切れ時は回復不可（小石等の非アイテム牽制のみ許可）。接触ダメージ経路は `FluctlightOverrideGoal#safeAttack` 準拠。

## 2. 「もそっと感」脱却と真の賢さ（20 TPS予算内）
- **現状コードの具体ボトルネック**:
  - **思考・再経路の遅延**: `Cortex` の `THINK_COMPANION=10t` / `THINK_AMBIENT=20t`、`BodyController#walkByBrain` の `BRAIN_REPATH_TICKS=20L`・`BRAIN_REPATH_DISTANCE_SQ=2.25^2`・村人 `brainWalkSpeed=0.6` が初動と切り返しを鈍重化。
  - **A*経路への過度な依存**: 移動が `PathNavigation#moveTo`（全体 `<=2/tick` 予算）任せで、近距離の `MoveControl` 直接操舵が `CombatActuator#continueStep` / `closeIn` 末端に限定。
  - **頭と体の機械的遅延**: `BodyController#look` が固定速度（`20〜35f`）、`scan()` が `12t` 周期の機械的首振り。`SpatialMobGrid` 10t再構築と `LOD0=10t` 周期も近接反応を遅らせる。
  - **Brain系の戦術制約**: `CombatActuator.Kit.of` が `usesAttackMemory()` モブを `MELEE` 固定にし、回避ステップや遮蔽行動を封じている。
- **20 TPS安全な刷新策（`<=24` LOS / `<=2` Pathfind / `<=10` LOD0 / ゼロper-tick割当）**:
  - **イベント駆動マイクロ反射**: 被弾・味方被弾・敵の弓引き/クリーパー膨張・突進を `Cortex#onHurt`/`onStartle` で即時 `thinkAt=0` 化し、A*非消費＋`SafeGround.stepTo` 検証済みの短距離回避（`0.6〜1.5m` の横ステップ/バックステップ）を1〜2t以内に発火。
  - **ローカル操舵＋ストレイフ＋緩急（Sprint-Bursts）**: 見通し内・近距離（`< 10m`）は A* を使わず `MoveControl`＋軽量ベクトル合成（目標追従＋味方分離＋壁回避）で滑らかにストレイフ。危機初動のみ短時間ダッシュ（`15〜25t`、バニラ上限速度内・バフなし）＋到達前の減速で機敏な緩急を演出。
  - **先読み視線（Anticipatory Gaze）**: `Sighting#expectedX/Z` の移動先読み・経路の次コーナー先見・攻撃予備動作の注視を実装。緊急度で旋回速度を可変化（平常 `15f` → 警戒 `35f` → 危機 `55f`）、首が先に動いて体が追従する所作へ。
  - **軽量地形認識（Cover / Chokepoint / High-Ground / Light）**: LOD0モブのみ絶対 `gameTime` 間隔（`20〜30t`、固定長配列再利用）で近傍 `5x3x5` を評価し、遮蔽角・狭路（ドア/通路）・高所（`+1〜2m`）・光源（明るさ `>=8`）をスコア化。遠距離は遮蔽裏から顔出し射撃、前衛は狭路封鎖、村人は明所/屋内へ退避。
  - **短期戦術チェイニング（Pure-Java `core/mind`）**: 1手完結を廃し2〜3手の短命マイクロプランを `MindMemory` に保持（例: `盾ブロック→逆側フランク→追撃`、`近接圧迫→横跳び→遮蔽越し離脱`、`味方ピンチ→割り込みshove→後退`）。阻害時は `FlankMemory` と同様に即破棄し固着回避。
  - **社会シグナル連鎖**: `Observation` / `SocialCue` 受信時に `1〜3t` の自然な位相差で一斉視線誘導・警告音・姿勢変化を発火させ、「個が察し群れが呼応する」知性をネタバレ無しHUDのまま可視化。
- **不変条件と品質チェック**:
  - `core/mind` は完全Pure-Java（MC/NeoForge import 0）でJUnit 5単体検証。Dedicated Serverで `net.minecraft.client.*` 非参照。
  - 自己書換・外部λ介入は `forceSetLambda`＋`rewardFreeze=20` を厳守し、行動高度化による報酬ハッキングを防止。

## 3. アンダーワールド志向ビジョン & 小ステップ導入計画
- **目指す世界像（完全オリジナルIP・EULA/MIT準拠）**:
  - 「スクリプトNPC」ではなく、気質・記憶・関係値（`λ`）・規範（天命/禁忌に相当する独自概念）の葛藤から自律的に生き・守り・迷う住民と騎士団・集落・軍団が織りなす生きたファンタジー世界。
  - 外部IP名・固有名詞は一切持ち込まず、`Collective` / `Allegiance` / `Observation` を純粋拡張。共感/烙印のHP・速度バフ禁止、ブロック非破壊、MIT無料配布を貫徹。
- **Step 3（直近: 機動刷新＋村人投擲援護）**:
  - `core/mind` に `VillagerThrowPolicy`・マイクロ反射・ローカル操舵合成・先読み視線計算を追加し JUnit 5 で全経路検証。
  - `BodyController` / `Cortex` へ可変視線・短距離ステアリング・初動ダッシュ緩急を導入し、`VillageLife` へ逃走最優先の職業別投擲援護（`FireLane`・非複製）を統合。
- **Step 4（戦術連鎖＋生きた集落防衛）**:
  - LOD0限定キャッシュ地形認識（遮蔽/高所/狭路/光源）と2〜3手戦術チェイニングを `CombatActuator` / `MindPolicy` へ統合。
  - 村人（警告・投擲・ドア封鎖）↔ ゴーレム（狭路阻止）↔ 護衛/仲間（側面挟撃）の三層防衛と社会シグナル連鎖を完成。
- **v0.7〜v0.8+（生きた領土・騎士団・軍団へ）**:
  - `Collective` / `Allegiance` を拠点生活・見張り交代・騎士団/ギルド・規範葛藤による自律史へ拡張し、`Life Record` に歴史が刻まれる循環を構築。
  - 既定 `warScale = skirmish` を維持しつつ小隊〜軍団戦へ段階拡張。永続構造物配置前に独自 `mod_id` 改名と大型音声の別JAR分離を完了。
