# Project: Fluctlight v0.5 — 次世代知能＆創発戦術グランドデザイン（Carbon High 提案）
## 「ただ殴り合うモブ」から「射線を空け、挟み撃ちし、裏切り騎手を振り落とし、洗脳を目撃して派閥割れする知性体」へ

> **提案モデル**：Carbon High（チーフ・ゲームデザイナー兼アーキテクト）  
> **監査基準**：`main`（`03749e6` — v0.4 `core/mind` + `ai/body` 実装コード一式）および `AGENTS.md` 7大不変条件  
> **設計思想**：ユーザーの実機評価**「原型がない（笑）それはそれで非常にいい」「次はさらに賢くしていく」**を最大限に加速させる。サバイバルの自然な生態系でも、`λ-インジェクター` による洗脳・同士討ちカオスでも、画面を見た瞬間に**「うわ、こいつ今考えて動いたぞ！！」**と声が出る戦術知能・社会知能・合体知能を、**ゼロAPI・20 TPS予算内（視線24/t・経路2/t）**で実装する。

---

## 0. 実機で発覚した2大不具合の「1行単位」原因特定（コード監査結果）

v0.5 の知能拡張に入る前に、実機テストで見つかった2つの不具合の正確な原因を現行コード（`03749e6`）から特定した。どちらも偶然ではなく **v0.4 の構造的なロック** によって100%再現するバグである。

### 0.1 なぜ「スケルトンが他Mobと敵対した際に矢を1本も撃たなかった」のか？
原因は3重のロックにある：
1. **`Enemy` が `Cortex` 対象外で旧 `FluctlightOverrideGoal` に落ちる**：[BodyTraits.java:53-59](../../src/main/java/com/fluctlight/mc/ai/body/BodyTraits.java#L53-L59) の `!(mob instanceof Enemy)` により、スケルトンは `FluctlightOverrideGoal`（priority 0）で制御される。
2. **Priority-0 の `Flag.MOVE / Flag.LOOK` がバニラの弓射撃 Goal を完全窒息させている**：
   - バニラの `AbstractSkeleton` は弓装備時、`RangedBowAttackGoal`（priority 4, **`Flag.MOVE` + `Flag.LOOK`**）を使って「弓を引き絞る（`startUsingItem`）→ 左右ストレイフ → 矢を発射（`performRangedAttack`）」を行う。
   - ところが [FluctlightOverrideGoal.java:42](../../src/main/java/com/fluctlight/mc/ai/FluctlightOverrideGoal.java#L42) が **priority 0 で `Flag.MOVE, Flag.LOOK, Flag.TARGET` を独占**してしまうため、`STALK_AND_BETRAY` や `PROTECT_ALLY` が発火した瞬間に **`RangedBowAttackGoal` が強制 `stop()`（弓を下ろす）され、1 tick も実行されなくなる**！
   - 代わりに [FluctlightOverrideGoal.java:192-196, 212-225](../../src/main/java/com/fluctlight/mc/ai/FluctlightOverrideGoal.java#L212-L225) がスケルトンを**距離 `1.0m` のゼロ距離まで突撃させて `body.strike()`（弓を持ったまま素手で2ダメージ殴る！）**を実行してしまっている（さらに距離 `5〜7m` かつ相手が元気な間は `engage` すら呼ばれず棒立ちになる）。
   - ※同じ理由で **ピリジャー（クロスボウ）・ウィッチ（ポーション）・ドラウンド（トライデント）・ブレイズ・スノーゴーレム・ラマ** も Fluctlight 介入時に遠距離攻撃を封殺されている（[BodyController.java:436](../../src/main/java/com/fluctlight/mc/ai/body/BodyController.java#L436) も近接 `strike` しか持たないため）。
3. **バニラ `targetSelector` によるターゲット上書き**：スケルトンの `targetSelector` に残っている `NearestAttackableTargetGoal(Player)` が、近くにサバイバルプレイヤーがいると `mob.setTarget()` をプレイヤーへ引き戻してしまう。

### 0.2 なぜ「スパイダージョッキー等の合体（騎乗）Mob」に一切の挙動変化がなかったのか？
犯人は [CortexSenses.java:149](../../src/main/java/com/fluctlight/mc/ai/body/CortexSenses.java#L149) と [MindPercept.java:80-89](../../src/main/java/com/fluctlight/mc/core/mind/MindPercept.java#L80-L89) のたった2箇所である：
```java
// CortexSenses.java:149
in.riding = mob.isPassenger() || mob.isVehicle();

// MindPercept.java:80-89
public boolean heldByOwner() { return orderedToSit || leashed || riding; }
public boolean mustYield()   { return inBodilyDanger() || heldByOwner() || inLove || vanillaDuty; }
```
- 本来「プレイヤーが乗っている馬や、ボート・トロッコに乗せられたMob」を保護するつもりで書かれた `mob.isPassenger() || mob.isVehicle()` が、**騎手であるスケルトン（`isPassenger() == true`）と、乗られているクモ（`isVehicle() == true`）の双方で常時 `true`** になっている！
- そして [FluctlightOverrideGoal.java:60](../../src/main/java/com/fluctlight/mc/ai/FluctlightOverrideGoal.java#L60)（および `Cortex.java:368`）が冒頭で `cortex.mustYieldBody(...)` を呼ぶため、**スパイダージョッキー・チキンジョッキー・スケルトンホースマン・ラヴェジャー騎兵は、上下の2体とも100%永久に Fluctlight の全AIから除外（即 `return false`）されていた**のである。
- 加えて、クモの `WallClimberNavigation` は `BodyTraits.java:58` の `getClass() == GroundPathNavigation.class`（サブクラス不一致）でも弾かれており、かつ騎乗中のスケルトンは `onGround() == false` のため [BodyController.java:196](../../src/main/java/com/fluctlight/mc/ai/body/BodyController.java#L196) で自力経路を引けない（足はクモ、目と弓はスケルトンという身体分離が必要）。

---

## 1. 「さらに賢くする」知能の進化設計（見ていて「こいつ賢っ！！」と唸る4大戦術・認知）

現行 v0.4 の戦闘やトラブル対応は「敵に向かって一直線に歩いて殴る／直線で逃げる」という1対1のバンパーカーに留まっている。v0.5 では純Javaの `core/mind/` に **空間戦術・因果学習・社会的目撃** を追加し、**字幕なしで「頭を使っている」ことが一目でわかる4つの知能**を実装する。

```mermaid
flowchart LR
    P["知覚 (Sighting + 射線 + 仲間位置 + 4枠場所記憶)"] --> T1["① 戦術ポジショニング知能<br>(誤射回避ステップ / 背後への挟み撃ち / 射線遮蔽退避)"]
    P --> T2["② 強者への救援要請走<br>(弱い個体が強い味方の背中へ逃げ込みタゲ渡し)"]
    P --> T3["③ 空間危険学習 & 装置停止<br>(ビーコン/溶岩の記憶迂回・敵の突き落とし・装置OFF打撃)"]
    P --> T4["④ 洗脳の目撃と警報伝播<br>(インジェクター使用を見られると警戒伝播・阻止突撃)"]
```

### 1.1 ① 戦術ポジショニング知能（誤射回避・挟み撃ち・遮蔽物退避）
1. **味方への誤射回避ステップ（Friendly-Fire Avoidance Sidestep）**：
   - 遠距離Mob（味方になったスケルトンやピリジャー等）が敵を狙う際、射線上の幅 `1.4m` コリドー内に大切な味方（$\lambda > 0.25$ のプレイヤーや仲間Mob）が入っているかを純Java幾何（線分と点の距離二乗 `< 1.96`）で判定する。
   - **射線に味方が被っている間は引き絞りを中断（誤射ゼロ！）し、横方向（法線ベクトル `±3.5m`）へサッと蟹歩きして射線がクリアになった瞬間に矢を放つ**。これを見た瞬間、誰もが「今のスケルトン、俺に当たらないように横に動いてから撃ったぞ！？」と驚く。
2. **群れの挟み撃ち（Pincer Flanking）**：
   - 近接Mob（狼・クモ・ゾンビ等）が味方と共闘して同じ敵を殴るとき、1列に並んで渋滞しない。既に味方が敵に対してベクトル $\vec{u}$ 側から交戦中なら、2体目以降は **`敵座標 - 2.0 * u`（敵の真後ろ・死角）** を目標点に選び、左右から回り込んで挟み撃ちにする。
3. **遠距離攻撃に対する「遮蔽物・ジグザグ退避」**：
   - 矢などの飛び道具で被弾して逃走（`RETREAT`）する際、射手から真っ直ぐ背を向けて走るのではなく、`±55°` の斜め退避および近傍の壁・ブロック陰（射線が切れる方向）を優先して選ぶ。

### 1.2 ②「兄貴の後ろへ逃げ込む！」強者への救援要請走（Run-To-Protector）
- 現行 [MindPolicy.java:337](../../src/main/java/com/fluctlight/mc/core/mind/MindPolicy.java#L337) では「テイムペットが飼い主の後ろに隠れる」処理しかない。これを**全種族・全関係（$\lambda_{i \to \text{ally}} \ge 0.35$）に一般化**する！
- 臆病な羊・村人・負傷した小動物が攻撃されたとき、近くに頼れる強い味方（洗脳で仲間にしたクリーパー、アイアンゴーレム、スケルトン、狼など）がいれば、闇雲に荒野へ逃げるのではなく**その強い味方の「背中側 2.5m」へ全力で駆け込み、鳴き声で `onWardHurt`（救援トリガ）を渡す**！
- 駆け込まれた護衛クリーパーやゴーレムが一歩前へ出て追跡者を吹き飛ばす「連携ドラマ」が全種族間で自然発生する。

### 1.3 ③ 4枠・空間因果メモリと「危険地帯からの避難／敵の突き落とし／装置OFF打撃」
`MindMemory`（または `FluctlightState`）に固定長64バイトの **`PlaceMemory`（4枠：座標・危険/安心スコア・有効期限）** を持たせる。
- **同じ罠・危険源に居座らない**：`Deprivation Beacon`・`Anomaly Prism` ショック・溶岩・焚き火で苦痛急増（$\Delta x > 0.25$）を経験した座標を「危険ゾーン」として記憶する。檻に閉じ込められていない限り、愚かに棒立ちせず**危険半径の外へ自律避難**し、移動時もそこを避ける。
- **環境を利用した突き飛ばし（Hazard Shove）**：豪胆（`boldness > 0.65`）な個体が記憶済みの危険ゾーン（崖・溶岩・稼働中ビーコン）の近くで敵と戦うとき、敵を危険ゾーン側へ押し込む向きに回り込んでノックバック攻撃を行う。
- **装置への非破壊カウンター（Device Shutoff）**：大切な仲間が檻などで `Deprivation Beacon` 圏内から逃げられず苦しんでいるとき、豪胆な護衛個体（ゴーレム・豪胆狼・ラヴェジャー等）は原因ブロックであるビーコンへ突進し、**ブロックを壊さずに体当たりで出力 `POWER_LEVEL` を `0 (OFF)` に叩き落とす**（金属打撃音＋火花パーティクル、`AGENTS.md` 非破壊規約100%準拠）。

### 1.4 ④「洗脳の目撃」と非言語アラーム伝播（Witnessing the Brainwasher）
- これまでプレイヤーは群衆のど真ん中で `λ-インジェクター` を連打しても誰にも怪しまれなかった。
- v0.5 では、プレイヤーが Mob A に `λ-インジェクター`（またはトラウマ移植・ジレンマ接続）を使った瞬間、**半径 `12m` 以内で視線が通っている（`Sight.VISIBLE`）目撃者 $O$ のうち、A に好意（$\lambda_{O \to A} > 0.25$）を持つ個体が「仲間が何か怪しいメスを刺された！」と目撃する**。
  - **臆病な目撃者**：ビクッと後ずさりし、近くの別の仲間へ駆け寄って「仲間 ↔ プレイヤー」を交互に見る**警報リレー（負のクレジット `-0.30` と警戒位置を1ホップ伝播）**を行う。
  - **豪胆な護衛者（ゴーレム・群れのボス狼・武装モンスター）**：インジェクターを握るプレイヤーを敵性干渉者と認識（`directCredit -= 0.55`）して威嚇・阻止に動く！
  - **結果**：**「壁の裏や暗闇に1体だけ誘い出してこっそり洗脳し、何食わぬ顔で群れに戻して内側から崩壊させる」というスパイ映画さながらのステルス洗脳プレイ**が生まれる！

---

## 2. 敵対Mob・遠距離Mob・合体（騎乗）Mobの根本解決設計

### 2.1 種族固有の武器・能力を100%活かす `CombatStyle` 委譲アーキテクチャ
すべてのMobを無理やり近接素手パンチ（`strike`）させるのをやめ、`ai/body/` に **`CombatActuator`** を設けて種族本来の攻撃モーターを100%解放する。

| 戦闘スタイル | 判定条件（自動検出・ハードコード最小） | Fluctlight の制御方法（移動と武器の役割分担） |
| :--- | :--- | :--- |
| **`RANGED_BOW_OR_CAST`**<br>*(スケルトン系・ピリジャー・ウィッチ・ドラウンド・ブレイズ・スノーゴーレム・ラマ)* | `mob instanceof RangedAttackMob`（かつスケルトン系は手持ちが `BowItem` / `CrossbowItem`、素手や剣持ちウィザースケルトンは `MELEE` へ自動分岐！） | 1. `mob.setTarget(foe)` をロックし、`LivingChangeTargetEvent` でバニラ索敵（対プレイヤー等）による勝手なタゲ変更をブロックする。<br>2. **間合い外（`>15m`）、近すぎ（`<4.5m` 引き撃ち退避中）、または味方が射線上にいる（誤射回避ステップ中）ときだけ** Fluctlight が `MOVE/LOOK` を握って最適射撃位置（`8.5〜14m`）へ移動し `stopUsingItem()` で誤射を止める。<br>3. **射線が通り間合いに入った瞬間、Fluctlight は `MOVE/LOOK` フラグを手放し、バニラ自身の `RangedBowAttackGoal` / `RangedCrossbowAttackGoal` / `RangedAttackGoal` に弓引き絞り・ストレイフ・矢/ポーション発射を100%実行させる！** |
| **`EXPLOSIVE`**<br>*(クリーパー)* | `mob instanceof Creeper` | 既存の神挙動を維持・強化（味方が半径 `4.5m` 以内にいる間は `setSwellDir(-1)` で自爆を寸止めして体当たりで敵を押し出し、味方が安全圏に離れた瞬間に `setSwellDir(1)` 献身自爆）。 |
| **`BRAIN_ATTACKER`**<br>*(ピグリン・ホグリン・ウォーデン・ブリーズ等)* | `BodyController#usesAttackMemory()` | `MemoryModuleType.ATTACK_TARGET` に `foe` を注入し、クロスボウ射撃・突き上げ・ソニックブーム等の Brain 固有攻撃スキルをそのまま発火させる。 |
| **`MELEE_TACTICAL`**<br>*(狼・クモ・ゾンビ・ウィザースケルトン・ゴーレム・動物等)* | 上記以外 | `BodyController` の経路予算下で**挟み撃ち（死角回り込み）**と `safeAttack`（リーチ＋視線確認済み）を実行。クモは距離 `4〜8m` で跳躍、ゴーレムは打ち上げ攻撃をそのまま活かす。 |

### 2.2 合体（騎乗）Mobの完全覚醒：`MountDyadController`（共感騎兵・不仲・振り落とし・現地合体）
1. **`CortexSenses` の騎乗ロック解除**：
   - `in.riding` を `isLockedByPlayerOrInanimateVehicle(mob)` に変更する。**プレイヤーが操縦している場合（`getControllingPassenger() instanceof Player`）またはボート・トロッコ等の非生物に乗っている場合のみ `true`** とし、**Mob同士の騎乗（スパイダージョッキー・チキンジョッキー・スケルトンホースマン・ラヴェジャー騎兵）は Fluctlight AI をフル稼働**させる。
   - 同時に `BodyTraits.supports` の `getNavigation().getClass() == GroundPathNavigation.class` を `instanceof GroundPathNavigation`（または `WallClimberNavigation` 許容）へ緩め、クモの壁登り機動も殺さない。
2. **「足は騎乗物（Mount）、目と弓は騎手（Rider）」の二心一体制御**：
   - ジョッキー自然スポーン時は初期結合 $\lambda_{\text{mount} \leftrightarrow \text{rider}} = +0.55$（相棒状態）で結ぶ。
   - **連携騎兵モード（双方の $\lambda > -0.10$）**：
     - 騎手（スケルトン）は `RANGED_BOW_OR_CAST` としてターゲット選定と弓射撃に専念し、そのターゲット情報をクモと共有する。
     - 乗られているクモは**「背中に弓兵を乗せていること」を認識し、いきなり敵へゼロ距離突撃せず、距離 `7〜11m` を保って旋回・壁登りする『移動砲台（騎馬弓兵）ムーブ』**を行う！ 敵が `4.0m` 以内に詰めてきた時だけクモも跳躍噛みつきで迎撃する。
   - **忠義の離脱**：背中の騎手が瀕死（HP `< 30%`）になると、騎手を想うクモ（$\lambda > 0.40$）は壁を登るか後退して騎手を射線外へ逃がす！
3. **不仲・誤射からの「振り落とし内紛（Buck-Off Mutiny）」**：
   - 戦闘中にスケルトンの矢が誤ってクモの後頭部に当たった場合（またはプレイヤーがクモかスケルトンの片方だけに `λ-インジェクター` を撃った場合！）：
   - **路線対立の綱引き**：騎手だけプレイヤーの味方（$\lambda > +0.5$）になりクモが敵のままのとき、スケルトンは上から別モンスターを射撃してプレイヤーを援護しつつ、クモがプレイヤーに噛みつこうとすると引き剥がそうとする奇妙なねじれが起きる。
   - **限界突破の振り落とし（`BUCK_OFF`）**：$\lambda_{\text{mount} \to \text{rider}} \le -0.25$ に転落した瞬間、クモ（や馬・ラヴェジャー）が怒りの嘶き/威嚇音と共に **`rider.stopRiding()` で背中のスケルトンを空中に跳ね飛ばして振り落とし（上向きインパルス `+0.42`）**、落ちた元・相棒に襲いかかる！ 振り落とされたスケルトンも起き上がって元愛馬に矢を連射する壮絶な仲間割れが始まる！
4. **現地での「創発ジョッキー合体（Emergent Cavalry Mounting）」**：
   - 未騎乗の軽量射手/戦士（スケルトン系・子供ゾンビ等）と、未騎乗の四足/多足Mob（クモ・洞窟グモ・野生/離別済みの狼・スケルトンホース・ホグリン）が、**互いへの高い共感（双方向 $\lambda \ge +0.65$）を持ち、同じ敵と交戦中に `4.0m` 以内に接近したとき、`startRiding` で背中に飛び乗り「即席ジョッキー」に合体**する！
   - プレイヤーが `λ-インジェクター (EMPATHY)` でスケルトンと狼を仲良くさせると、戦場で**「狼に跨って疾走しながら敵を射抜くスケルトン騎兵」**が誕生する。「原型がない（笑）」の極致であり、動画映えは計り知れない。

---

## 3. 「洗脳カオス」と「自然生態系」をどちらも10倍面白くする社会ダイナミクス

1. **群れのリーダー（Local Alpha）創発と「ボス洗脳 vs 派閥クーデター」**：
   - 同種または正の $\lambda$ で結ばれた小集団の中で、`leadership = 0.45 * boldness + 0.35 * willTrait + 0.20 * hpRatio` が最大の個体が自然に **リーダー（Alpha）** として振る舞う。
   - 平時は群れがリーダーの移動・警戒対象に追従し、リーダーが攻撃目標を定めると群れ全体が一斉に挟み撃ち（Focus-Fire）を仕掛ける。
   - **洗脳カオスの神展開**：リーダー1体にだけ `λ-インジェクター` を撃つと、最初はその威光に釣られて群れ全体がリーダーの新しい標的に従い始める。しかし**洗脳されたリーダーが群れ内の「みんなから愛されている仲間（子動物など）」を攻撃した瞬間、$\lambda_{\text{member} \to \text{victim}} > \lambda_{\text{member} \to \text{leader}}$ のメンバーが一斉に反旗を翻し、群れが「親衛隊 vs 反乱軍」の二派閥に割れて全面戦争になる**！
2. **強い意志（`willTrait`）を持つ個体の「洗脳への抵抗（Mental Resistance & Shake-Off）」**：
   - `willTrait > 0.80` や聖痕（`stigmaLevel > 0`）を持つ高潔な個体（アイアンゴーレムや歴戦の相棒狼など）に `λ-インジェクター (MALICE)` を撃ったとき、ただ無抵抗に従うのではなく、**頭を激しく振って苦悶のパーティクルを出し、通常の3倍速で元の `baselineLambda`（大切な仲間への記憶）へ自力で引き戻そうと抗う**！
   - 敵として洗脳されたはずの元・相棒が、あなたに剣を振り下ろす寸前で `RESCUE_HESITATE`（震えて立ち止まる）を起こし、洗脳を自力で振り切って逆に隣の敵へ斬りかかる——少年漫画のような激アツ展開が数理モデルから自然に立ち上がる。

---

## 4. 現行 `v0.4` (`core/mind` + `ai/body`) への安全な統合構造（`AGENTS.md` 完全準拠）

既存の美しい二層分離（純Javaの `core/mind` と、Minecraft身体制御の `ai/body`）を一切崩さず、最小の差分とゼロ負荷増で統合する。

```text
com.fluctlight.mc
├── core/mind/                  [純Java・Minecraft import ゼロ厳守 / JUnit 100%検証]
│   ├── TacticalMind.java       (新規: 誤射コリドー判定・挟み撃ち座標・強者背後退避点・遮蔽退避角・Alpha選出)
│   ├── PlaceMemory.java        (新規: 4枠固定プリミティブ配列の危険/安心ゾーン記憶・回避ベクトル)
│   ├── DyadPolicy.java         (新規: 騎手×騎乗物の連携間合い・BUCK_OFF閾値・合体条件の純Java判定)
│   └── MindPolicy.java         (拡張: Run-To-Protector 一般化・PlaceMemory回避統合)
└── ai/
    ├── body/
    │   ├── CombatActuator.java (新規: RANGED射撃Goal委譲＆誤射時一時停止・EXPLOSIVE・BRAIN・MELEE振り分け)
    │   ├── MountDyadHooks.java (新規: ジョッキー上下連携・移動砲台間合い・振り落とし物理・創発合体)
    │   ├── CortexSenses.java   (修正: isLockedByPlayerOrInanimateVehicle でジョッキー解禁)
    │   └── BodyTraits.java     (修正: WallClimberNavigation 許容・Ranged能力検出)
    └── social/
        └── SocialWitnessHooks.java (新規: インジェクター目撃検知・1ホップ警報リレー・ビーコン非破壊OFF打撃)
```

### 20 TPS 予算と7大不変条件の遵守証明
- **経路探索 `<= 2件/tick` 厳守**：遠距離Mobが射撃モード（バニラ `RangedBowAttackGoal` 委譲）に入ると、バニラの弓ストレイフは `MoveControl#strafe`（A* 経路探索を使わない $O(1)$ ベクトル移動）で動くため、**実は現行の近接突撃より経路探索コストが下がる**！ 誤射回避の横 `3.5m` ステップも `PathLane.URGENT` / 短距離 `MoveControl` で処理する。
- **視線照会 `<= 24本/tick` 厳守**：誤射判定は既に観測済みの `candidateBuffer`（最大8体）の座標に対する純粋な内積・線分距離計算（レイキャスト0本）で完結する。インジェクター目撃判定は「プレイヤーがクリックしたその1 tickのみ」近傍候補に予算内 `hasLineOfSightBudgeted` を呼ぶため常時負荷はゼロ。
- **`tickCount % N` ゼロ・`safeAttack` 徹底・ブロック破壊ゼロ・クライアント分離・Reward Hacking 防止（`forceSetLambda`）**：`AGENTS.md` の全7項目を100%満たす。

---

## 5. Claude Opus 5.6（High・サブエージェント許可）向け：v0.5 最優先スコープ＆検証基準

Claude Opus 5.6 がサブエージェントを並列活用（例：Subagent-A = `core/mind` 純Java戦術数理＋JUnit、Subagent-B = `CombatActuator` 遠距離＆ジョッキー `MountDyadHooks`、Subagent-C = `SocialWitnessHooks` 目撃・派閥・危険ゾーン対処）して **1スプリントで確実に完走** できるスコープと合格基準を以下に定める。

### 5.1 v0.5 必須実装スコープ（優先度順）
1. **【最優先 P0】遠距離・特殊攻撃Mobの完全射撃対応＋味方誤射回避ステップ**（`CombatActuator` + `TacticalMind#isAllyInLineOfFire` + `LivingChangeTargetEvent` タゲ保護）
2. **【最優先 P0】騎乗（合体）Mobロック解除＋連携騎馬戦術＋不仲振り落とし（`BUCK_OFF`）＋高共感ペアの創発合体**（`CortexSenses` 修正 + `MountDyadHooks` + `DyadPolicy`）
3. **【高優先 P1】群れ戦術（近接の背後挟み撃ち＋弱者の強者背後への逃げ込みタゲ渡し＋リーダー追従/派閥分裂）**（`TacticalMind` + `MindPolicy`）
4. **【高優先 P1】洗脳（インジェクター）の目撃・警報リレー ＆ 4枠危険ゾーン記憶（ビーコン自律避難＋豪胆護衛による非破壊OFF打撃）**（`PlaceMemory` + `SocialWitnessHooks`）

*(※遅延時の縮退ライン：「創発ジョッキーの現地新規合体」と「洗脳への高will抵抗演出」は P0・P1 が全通しした後に有効化し、まずは既存のスパイダージョッキー連携/振り落としとスケルトン弓射撃を100%完璧に仕上げる。)*

### 5.2 必須検証基準（自動テスト ＋ 実機6大シナリオ）
1. **ビルド＆純Java JUnit 5 全通過（`.\gradlew.bat test build --no-daemon`）**：
   - `TacticalMindTest`：①射線コリドー内に味方がいるとき `shouldHoldFireAndSidestep == true` かつ左右回避先が返ること、②先行味方がいるとき2体目の目標座標が敵の背面半球に出ること、③負傷した弱者が近傍の $\lambda \ge 0.35$ 護衛者の背後座標を選ぶこと。
   - `DyadPolicyTest`：①騎手が弓持ちかつ共感正のとき騎乗物が `7〜11m` 間合いを選ぶこと、②誤射やインジェクターで $\lambda_{\text{mount} \to \text{rider}} \le -0.25$ になったとき `BUCK_OFF` が発火すること。
   - `PlaceMemoryTest`：4枠の登録・期限切れ・危険座標からの退避ベクトル算出・NaN安全性。
2. **静的規約チェック**：`core/**` の `net.minecraft.*` import 0件、非クライアントの `net.minecraft.client.*` import 0件、`tickCount %` 0件、生 `doHurtTarget` 0件。
3. **実機確認 6シナリオ**：
   - **① スケルトン同士討ち＆護衛射撃**：スケルトンにゾンビへの `MALICE`（またはプレイヤーへの `EMPATHY`）を注入 → 実際に弓を引き絞って矢を連射し、味方が射線に入ると横に動いて誤射を避ける。
   - **② スパイダージョッキー連携＆振り落とし**：ジョッキーに `EMPATHY` 注入で騎馬弓兵として護衛旋回し、クモ→スケルトンを `MALICE` 化（または誤射蓄積）するとスケルトンを空中に振り落として決闘を始める。
   - **③ 強者への逃げ込み**：クリーパーと仲良くさせた羊を殴ると、羊がクリーパーの後ろへ逃げ込み、クリーパーが前に出て追跡者を排除する。
   - **④ 洗脳の目撃**：仲間の目の前でインジェクターを使うと目撃者が怯えて警報伝播／護衛が怒り、壁裏でこっそり撃てばバレない。
   - **⑤ ボス洗脳と派閥割れ**：群れのリーダーを洗脳すると群れが追従するが、愛される仲間を襲わせた瞬間に群れが二派に割れてクーデターが起きる。
   - **⑥ 危険学習とビーコン停止**：拘束のないMobは欠乏ビーコン圏外へ自ら避難し、逃げられない仲間がいるとゴーレム等がビーコンを叩いて `OFF(0)` に止める。
