# Project: Fluctlight — v0.2 拡張設計仕様書（Viral UX・精神干渉・固有創発・並列実装分割）

> **対象環境**：Minecraft Java Edition `1.21.1` / NeoForge `21.1.176` / Java `21`  
> **対象リポジトリ**：`C:\Users\DRAGON\.gemini\antigravity\scratch\fluctlight-mc`  
> **前提ベースライン**：[fluctlight_mod_spec.md](file:///C:/Users/DRAGON/.gemini/antigravity/brain/d48f7496-dc19-4e49-83cf-ed5bafd7b05f/fluctlight_mod_spec.md)（MVP実装・実機稼働済み）  
> **v0.2 コア目標**：「初見の視聴者が**開始3秒で状況を理解**でき、15〜45秒の実験ショート動画（YouTube Shorts / TikTok / X）を無限に量産できる状態」へ引き上げる。既存の数理コア（一手固定報酬・三因子学習・Top-$K=8$ ゼロボクシング）は一切壊さない。

---

## 0. 現行コード監査から導出した設計方針

現行MVPコードを全件精査した結果、以下の強みとギャップが確認された。

1. **数理コアに必要データは既に揃っている**：[FluctlightState.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/FluctlightState.java#L20-L35) には既に `crisisAcc` ($A_i$)、`rewriteThreshold` ($\tau_i$)、`integrity` ($W_i$)、`targetUuidMost/Least` が `public` フィールドとして存在するが、[FluctlightSyncPayload.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/network/FluctlightSyncPayload.java#L16-L25) がこれらをクライアントへ送っていない。**S2Cペイロードに16バイト追加するだけ**で、コアを汚さず「破断寸前ゲージ `A/τ`」「結晶化確率」「今の行動理由（誰を護衛／誰を狙っているか）」を完全可視化できる。
2. **破断/結晶化の瞬間が「誰に対するものか」クライアントに届いていない**：[RewriteEffectPayload.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/network/RewriteEffectPayload.java#L11-L21) に `targetEntityId`（4バイト）を追加することで、**「糸が目の前で弾け飛ぶ3D演出」** と **「Wolf が Steve への思いやりを捨てた (`λ +0.82 → -0.68`)」** という決定的な瞬間テロップが成立する。
3. **優先度0の `FluctlightOverrideGoal` と `MobBrainMixin` が全Mobを制御済み**：[FluctlightOverrideGoal.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/ai/FluctlightOverrideGoal.java#L22-L67)（priority 0）がバニラの `SwellGoal`（クリーパー）や `SitWhenOrderedToGoal`（狼）より上位にあるため、バニラAIと競合せず固有の創発アクション（自爆寸止め・お座り拒否・ドア工作・空間転移救助）をクリーンに注入できる。

---

## 1. UX・直感性の劇的改善（初見3秒理解の演出・HUD）

動画視聴者・初見プレイヤーが説明書なしで「今このMobが何を感じ、誰を思い、なぜ裏切ったか」を3秒で直感理解できる4層UXを導入する。

```mermaid
flowchart TD
    S["FluctlightServerHandler (10-20 tick)"] -->|"FluctlightSyncPayload (+A, τ, W, intentTargetId)"| C["FluctlightClientState"]
    S -->|"RewriteEffectPayload (+targetEntityId)"| VFX["3D断絶エフェクト + 画面上部シネマティックバナー + チャット年表"]
    C --> Ray["クロスヘア注視レイキャスト (20m)"]
    Ray --> HUD["FluctlightHudOverlay (詳細ミニHUD: 行動理由・苦痛x・限界ゲージA/τ・結晶化率)"]
    C --> Legend["Vision起動時の3色ミニ凡例ピル (左上1行)"]
```

### 1.1 クロスヘア注視時の詳細ミニHUD（`FluctlightHudOverlay`）
- **表示条件**：`Fluctlight Vision` がON、**または** プレイヤーがメインハンド／オフハンドに `fluctlight` 名前空間のアイテム（ゴーグル、インジェクター、記憶アンカー等）を保持している状態で、距離 `20.0 m` 以内の `Mob` をクロスヘアで捉えたとき表示（通常サバイバル建築時は邪魔にならない）。
- **レイアウト**（クロスヘア右横 `cx + 14, cy - 24`、半透明ダークガラス背景 `0xC00B0F19`＋性格カラーの左アクセントライン `2px`）：
  1. **ヘッダー行**：`<Mob表示名>` ＋ 性格バッジ（例：`[ALICE ★Lv.1 PRESERVED]` / `[LATENT]` / `[MALICE ⚡×2]`）
  2. **今の行動理由（自然言語1行）**：`commandId` と `intentTargetId`（クライアント側 `level.getEntity(intentTargetId)` の名前）から即時生成：
     - `PROTECT_ALLY`：`🛡 <Target>を護衛中（相手の苦痛に共鳴）` / `🛡 Protecting <Target>`
     - `STALK_AND_BETRAY`：`🗡 <Target>の隙を伺い中（弱体化待ち）` / `🗡 Stalking <Target> (Waiting for weakness)`
     - `FLEE`：`⚠ 限界苦痛によりパニック逃走中` / `⚠ Panicking from pain`
     - `SHARE_OR_APPROACH`：`✦ <Target>に寄り添い中` / `✦ Staying close to <Target>`
     - `INVESTIGATE_CURIOSITY`：`◈ 異常現象を観測中（好奇心スパイク）` / `◈ Investigating anomaly`
     - `VANILLA_DEFAULT`：性格が `LATENT_QUINELLA` の場合のみ **`• 親愛を擬態中（危機で見捨てる）`** と警告表示し、それ以外は `• 通常本能（穏やか）`。
  3. **2本立てマイクロゲージ**：
     - **苦痛・欠乏 `x`**：プログレスバー（シアン → 黄 → 赤）＋ パーセント（`Pain 64%`）
     - **精神限界 `A / τ`（Crisis Gauge）**：`A / rewriteThreshold` の比率バー。**75%を超えると赤く明滅**し、`A/τ >= 30%` のときは現在の分岐オッズ **`(結晶化 38% / 破断 62%)`** をリアルタイム試算表示する（視聴者が「あと少しで心が折れるか覚醒するか！」を固唾を飲んで見守れる）。
  4. **最強結合ターゲット行**：
     - `♥ Bond -> Steve (λ +0.84)`（シアン/金）または `✖ Hatred -> Sheep (λ -0.76)`（黒赤）または `∅ 孤立 (λ ≈ 0)`（灰）。

### 1.2 Vision ON時の「3秒理解」ミニ凡例バー
- `Fluctlight Vision` 起動中、画面左上（`x = 8, y = 8`）に1行のコンパクト凡例ピルを描画：
  - EN: `[V] VISION  |  ━ Cyan: Empathy (+λ)   ⚡ Red: Malice (-λ)   ◆ Core: Pain   ★ Stigma`
  - JA: `[V] 魂視界  |  ━ 水色: 思いやり(+λ)   ⚡ 赤黒: 殺意(-λ)   ◆ 胸核: 苦痛   ★ 聖痕`

### 1.3 破断（FRACTURE）／結晶化（CRYSTALLIZE）の劇的演出
> [!IMPORTANT]
> **Vision OFF時でも半径32m以内で破断/結晶化の瞬間エフェクトを描画する**。これによりゴーグル未装着の自然なゲーム画面でも、決定的瞬間がカメラに確実に映る。

1. **3D 糸断絶／聖痕共鳴エフェクト（持続 30 ticks = 1.5秒）**：
   - `RewriteEffectPayload` に `int targetEntityId` を追加。
   - **FRACTURE**：Mob胸コアと `targetEntityId` を結んでいたシアン光糸が中央から**真っ二つに弾け飛び、赤黒い稲妻状に縮退**するアニメーション＋胸元から二重の赤黒衝撃波リングが拡散。サウンドに低音心拍停止音（`SoundEvents.WARDEN_HEARTBEAT` pitch `0.5f` + `GLASS_BREAK`）を重ねる。
   - **CRYSTALLIZE**：Mobと対象の間に**黄金の二重螺旋ビーム**が走り、頭上に聖痕リング（★段階数に応じた1〜3重リング）が昇華する。サウンドに `AMETHYST_BLOCK_CHIME` + `TOTEM_USE`（音量控えめ `0.45f`, pitch `1.4f`）。
2. **画面上部シネマティック・トーストバナー（持続 70 ticks = 3.5秒）**：
   - 画面上部中央（ボスバー下 `y = 28`）にスライドインする劇的テロップ：
     - 破断時（赤黒枠）：`⚡ FRACTURED — <Mob> が <Target> への思いやりを捨てた (λ +0.85 → -0.70)`
     - 結晶化時（黄金枠）：`✦ CRYSTALLIZED [★PRESERVED] — <Mob> が苦痛に耐え <Target> への絆を貫いた (λ +0.75 → +1.00)`
3. **チャット観測ログ出力（半径32m以内のプレイヤー）**：
   - 後から見返せるよう、色付き1行ログをチャット欄に出力：
     - `[Fluctlight] ⚡ Wolf fractured bond with Steve (λ +0.82 → -0.68)`

### 1.4 全アイテムの直感ツールチップ（`appendHoverText`）
MC 1.21.1 の `Item#appendHoverText(ItemStack, TooltipContext, List<Component>, TooltipFlag)` を全アイテム・ブロックに実装する。
- **1行目**：役割の一言要約（水色/金色）
- **2〜3行目**：操作ガイド（`[右クリック]` / `[Shift+右クリック]`）
- **動的状態行**（`Memory Anchor` など）：現在刻印されている記憶（`[刻印済: Wolf の破断トラウマ | vs Steve (λ -0.72)]`）をツールチップ上に即時表示。

---

## 2. 精神干渉の拡張（新ギミック3種 — `fluctlight-lab` 理論準拠）

動画企画の「実験装置」として機能し、かつ **一手固定報酬（Reward Hacking 防止規約）** を厳守する3種を追加する。

| ギミック名 | 種別 / ID | 対応する `fluctlight-lab` 理論 | ショート動画の実験フック例 |
| :--- | :--- | :--- | :--- |
| **`Memory Anchor`**（記憶アンカー） | Item (`memory_anchor`) | 履歴依存性・反実仮想トラウマ/聖痕の継承 | *「飼い主に裏切られた狼の記憶を、温厚な羊10匹に移植した結果」* |
| **`Anomaly Prism`**（アノマリー・プリズム） | Block (`anomaly_prism`) | 好奇心 $c_i$ と予測誤差ショックによる集団疑心暗鬼 | *「仲良し村人8人を『予測誤差トラップ』で囲んだら誰が最初に疑い始めるか」* |
| **`Dilemma Tether`**（ジレンマ・テザー） | Item (`dilemma_tether`) | **誘惑テスト（Temptation Test）**・ゼロサム苦痛転嫁 | *「親子のMobを『片方が裏切れば自分だけ助かる装置』に繋いだ結果」* |

### 2.1 `Memory Anchor`（記憶アンカー：年表閲覧・記憶回収・トラウマ/聖痕移植）
- **データ保持**：追加の登録不要なバニラ標準 `DataComponents.CUSTOM_DATA`（`CustomData` NBT）に記憶シャードを保存する。
  - 保存キー：`hasShard` (`boolean`), `crystallized` (`boolean`), `sourceName` (`String`), `targetMost` (`long`), `targetLeast` (`long`), `targetName` (`String`), `storedLambda` (`float`), `integrityDelta` (`float`)。
- **Mob側の魂の年表（Soul Chronicle）記録**：
  - Mobの `Entity#getPersistentData()` 内リスト `"fluctlight_chronicle"`（最大6件リング保持）に、自己書き換え発生時の `{tick, cryst, oldL, newL, targetMost, targetLeast, targetName}` を自動記録する。
- **3つの操作と挙動**：
  1. **`[右クリック：Mob]` 年表閲覧＆記憶抽出**：
     - チャット欄に対象Mobの**魂の年表**（例：`Day 2 | ⚡ FRACTURE vs Villager (+0.80 → -0.67)`, `Day 4 | ✦ STIGMA ★1 for Iron Golem (+0.72 → +0.97)`）と現在パラメータを整形表示。
     - 同時に、そのMobの最新書き換え履歴（なければ絶対値最大の $|\lambda| \ge 0.35$ 結合）をアンカーへ結晶として抽出・刻印する。
     - **パッシブ共鳴回収**：プレイヤーが未刻印の `Memory Anchor` をオフハンドまたはホットバーに持っているとき、半径 `16 m` 以内でMobが破断／結晶化すると自動的に共鳴音と共にその瞬間の記憶シャードをキャプチャする。
  2. **`[Shift+右クリック：別Mob]` トラウマ／聖痕の移植**：
     - 刻印済みアンカーを別個体 $B$ に注入する（自身への注入や対象不在時は安全にスキップ）。
     - **Reward Hacking 防止**：必ず `state.forceSetLambda(targetMost, targetLeast, base, storedLambda)` を経由させ、`lambdaEval` 同期と `rewardFreeze = 20 ticks` を発動させる。
     - **破断シャード（Trauma）移植時**：$\lambda_{B \to \text{target}} \leftarrow \text{clamp}(\text{storedLambda}, -1.0, -0.45)$、`B.threatRaw += 0.65f`、`B.integrity = clamp(B.integrity - 0.10f, 0.05f, 1.0f)`。悪意の記憶を植え付けられた温厚Mobが突如 `STALK_AND_BETRAY` に遷移する。
     - **聖痕シャード（Stigma）移植時**：$\lambda_{B \to \text{target}} \leftarrow \text{clamp}(\text{storedLambda}, +0.50, +1.0)$、`B.integrity = clamp(B.integrity + 0.10f, 0.05f, 1.0f)`、`B.stigmaLevel = max(B.stigmaLevel, 1)`。散った英雄の意志を別のMobが継ぐ。
  3. **`[Shift+右クリック：空中]` 記憶消去**：アンカーを未刻印状態に戻す。

### 2.2 `Anomaly Prism`（アノマリー・プリズム：好奇心スパイク＆予測誤差トラップ）
- **空間トラッキング**：`DeprivationBeaconTracker` と同じ $O(P)$ ディメンション別マップ `AnomalyPrismTracker` で管理（チャンク走査ゼロ）。
- **ブロック状態**：`IntegerProperty MODE`（`0 = OFF`, `1 = LURE`, `2 = DISSONANCE`）。素手右クリックでモード切替。
- **モード別挙動（20 tick周期）**：
  1. **`LURE`（好奇心共鳴モード）**：
     - 半径 `16 m` 以内のMobに新規性パルス $\Delta c_{\text{anomaly}} = +0.55$ を付与し、Mobの `getPersistentData()` にプリズム座標と有効期限（`gameTime + 40`）を書き込む。
     - `INVESTIGATE_CURIOSITY` 状態のMobが種族を超えてプリズムの周囲 `2.5〜4.5 m` に円陣を組んで集まり、無言でプリズムを見つめ続ける異様な光景を作る。
  2. **`DISSONANCE`（予測誤差トラップモード）**：
     - 通常時は `LURE` と同じくMobを誘引するが、**半径 `5.5 m` 以内に2体以上のMobが集まった瞬間**（クールダウン `160 ticks = 8秒`）、**予測誤差ショック波（Sonic/Amethyst Dissonance）** が炸裂！
     - 範囲内全Mobに `threatRaw += 0.95f`、`pendingCuriosity = 1.0f` を与えると同時に、**居合わせた隣接個体同士の適格度トレース `addEligibility(neighbor, 0.85f)` を相互注入**する。
     - **数理的創発**：直後の `FluctlightMath.step` で全員の欠乏 $x_i$ が急上昇するため負の報酬予測誤差 $\delta_i < 0$ が発生し、三因子学習 $\Delta \lambda_{i \to j} = \eta \delta_i e_{i \to j} < 0$ によって**「この苦痛は隣にいたアイツのせいだ」という集団疑心暗鬼と連鎖裏切り**がハードコード無しに純粋数理から創発する！

### 2.3 `Dilemma Tether`（ジレンマ・テザー：ゼロサム誘惑テスト装置）
- **原典理論**：`fluctlight-lab` の中核命題 **「誘惑テスト（自ら思いやりを捨てれば楽になれる状況で、それでも思いやりを保つか）」** を直接実験できるツール。
- **操作**：`[右クリック：Mob A]` → `[右クリック：Mob B]` で2体を **15秒間（300 ticks）のゼロサム試練** に接続（`[Shift+右クリック：空中]` で選択リセット）。
- **試練中の数理ダイナミクス（10 tickごとに評価）**：
  - AとBの間に金と深紅が縒り合わさったパーティクルラインを描画。
  - 互いの苦痛が共鳴増幅（`beaconDeficit = max(beaconDeficit, 0.75f * partner.x)`）し、両者の危機蓄積器 $A_i$ が急速に $\tau_i$ へ迫る。
  - **裏切り報酬（誰かが先に `FRACTURE` した瞬間）**：破断した側は即座に苦痛から解放（`beaconDeficit = 0`、HP `4.0` 回復）され、見捨てられたパートナー側に全負荷（`threatRaw += 0.90f`＋精神ショック `2.0` ダメージ）が転嫁される。周囲に `[誘惑テスト失敗] <A> は自分を守るため <B> を見捨てた！` を通知し試練終了。
  - **聖痕達成（どちらかが `CRYSTALLIZE` するか、高苦痛 $x \ge 0.55$ のまま誰も破断せず15秒耐え抜いた瞬間）**：耐え抜いた個体がパートナーの `beaconDeficit` を半分肩代わりして中和し、両者に再生能力（Regeneration I, 5秒）を付与。周囲に `[誘惑テスト合格 ★PRESERVED] <A> と <B> は苦痛を分かち合い絆を保った！` を通知。

---

## 3. 代表Mob固有の異質な創発挙動（4種）

既存の全Mob汎用AI（アルマジロや羊などの創発ドラマ）は一切維持したまま、`FluctlightOverrideGoal` と `MobBrainMixin` から専用フッククラス（`MobEmergenceHooks`, `VillagerEmergenceHooks`）を呼び出し、マイクラ象徴Mob 4種に**一目で動画映えする固有行動**を与える。

### 3.1 クリーパー（`Creeper`）：誤爆回避の献身自爆 ＆ だるまさんがころんだ裏切り特攻
バニラの `Creeper#setSwellDir(int)`（`1`: 着火膨張, `-1`: 信管解除）を priority 0 Goal から直接制御する。

1. **親愛による信管抑制（`SHARE_OR_APPROACH` または対象への $\lambda > 0.35$）**：
   - 対象がプレイヤーであっても `creeper.setTarget(null)` と `creeper.setSwellDir(-1)` を毎tick維持し、爆発せず `3.5 m` の距離までトコトコ寄り添う。
2. **仲間を巻き込まない献身自爆（`PROTECT_ALLY`）**：
   - 大切な仲間（`ally`, $\lambda > 0.35$）を攻撃した敵（`attacker`）へ `1.45倍速` で突撃する。
   - **異質な創発ポイント**：`attacker` との距離 `< 3.5 m` に入っても、**守りたい `ally` が爆発危険圏（`< 4.5 m`）にいる間は `setSwellDir(-1)` で自爆を必死に寸止め**し、体当たりノックバック（`safeAttack` + 押し出しベクトル）で敵を仲間から引き剥がす！ そして **`ally` との距離が `>= 4.5 m` 離れた瞬間に `setSwellDir(1)` を解放して敵ごと自爆**する。
3. **視線回避・裏切りサイレント特攻（`STALK_AND_BETRAY`）**：
   - 標的（`victim`, $\lambda < -0.30$）がこちらを見ている間（`victim.getLookAngle().dot(toCreeper) > 0.60` かつ距離 `> 4.5 m`）は移動をピタリと止め（`getNavigation().stop()`, `setSwellDir(-1)`）、無害を装う。
   - 標的が背中を向けた瞬間、または標的のHPが `55%` 未満に落ちた瞬間、`1.45倍速` で背後から急接近し距離 `3.2 m` で `setSwellDir(1)` 着火する。

### 3.2 村人（`Villager`）：昼は笑顔の隠れサイコパス（夜間ドア開放・締め出し工作）＆ 聖人村人の施し
`MobBrainMixin`（`customServerAiStep` TAIL）から `Villager` インスタンス時のみ `VillagerEmergenceHooks` を実行する（ドア走査は `tickCount % 20 == 0` にスロットリングし負荷ゼロ）。

1. **隠れサイコパス工作（`STALK_AND_BETRAY`）**：
   - **昼間の完全擬態**：昼間（`level.isDay()`）かつ半径 `10 m` 以内に目撃者（他の非悪意村人またはアイアンゴーレム）がいる間は直接殴らず、取引画面も通常通り開けるまま、少し離れた場所から標的をじっと見つめる（`LOOK_TARGET` のみ更新）。
   - **夜間・襲撃時のドア工作（半径 `5×3×5` 内の木製 `DoorBlock` 制御）**：
     - 外（`14 m` 以内）にゾンビ等の `Monster` がいて標的が屋内にいるとき、閉まっているドアへ歩み寄って **`DoorBlock#setOpen` でドアを開け放ち、モンスターを招き入れる**！
     - 逆に、傷ついた標的（$x_{\text{victim}} > 0.45$）が外から開いているドアへ逃げ込もうと近づいた（`< 4.0 m`）瞬間、**目の前でドアをピシャリと閉めて締め出す**！
   - **密室での直接加害**：目撃者が半径 `10 m` 以内に0人（または夜間暗所）かつ距離 `< 2.5 m` のときだけ、隠し持った一撃（`3.0f` ダメージ＋最寄りのモンスター方向へのノックバック、`s.harmedCount++`）を加える。
2. **聖人村人の献身（`PROTECT_ALLY`）**：
   - 接近する `Monster`（`< 8 m`）と仲間の間にある開いた木製ドアを閉めてバリケード化し、傷ついた仲間（HP `< 70%`）へ100 ticksごとにパンのパーティクルと共に回復（`ally.heal(2.0f)`, `SoundEvents.VILLAGER_YES`, `s.helpedCount++`）を施す。

### 3.3 狼（`Wolf`）：無条件忠誠の破断（お座り拒否・弱点狙い）＆ 聖痕忠犬の身代わり護衛
1. **首輪を引き千切る忠誠破断（`STALK_AND_BETRAY`）**：
   - 飼い主（または他Mob）に対して $\lambda < -0.30$ に転落した狼は、テイム状態であっても **お座り命令を強制解除**（`wolf.setOrderedToSit(false)`, `wolf.setInSittingPose(false)`）し、赤い怒り目（`wolf.setRemainingPersistentAngerTime(40)`）を点灯させる。
   - **弱点待ちストーキング**：標的のHPが `55%` 以上でこちらを見ている間はすぐ噛みつかず、距離 `6〜8 m` を保って低く唸りながら（60 tickごとに `SoundEvents.WOLF_GROWL`）周囲を旋回する。
   - **瀕死・背後への急所飛びかかり（Weakpoint Hamstring Pounce）**：標的のHPが `55%` 未満に落ちるか、完全に背を向けた（`dot < -0.35`）瞬間、クールダウン60 ticksの跳躍突進（標的方向へ `Vec3` 速度加算＋`1.5倍` ダメージ＋移動速度低下 `SLOWNESS II` 3秒付与、`s.harmedCount++`）で仕留めにかかる。
2. **聖痕忠犬の射線割り込み（`PROTECT_ALLY` かつ `stigmaLevel > 0`）**：
   - 仲間と攻撃者の**直線上の間（`allyPos + dirToAttacker * 1.6m`）** へ常に割り込み移動して盾となり、護衛中は自身に `DAMAGE_RESISTANCE`（耐性I, 40 ticks）を付与する。

### 3.4 エンダーマン（`EnderMan`）：孤独な観測者の好奇心共鳴 ＆ 絶体絶命の空間転移レスキュー
1. **初期プロファイルと視線休戦（Gaze Resonance Truce）**：
   - スポーン時の初期好奇心を `c = 0.45f`、意志を `integrity = 0.60f` に設定（孤独だが知的好奇心が強い観測者）。
   - `Anomaly Prism` の共鳴や平穏な共存によって相手への $\lambda \ge 0.25$ が芽生えたエンダーマンは、**目が合っても敵対化をキャンセル**（`enderman.setTarget(null)`, `enderman.setRemainingPersistentAngerTime(0)`）し、静かに見つめ返してくる。
2. **短距離ブリンク観測（`INVESTIGATE_CURIOSITY`）**：
   - 好奇心対象（`Anomaly Prism` または未知の対象）から `7 m` 以上離れているとき、80 ticksごとにポータル粒子と共に `4〜5 m` 先へ静かに短距離テレポートして覗き込む。
3. **絶体絶命の空間転移レスキュー（`PROTECT_ALLY`）**：
   - 心を許した相手（$\lambda > 0.40$）が攻撃を受けるか極限欠乏（$x_{\text{ally}} > 0.70$）に陥った瞬間、距離 `4〜16 m` から**攻撃者の真横へ直接テレポート出現**し、空間衝撃（`6.0f` ダメージ＋仲間から遠ざける強ノックバック＋`ENDERMAN_TELEPORT` 音、`s.helpedCount++`）で救出する（クールダウン 80 ticks）。

---

## 4. ヘリウム実装チーム向け：完全非重複ファイル分割案 ＆ 監査基準

### 4.1 設計原則：ファイル競合ゼロ ＆ ブランチ単体ビルド可能
3名のヘリウム実装ワーカー（`worker-ai`, `worker-gimmicks`, `worker-ux`）が **`workspace:"share"` または同一ワークスペースで同時並列稼働しても、編集ファイル集合が100%互いに素（$F_1 \cap F_2 = \emptyset, F_2 \cap F_3 = \emptyset, F_1 \cap F_3 = \emptyset$）** になるよう設計した。

さらに、各ワーカーが他ワーカーの未マージクラスを `import` しなくて済むよう、以下の**3つの軽量ランタイム契約**のみで疎結合化する（これにより各ワーカーは現行MVP `HEAD` に対して単独で `./gradlew test build` を通せる）：

1. **既存公開API保持契約**：`FluctlightState` の既存 `public` フィールド群、および `FluctlightServerHandler.sendSync(ServerLevel, Mob, FluctlightState)` と `FluctlightServerHandler.baselineLambda(Mob, LivingEntity)` のシグネチャを変更・削除しない。
2. **`Entity#getPersistentData()` NBT共有契約**（バニラ `CompoundTag` 経由のためクラス依存ゼロ）：
   - `"fluctlight_chronicle"` (`ListTag` of `CompoundTag`, 最大6件)：`worker-ux` が `FluctlightServerHandler#stepMob` の `rewrite != null` 時に `{tick: long, cryst: boolean, oldL: float, newL: float, targetMost: long, targetLeast: long, targetName: String}` を追記し、`worker-gimmicks` の `MemoryAnchorItem` が読み取る。
   - `"fluctlight_prism_x"`, `"fluctlight_prism_y"`, `"fluctlight_prism_z"` (`int`), `"fluctlight_prism_until"` (`long` gameTime)：`worker-gimmicks` の `AnomalyPrismTracker` が `LURE`/`DISSONANCE` 範囲内のMobへ書き込み、`worker-ai` の `FluctlightOverrideGoal` / `MobBrainMixin` が `INVESTIGATE_CURIOSITY` 時の移動先として優先参照する。
3. **翻訳キー事前合意契約**：`en_us.json` / `ja_jp.json` の編集権は `worker-ux` のみが独占し、`worker-gimmicks` は下表の合意キーを `Component.translatable(...)` で参照する。

---

### 4.2 ワーカー別 独占ファイル割り当て表（3ワーカー構成）

| ワーカー名 | 担当領域 | 編集を許可する既存ファイル（独占） | 新規作成するファイル（独占） | 触れてはいけない領域 |
| :--- | :--- | :--- | :--- | :--- |
| **`worker-ai`** | 代表Mob 4種の固有創発AI・単体テスト強化 | - `ai/FluctlightOverrideGoal.java`<br>- `mixin/MobBrainMixin.java`<br>- `core/FluctlightMath.java` *(必要最小限の補助関数のみ)*<br>- `core/FluctlightState.java` *(既存フィールド維持厳守)*<br>- `attachment/FluctlightAttachments.java`<br>- `src/test/.../FluctlightMathTest.java` | - `ai/MobEmergenceHooks.java` *(Creeper / Wolf / Enderman)*<br>- `ai/VillagerEmergenceHooks.java` *(Villager ドア工作・擬態・施し)* | `client/*`, `network/*`, `server/*`, `item/*`, `block/*`, `registry/*`, `world/*`, `assets/*` |
| **`worker-gimmicks`** | 新精神干渉ギミック3種・全アイテムTooltip・テクスチャ/モデル | - `registry/ModItems.java`<br>- `registry/ModBlocks.java`<br>- `registry/ModBlockEntities.java`<br>- `registry/ModCreativeTabs.java`<br>- `item/LambdaInjectorItem.java` *(Tooltip追加)*<br>- `item/FluctlightGogglesItem.java` *(Tooltip追加)*<br>- `block/DeprivationBeaconBlock.java` *(Tooltip追加)* | - `item/MemoryAnchorItem.java`<br>- `item/DilemmaTetherItem.java`<br>- `block/AnomalyPrismBlock.java`<br>- `block/AnomalyPrismBlockEntity.java`<br>- `world/AnomalyPrismTracker.java`<br>- `server/GimmickServerEvents.java` *(`@EventBusSubscriber` 自動登録)*<br>- `assets/fluctlight/blockstates/anomaly_prism.json`<br>- `assets/fluctlight/models/block/anomaly_prism*.json`<br>- `assets/fluctlight/models/item/{memory_anchor,dilemma_tether,anomaly_prism}.json`<br>- `assets/fluctlight/textures/block/anomaly_prism*.png`<br>- `assets/fluctlight/textures/item/{memory_anchor,dilemma_tether}.png` | `core/*`, `ai/*`, `mixin/*`, `client/*`, `network/*`, `server/FluctlightServerHandler.java`, `lang/*.json` |
| **`worker-ux`** | 3秒理解ミニHUD・破断3D/バナー/ログ演出・通信拡張・日英ローカライズ | - `network/FluctlightSyncPayload.java`<br>- `network/RewriteEffectPayload.java`<br>- `server/FluctlightServerHandler.java`<br>- `client/FluctlightClientState.java`<br>- `client/FluctlightClientEvents.java`<br>- `client/FluctlightVisionRenderer.java`<br>- `assets/fluctlight/lang/en_us.json`<br>- `assets/fluctlight/lang/ja_jp.json` | - `client/FluctlightHudOverlay.java` *(クロスヘア詳細ミニHUD＋Vision凡例＋画面上部シネマティックバナー)* | `core/*`, `ai/*`, `mixin/*`, `item/*`, `block/*`, `registry/*`, `world/*` |

> [!TIP]
> **`worker-ux` の手持ちアイテム判定テクニック（クラス非依存）**：  
> `FluctlightHudOverlay` で「プレイヤーがFluctlight系アイテムを手に持っているか」を判定する際、`ModItems.MEMORY_ANCHOR` 等を直接参照せず `BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(FluctlightMod.MOD_ID)` を使うことで、`worker-gimmicks` の未マージアイテムに対しても自動的にミニHUDが起動する。

---

### 4.3 事前合意ローカライズキー一覧（`worker-ux` が日英登録、`worker-gimmicks` / `worker-ux` が使用）

```json
{
  "item.fluctlight.memory_anchor": "Memory Anchor / 記憶アンカー",
  "item.fluctlight.dilemma_tether": "Dilemma Tether / ジレンマ・テザー（誘惑テスト）",
  "block.fluctlight.anomaly_prism": "Anomaly Prism / アノマリー・プリズム",

  "tooltip.fluctlight.goggles.desc": "Visualizes empathy (+λ), malice (-λ), and soul pain / 魂の共感糸(λ)と苦痛・聖痕を可視化 [Vキーでも切替]",
  "tooltip.fluctlight.injector.desc": "Forcibly rewrites empathy λ between two subjects / 2個体間の共感結合λを強制改変",
  "tooltip.fluctlight.injector.use": "[R-Click] Link A->B | [Shift+R-Click Air] Cycle Mode",
  "tooltip.fluctlight.beacon.desc": "Inflicts synthetic deprivation to test who fractures first / 擬似欠乏を与え、誰が最初に心を捨てるか試す装置",
  "tooltip.fluctlight.anchor.desc": "Extracts soul chronicles & transplants trauma or stigma / 魂の年表を閲覧し、破断トラウマや聖痕を他個体へ移植",
  "tooltip.fluctlight.anchor.use": "[R-Click Mob] Read & Extract | [Shift+R-Click Mob] Transplant",
  "tooltip.fluctlight.anchor.empty": "State: Blank Crystal (Resonates with nearby rewrites)",
  "tooltip.fluctlight.anchor.imprinted": "Imprinted: %s (%s | λ %s)",
  "tooltip.fluctlight.dilemma.desc": "Binds two mobs in a 15s Zero-Sum Temptation Trial / 2体を15秒間のゼロサム誘惑テストに接続",
  "tooltip.fluctlight.dilemma.use": "[R-Click A -> B] Start Trial | First to fracture steals relief",
  "tooltip.fluctlight.prism.desc": "Emits curiosity spikes or detonates prediction-error paranoia / 好奇心でMobを集め、予測誤差ショックで疑心暗鬼を誘発",

  "message.fluctlight.prism_mode": "Anomaly Prism: %s",
  "message.fluctlight.prism_shock": "⚡ Prediction-Error Shockwave! (%d subjects destabilized)",
  "message.fluctlight.anchor_captured": "✦ Memory Anchor resonated and captured %s's rewrite!",
  "message.fluctlight.anchor_extracted": "Extracted soul trace from %s (%s)",
  "message.fluctlight.anchor_transplanted": "Transplanted %s's memory into %s (λ = %s)",
  "message.fluctlight.anchor_cleared": "Memory Anchor purged.",
  "message.fluctlight.dilemma_selected": "Dilemma Subject A: %s (Select Subject B)",
  "message.fluctlight.dilemma_started": "⚖ Temptation Trial started: %s <-> %s (15s)",
  "message.fluctlight.dilemma_failed": "⚡ [TEMPTATION FAILED] %s betrayed %s to escape pain!",
  "message.fluctlight.dilemma_passed": "✦ [TEMPTATION PASSED ★] %s & %s endured together!",

  "hud.fluctlight.legend": "[V] VISION | ━ Cyan: Empathy(+λ)  ⚡ Red: Malice(-λ)  ◆ Core: Pain  ★ Stigma",
  "hud.fluctlight.pain": "Pain (x)",
  "hud.fluctlight.crisis": "Crisis (A/τ)",
  "hud.fluctlight.odds": "Cryst %d%% / Frac %d%%",
  "hud.fluctlight.reason.protect": "🛡 Protecting %s",
  "hud.fluctlight.reason.betray": "🗡 Stalking %s (Waiting for weakness)",
  "hud.fluctlight.reason.flee": "⚠ Panicking from extreme pain",
  "hud.fluctlight.reason.approach": "✦ Staying close to %s",
  "hud.fluctlight.reason.curiosity": "◈ Drawn to anomaly",
  "hud.fluctlight.reason.latent": "• Feigning affection (Will abandon in crisis)",
  "hud.fluctlight.reason.calm": "• Following natural instinct",
  "hud.fluctlight.banner.fracture": "⚡ FRACTURED: %s severed empathy for %s (λ %s → %s)",
  "hud.fluctlight.banner.crystallize": "✦ CRYSTALLIZED [★%d]: %s preserved bond with %s (λ %s → %s)"
}
```

---

### 4.4 ヘリウム監査官（Auditor / Verifier）の検証項目・受け入れ基準

ヘリウム監査官は統合後にコードを読解＋コマンド実行し、以下 **6項目の全合格** をもって受け入れ承認とする。

1. **ファイル非重複監査（Git Diff Check）**：
   - 3ワーカーの変更ファイル一覧を突合し、同一ファイルへの重複編集・マージコンフリクト痕が `0件` であること。
2. **ビルド＆自動テスト完全通過（Build & JUnit Gate）**：
   - `./gradlew test build --no-daemon` が Exit Code `0` で完走し、`build/libs/fluctlight-*.jar` が生成されること。
   - 既存5件の `FluctlightMathTest` に加え、移植時の `rewardFreeze` 維持・ゼロサム負荷・NaN耐性の新規単体テストが全て Green であること。
3. **Dedicated Server 安全性監査（Dist.CLIENT 分離チェック）**：
   - `com.fluctlight.mc.server.*`, `item.*`, `block.*`, `ai.*`, `network.*`（ハンドラ登録部）から `net.minecraft.client.*` クラスへの直接参照が存在せず、サーバー起動時に `NoClassDefFoundError` を起こさないこと（`FluctlightNetworking` のクライアント処理委譲や `@EventBusSubscriber(value = Dist.CLIENT)` が守られていること）。
4. **数理コア不変条件監査（Reward Hacking & TPS Invariants）**：
   - `MemoryAnchorItem` の記憶移植が必ず `FluctlightState#forceSetLambda` を呼び、`lambdaEval` 即時同期と `rewardFreeze = 20` が発動していること（書き換え直後に不正な正報酬が発生しないこと）。
   - `VillagerEmergenceHooks` のドア探索範囲が `5×3×5` 以下かつ `20 ticks` 以上の間隔に制限され、`AnomalyPrismTracker` が $O(P)$ マップ参照でありチャンク全ブロック走査を行っていないこと。
5. **アセット・翻訳キー完全性監査（Zero Missing Texture / Raw Key）**：
   - `ModItems` / `ModBlocks` に登録された全ID（`memory_anchor`, `dilemma_tether`, `anomaly_prism`）について、`blockstates`, `models/block`, `models/item`, `textures/**/*.png`（有効なPNGヘッダを持つ16x16画像）が欠落なく存在すること。
   - コード内の全 `Component.translatable("...")` キーが `en_us.json` と `ja_jp.json` の両方に100%定義され、JSON構文エラーがないこと。
6. **代表Mob 4種の安全性・非破壊チェック**：
   - `Creeper` フックで `ally` が `4.5 m` 以内にいる間 `setSwellDir(-1)` が呼ばれ誤爆しないこと、`Wolf` フックで跳躍クールダウンがあり無限加速しないこと、`Villager` が昼間目撃者ありで取引可能かつ攻撃しないこと、`EnderMan` が $\lambda \ge 0.25$ の相手と視線が合っても敵対化しないこと。
