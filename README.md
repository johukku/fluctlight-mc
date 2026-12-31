# Flickermark — 揺灯辺境記 (`fluctlight-mc`)

> 「自分で思いやりを捨てられる存在が、それでも思いやりを保つか。」  
> Self-rewriting empathy, homeostasis, curiosity, and mental interference for **all mobs** in Minecraft.

原案・理論リポジトリ：[johukku/fluctlight-lab](https://github.com/johukku/fluctlight-lab)

## 概要 / Overview

**Flickermark**（旧称 Project: Fluctlight）は、人工生命研究 `fluctlight-lab` の理論（恒常性欠乏 `x`・好奇心 `c`・共感結合 `λ ∈ [-1, +1]`・一手固定報酬・三因子学習・自己書き換え）を **外部LLM APIゼロ・純ローカル20 TPS** で Minecraft の全 Mob に組み込む NeoForge Mod です。

- **Minecraft**: `1.21.1`
- **Loader**: `NeoForge 21.1.176`
- **Java**: `21`
- **Mod ID**: `flickermark` (`0.7.0`)。v0.6.5 までの `fluctlight` のワールドとサーバー設定は、そのまま引き継ぐ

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
   - **狼**（破断で赤目・跳躍強襲／聖痕狼は護衛。お座りの命令は破断しても守る）
   - **エンダーマン**（高好奇心・`λ >= 0.25` で視線休戦・空間転移レスキュー）

## 大脳皮質の置換 (v0.4)

地上の動物・ペット・ゴーレム・村人は、バニラの「うろつき・見回し・追従」の代わりに、種族に依存しない一つの心で動きます。

- **`core/mind`（純Java）**: 見たもの・聞いたものだけから意図を一つ選ぶ（追従、見失った場所の探索、道が無いときの待機と再挑戦、護衛、退避、離別後の独立生活など）。4軸気質が間合い・粘り・勇気・好奇心を変える。
- **`ai/body`**: 移動・視線・攻撃の唯一の書き手。`FluctlightCortexGoal` は毎回まずバニラや他 Mod の Goal に順番を譲り、空いているときだけ体を使う。Goal は削除しない。
- **バニラに任せるもの**: 炎上・溶岩・窒息、お座り・リード・乗車、繁殖、村人の仕事・取引・睡眠、バニラの戦闘 Goal。敵対・飛行・水棲 Mob と独自の経路探索を持つ種族は v0.3 のまま。
- **所有者へのワープ**: 絆のあるペットだけの保険（24m 以上で見えない、または 32m 以上）。離別した個体は、`cortexMode` に関係なくワープも追従もしない。
- **所有権**: 自分が出した経路・`WALK_TARGET`・攻撃対象だけを参照で覚えて片付ける。フラグを宣言しない他 Mod の Goal を持つ個体は、体の持ち主が分からないので v0.3 の方式に戻す。

サーバー設定 `config/flickermark-server.toml`（ワールドごとに変えるときは `<world>/serverconfig/` に置く）:

| 項目 | 値 | 既定 |
|---|---|---|
| `cortexMode` | `patch`（v0.3 動作）/ `shadow`（v0.3 動作のまま新しい判断を debug ログに出す。視線判定は、ほかが使い残した分だけを使う）/ `replace` | `replace` |
| `allowSitBreakOnCrisis` | 所有者の危機に、お座り中の狼が立ち上がってよいか | `false` |

## 戦闘・騎乗ペア・戦術 (v0.5)

- **本物の武器**: `CombatActuator` が弓・クロスボウ・ポーション・雪玉などを、種族ごとの間隔で使う。弓が無ければ近接で戦う。味方（`λ > 0.25`）が射線に入ったら武器を下ろし、横へずれてから撃つ。
- **見つめ合いで止まらない**: 深い憎しみ（`λ <= -0.60`）はすぐ交戦し、浅い恨みは 60〜140 tick 見張ってから交戦する。
- **目撃した者だけが恨む**: 味方の悲鳴は壁越しでも届いて護衛に向かわせるが、加害者への `λ` が下がるのは、加害者を実際に見た個体だけ。
- **クリーパー**: Fluctlight が着火した爆発はブロックを壊さない。バニラの判断や、プレイヤーの着火はそのまま。
- **騎乗ペア**: `RidingDirector` が、乗り手と乗り物の `λ` を平均せずに調停する（協力・拒否・警告・安全な場所への振り落とし）。対象はスパイダー × スケルトン / ストレイ / ボグド。`RidingDirector.verify` で増やせる。
- **二度目が変わる**: 塞がれた側や盾で防がれた側を 1 分覚えて、次は反対側から近づく。味方が先に戦っていれば別の角度から挟む。臆病な個体は、知っている一番頼れる味方の後ろへ逃げる。

## 白騎士と黒曜の軍団 (v0.7b)

- **白のカンデリス**: 雪灯騎士（純白の軍馬に乗る）、灯守の盾、帰鐘手。**黒のオルドヴァルグ**: 黒曜重騎士、鉄門の斧槍、黒曜の断ち手、黙撃の弩。
- **7段階の騎馬突撃** (`core/legion/CavalryCharge`): 面甲を下ろし、速歩から襲歩へ移り、槍で突いて駆け抜ける。正面で構えた斧槍は馬を止めて槍を折り、側面からの突撃は歩兵の列を破る。
- **隊の戦い方** (`society/LegionConduct`): 盾の壁、合図で開く射線と三連の斉射、12 tick の溜めがある大鉈。味方と休戦中の相手は傷つけない。
- **顔**: 白は戦いのときだけ面甲を閉じる。黒は、上官が近くにいないときに、信じた相手にだけ面甲を上げる。
- **見た目の確認**: `gradlew modelPreview` が、ゲームを起動せずに `build/preview/` へ4方向の画像を書き出す（jar には入らない）。

## 大旗と命令の拒否、双門の谷 (v0.7c)

- **大旗**: 白と黒の旗手が、高さ4mの大旗を運ぶ。旗から12m以内の味方は崩れにくい。旗手が倒れると旗は16 tickで地面に落ち、仲間の一人が武器をしまって拾いに行く。同じ旗が二つになることはない（`world/BannerLedger`）。
- **命令の拒否**: 相手の側に信じた友（`λ >= 0.45`）がいると、兵は突撃の命令を断って引き返し、同じ命令ではその友を狙わない（`core/legion/OrderRefusal`）。
- **双門の谷**: `/place structure flickermark:twin_gate_valley` で置ける。石橋と浅い川をはさんで、白の門と厩舎、黒の門が向かい合う。自然には生成されない。
- **`/fmark`**（`trace` 以外は OP 2）:
  - `/fmark battle start candelis <人数> vs ordvarg <人数> [at <x> <y> <z>] [valley]`
  - `/fmark battle freeze` / `unfreeze` / `clear`
  - `/fmark banner fall`
  - `/fmark trace <対象>`
- **谷の見た目の確認**: `gradlew valleyPreview` が `build/preview/` へ画像を書き出す（jar には入らない）。

## 突撃の繰り返しと対騎兵の陣形 (v0.7d)

- **突撃の繰り返し**: 雪灯騎士は敵の中で止まらず、18mほど離れてから向きを変え、もう一度突撃する。1頭につき6回まで。槍が折れるのは、構えた斧槍に止められたときだけ。囲まれたときは長剣で道を開く。
- **対騎兵の陣形** (`core/legion/FormationDoctrine`): 前から盾、斧槍、弩の順に並び、大鉈は両脇で待つ。盾と弩は騎兵を追わない。斧槍は騎兵が14mまで近づくと一斉に構える。大鉈は止まった敵だけに向かい、5m以内で戦って列に戻る。
- `ANTI_CHAMPION`（対英雄）は設定値だけを用意してあり、まだ使われない。

## 兵力差で変わる戦い方 (v0.7e)

隊ごとに、周囲56mの味方と敵の人数を40 tickおきに数える（`core/legion/ForceBalance`）。1.25倍以上かつ2人以上多ければ優勢、0.8倍以下かつ2人以上少なければ劣勢になる。

| | 互角 | 優勢 | 劣勢 |
|---|---|---|---|
| 白の騎兵 | 同じ一か所へそろって突撃する | 敵を囲んで回り、別々の方向から順に突撃する | 弓兵のそばに固まって回り、隙ができたときだけ突撃する |
| 黒の歩兵 | v0.7d の4列 | 盾と斧槍が外を向く円陣を組む（盾が3人以上のとき） | 孤立した敵を一人ずつ、全員で倒す |

- **槍の薙ぎ払い**: 敵の多い側を選び、右か左へ斜めに振り下ろす。一振りで何人にも当たる。同じ突撃で同じ相手に二度は当たらない。
- **軍馬の体当たり**: 駆ける馬は、ぶつかった敵を傷つける。盾を持つ敵には、より強く当たる。構えた斧槍には止められる。

## 白兵戦への前進と大人数の合戦 (v0.7f)

- **歩兵の前進** (`core/legion/LineStandoff`): 黒は、騎兵が近くにいない限り、弩が残っていても前進し、2mまで近づいて斬り合う。弩は歩きながらではなく、短く止まって斉射する。騎兵が来れば、止まって斧槍を構える。白は、味方の騎兵が馬上にいる間は約10mの距離で待ち、騎兵がいなくなるか敵が8m以内に来ると前進する。
- **すれ違いざまの攻撃**: 馬上の騎士は、突撃中でなくても、手の届く敵を攻撃する。槍なら約3.8m、長剣なら約2.9mまで届く。馬の進路と速さは変わらない。構えた斧槍には手を出さない。
- **300対300**: `/fmark battle start` の人数は、性能設定に関係なく片側1000人まで指定できる。人数が多いほど横に広く並ぶ（300人なら横に9隊）。
- **大人数のときの処理量** (`core/legion/BattleRelief`): 戦う兵が60人を超えると、1 tick あたりの視線判定や経路探索の上限を人数に応じて増やす。最大で5倍までで、決まった上限は超えない。

## 旗を選ぶ村 (v0.7.5)

村が、自分の経験をもとに掲げる国旗を決める。強制的なイベントや税はなく、村のブロックは一つも変えない。

- **領域の地図** (`core/realm/RealmAtlas`): ワールドシードだけで決まる 512 ブロック単位のシャイアと、12×12 シャイアのマーチ。白と黒の土地は、原点付近の 450〜700m で接する。海かどうかは 1 tick に 24 か所ずつ調べ、チャンクは生成しない。プレイヤーがいないマーチでは日付が進まない。
- **村の心** (`core/realm/SettlementMind`): 起きた出来事（救援、食料、見捨て、徴発、加害）を台帳に記録し、夜明けごとに既存の `evaluateNightChoice` で判断する。同じ出来事は二度数えない。旗は満旗、傾旗、半旗、降旗の順に下がり、半旗は最低2日続く。
- **村の旗竿** (`entity/legion/BannerStandEntity`): ブロックではなくエンティティで、1つの村に必ず1本。上端の小さな三角旗は村の色で、国が変わっても残る。占領下では、占領側の旗の下に破れた旗が残る。
- **救援要請書と畳まれた旗**: 襲われた村の住人が書状を渡す。自国の兵に渡せば救援に向かい、相手国の兵に渡せば保護を求めることになる。自分で村を守ってもよい。約束した国が2日以内に来なければ、見捨てられたと記録される。静かに降ろされた旗は、元の国の兵に返せる。
- **納得しない村人** (`society/Dissent`): 旗が変わっても、最大3人は元の国への思いを持ち続ける。新しい兵から顔を背け、元の国の負傷兵にこっそりパンを渡し、大胆な者は夜のうちに村を出る。
- **裾の一針**: 村で手当てを受けたり、村を守ったりした兵の外套に、その村の色の糸が一列残る。所属が変わっても消えない。
- **コマンド**: `/fmark nation list`、`/fmark nation info <国>`、`/fmark village info` は誰でも使える。`/fmark village incident <aid|food|neglect|requisition|harm> <国>`、`/fmark village defect <国> <cause|prepare|force> [preview]`、`/fmark village writ` は権限レベル2。`preview` は村の状態を変えずに、旗が変わるまでの日数を表示する。

## ドキュメント

- [docs/SPEC_MVP.md](docs/SPEC_MVP.md) — MVP 設計仕様書・数理モデル正本
- [docs/SPEC_V02.md](docs/SPEC_V02.md) — v0.2 拡張仕様書（UX / 新ギミック3種 / 4種 Mob 創発 / 監査基準）

## ディレクトリ構成

```text
src/main/java/com/fluctlight/mc/
├── core/        # 純Java数理コア（Minecraft非依存・JUnit対象）
│   ├── mind/    # 純Java認知コア（知覚 → 意図の決定）
│   └── realm/   # 領域の地図・村の心・出来事の台帳
├── attachment/  # NeoForge Data Attachment 永続化
├── ai/          # FluctlightOverrideGoal / Mob・Villager 創発フック / BrainIntentHooks
│   └── body/    # Cortex / FluctlightCortexGoal / BodyController（体の唯一の書き手）/ CombatActuator / RidingDirector
├── mixin/       # Brain系Mob介入・Goalの一時停止・所有者ワープの制限
├── world/       # SpatialMobGrid / Beacon・Prism トラッカー / 大旗の台帳 / 双門の谷
├── realm/       # 村の発見と保存・旗竿・書状の受け渡し
├── command/     # /fmark
├── server/      # FluctlightServerHandler / GimmickServerEvents
├── network/     # S2C 差分同期・RewriteEffect パケット
├── block/       # DeprivationBeacon / AnomalyPrism
├── item/        # FluctlightGoggles / LambdaInjector / MemoryAnchor / DilemmaTether
├── gametest/    # 常設 GameTest（jar には入れない）
├── registry/    # DeferredRegister 登録類
└── client/      # FluctlightVisionRenderer / FluctlightHudOverlay / Keybinds
src/test/java/com/fluctlight/mc/core/
├── DyadPolicyTest.java
├── FluctlightMathTest.java
├── IntentScoreTest.java
├── MindPolicyTest.java
└── TacticalMindTest.java
```

## ビルド・実行

```powershell
# 単体テスト & JARビルド
.\gradlew.bat test build --no-daemon

# 実ワールドでの自動検証（GameTest）
.\gradlew.bat runGameTestServer --no-daemon

# 開発用クライアント起動
.\gradlew.bat runClient
```

## 現在の議論テーマ（v0.3 → v1.0 構想）

実機テストで見えた課題：
> 「数理モデルや実験装置は面白いが、個々の Mob の **性格（Personality）** と **知能（Intelligence）** の作り込みがまだ薄く、“生きた心を持つ存在”としての直感的な面白さ・サバイバル中毒性を飛躍させたい。」

現在、複数モデルで大規模アップデートのグランドデザインを検討中です。

## ライセンス

MIT
