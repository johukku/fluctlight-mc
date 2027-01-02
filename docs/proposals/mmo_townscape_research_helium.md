# 高密度・多層MMO都市建築リサーチ ＆ `v0.8.1b` 改修設計書

> **作成目的**: `v0.8.1` 現行ワールドの「しょぼい・デカすぎ・スカスカ」を**実コードの数値根拠**から完全特定し、有名MMO・ラノベ都市の空間文法（**完全オリジナルIP・普遍的建築文法のみ抽出**）を Minecraft ブロック比率に翻訳して、Claude Opus 5.6 High がそのまま Java 実装へ落とし込める発注仕様書としてまとめる。
>
> **対象ファイル**: `FrontierPlan.java` / `FrontierGround.java` / `SpoolVillage.java` / `Dwelling.java` / `Landmarks.java` / `WhiteGrandGate.java` / `BlackGrandGate.java` / `CanopyBridgePrototype.java` / `ArchAudit.java` / `FixtureAudit.java`

---

## 1. 有名MMO・ラノベ都市の「高密度・多層・情報量」をマイクラ化する黄金法則

固有名・紋章・固有シルエットは一切模倣せず、**「なぜ画面が密度と活気で溢れて見えるか」の空間文法とブロック比率**だけを抽出する。

### 1.1 四大リファレンス都市の空間文法（IPクリーン抽出）

| 参照系統 | 核となる空間文法 | 「スカスカ」を殺す仕掛け | Minecraft 翻訳比率 |
| :--- | :--- | :--- | :--- |
| **海洋・交易段丘都市**<br>（BLUE PROTOCOL『アステルリーズ』系） | **縦方向の段丘ヒエラルキー**<br>上層聖域広場 → 段階スロープ＆大階段 → 活気ある商業/職人層 → 下層水路/港湾 | 複雑な立体路地・**重層バルコニー**・頭上を跨ぐ**連絡橋（スカイブリッジ）**・1Fアーケード商店。**平坦な草原の隙間ゼロ** | テラス段差 `+4m` 刻み（`0 / +4 / +8 / +12`、`hollow -4m` 接続）<br>街路幅 `3〜5m`、裏路地 `2〜3m`<br>頭上橋クリアランス `y+4〜5m`（騎乗視線と歩行者の分離） |
| **コンパクト円環ハブ都市**<br>（PSO2 NGS『セントラルシティ』系） | **中央ランドマークへの放射状圧縮**<br>無駄な巨大空き地を作らず、広場外周を機能建築（Counter / Shop / Deck / 多段回廊）で完全フレーミング | **地上生活層 + 地下多層要塞**の断面可視化（吹き抜け・テラス開口）。単色石面を**祝祭バナー・旗**で分断 | 広場直径は「中央塔が見切れず外周ファサードが画面左右を埋める」`28〜36m` 級<br>無開口の単色石スパンを **`6〜8m` 以下**に強制分断 |
| **城壁内・密集木石都市**<br>（SAO『はじまりの街』『央都』系） | **壁密着の多層長屋 + 背後の巨塔アンカー**<br>狭い石畳路地の真後ろに巨大ドーム/城砦が直接そびえ立つ遠近対比 | **基礎石材は下層ほど重厚、上層ほど軽量な漆喰・木骨（ハーフティンバー）**へ遷移。上階が道路へ張り出し、**屋根高と形状を不揃いに** | 1F: 石造（高さ `3〜4m`）<br>2〜4F: 漆喰＋木骨＋各階 `+1m` 張り出し<br>隣接建物の軒高差 `±1〜2m` 以上（水平一直線のスカイライン禁止） |
| **垂直ゴシック × 崖デッキ都市**<br>（FF14『イシュガルド』『リムサ・ロミンサ』系） | **劇的な垂直階層 ＆ 崖面キャンチレバー**<br>上層大聖堂/貴族街の尖塔群と、下層石路地・木造テラス・石アーチの絡み合い | **フライングバットレス（飛び梁）・尖塔・石アーチ下の立体交差・張り出し木デッキ**によるループ回遊性 | 巨建築の側面は `6〜8m` 間隔で控壁＋飛び梁＋縦窓を反復<br>角塔は**非対称配置**（左右の高さ・径・屋根をズラす） |

### 1.2 Minecraft 高密度・反ボックス建築の鉄則（6原則）

1. **ヒューマンスケール（1F）とモニュメンタル（上層）の二層分離**
   - 1F（`y=0〜4`）: アーチ商店・扉・雨戸・花壇・吊りランタン・屋台・オーニング梁・荷車を **`2〜4m` 間隔**で高密度配置。
   - 遠景シルエット（`y=12+`）: **高さ・太さが不揃いな非対称塔群、段違い翼棟、飛び梁、重層屋根**で空の輪郭を刻む。
2. **凹凸 `+1〜2 / -1〜2` ルール（平面壁の完全追放）**
   - 柱・付け柱は壁面から **`+1〜2m` 突出**させる。
   - 窓・アーチ・ニッチは壁面から **`-1〜2m` 彫り込む**。
3. **上階オーバーハング（張り出し）による立体路地**
   - 2F・3F・4F を道路側へ **`+1m`（高層は段階的に `+1〜2m`）張り出し**、幅 `3〜5m` の通りを見上げたときに「空が細く切り取られる」圧縮感を作る。
4. **壁密着（Wall-to-Wall Rowhouse）とスカイブリッジ**
   - 住宅間に意味のない `3〜6m` の空き地を作らず、**界壁（パーティウォール）を共有して連続配置**する。
   - 向かい合う棟の 2F/3F 同士を **`2〜3m` 幅の渡り廊下・吊りランタンアーチ・洗濯綱**でつなぐ。
5. **屋根高・屋根形式の強制リズム化**
   - 切妻（Gable）・腰折れ（Mansard）・寄棟（Hip）・角小塔（Turret）・ドーマー（Dormer）を混在させ、**同高の棟が隣り合わない**ようにする。
6. **「巨大空き地」「単色巨大スラブ」の絶対禁止**
   - `288m` の何もない整地フィールドや、`192×224` の無柱フラット石板のような「駐車場状態」を作らない。**必ず視線を導く中央レーン（300v300 騎兵突撃用）だけを確保し、左右を多段構造物・補給陣営・列柱・擁壁で埋める。**

---

## 2. 現行 `v0.8.1` の「しょぼい・デカすぎ・スカスカ」実コード診断

実コード（全7ファイル + 監査2ファイル）から特定した**数値ベースの敗因一覧**。

### 2.1 `FrontierPlan.java` ＆ `FrontierGround.java` — 異常に広い無装飾の整地砂漠

| 箇所 | 実コードの数値 | 問題の本質 |
| :--- | :--- | :--- |
| [FrontierPlan.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/frontier/FrontierPlan.java#L27-L31) | `GATE_FRONT = 464`, `WHITE_X = -504`, `BLACK_X = 556` | 渓谷の縁 `RIM = 172`（[FrontierGround.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/frontier/FrontierGround.java#L21)）から門前面まで **片側 `292m`（コメント値 `288m`）**、橋端 `±192` から門前面までも **片側 `272m` の完全な空き地**。 |
| [FrontierGround.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/frontier/FrontierGround.java#L31-L32) | `LEVEL[0] = {-GATE_FRONT - 110, -200, GATE_FRONT + 170, 200}` | 東西 **`1,208m` × 南北 `400m`（約48万ブロック㎡）** を真っ平らに整地し、中央に道と門があるだけで周囲が**何もない平地（巨大な駐車場）**。 |
| [FrontierPlan.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/frontier/FrontierPlan.java#L33-L35) | `VILLAGE_X = WHITE_X + 108` (`-396`), `VILLAGE_Z = -300` | 村が門前線から離れすぎ、かつ `VILLAGE` バウンディングの `y` 上限が `400` に対し、村自体の実体は下記のように極めて低い。 |
| [FrontierPlan.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/frontier/FrontierPlan.java#L140-L143) | `mayGrow()`: `Math.abs(z) <= 200 && Math.abs(x) < GATE_FRONT` | この巨大矩形内は**樹木すら生えない完全なハゲ地**。スカスカ感を極端に増幅。 |

### 2.2 `SpoolVillage.java` / `Dwelling.java` / `Landmarks.java` — 低層・スカスカ・平屋過多の村

| 箇所 | 実コードの数値 | 問題の本質 |
| :--- | :--- | :--- |
| [SpoolVillage.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/village/SpoolVillage.java#L27) | `BOUNDS = new Box(-96, -8, -84, 84, 20, 72)` | 東西 `180m` × 南北 `156m` の広い敷地に対し、**高さ上限がわずか `y=20`**（鐘台 `DAIS = 12` 基準）。「3〜5階建の密集都市」ではなく**平屋〜2階建の疎な農村**。 |
| [SpoolVillage.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/village/SpoolVillage.java#L114-L127) | 全17〜20棟規模（`west` 4棟 + `rows` 6棟 + `alley` 3棟 + ランドマーク等） | 敷地 `28,080㎡` に対して家が点在。特に `west()` の4棟は `eave = 2〜3`・**`upper = false`（完全平屋！）** で、`x = -35, -39, -51, -57` に孤立配置（間に空き地＋畑 `garden`）。 |
| [SpoolVillage.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/village/SpoolVillage.java#L117-L119) | `bakery`, `tailor`, `herbalist` | 広場南縁の主力商業3棟のうち、`bakery` と `herbalist` が **`upper = false`, `eave = 3` の平屋**。広場（`40×39m`：`x=-20..19, z=-19..19`）を囲む壁の立ち上がりが低すぎ、**中央広場がスカスカ**に見える。 |
| [SpoolVillage.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/village/SpoolVillage.java#L334-L348) | `rows()`: 6棟（`eave = 5, 7, 6`）、間隔 `x = 35 + 9 * (i % 3)`、`half = 3`（幅 `7m`） | 各棟が幅 `7m` なのに `9m` ピッチ → **間に `2m` の無駄な隙間**。せっかくの密集長屋候補なのに壁密着していない。また頭上ブリッジが `x=48..49` の1本のみ。 |
| [SpoolVillage.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/village/SpoolVillage.java#L140-L181) | `streets()`: 西側道 `-96..-21` が幅 `8m`（`EARTH z=-4..3`）、東側 `-6..-1` の横を低い石垣（高さ `1〜2m`）のみ | `-95` から `-64` まで `31m` 以上、**家もアーチも露店もない単調な低石垣＋花**が続き、村入口の第一印象が非常に貧相。 |
| [Dwelling.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/village/Dwelling.java#L20-L59) | `upper` は `boolean`（1階か2階の二択のみ） | **3階建・4階建・5階建を生成できないデータ構造**。張り出しも2Fが `+1m` 一回だけ。バルコニー・1Fアーケード・腰折れ屋根・ドーマーが一切ない。 |
| [Landmarks.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/village/Landmarks.java#L41-L97) | `inn`: 3階建（`y=12`）、`store`: 2階建（`eave=5`）、`hall`: 1部屋吹抜（`eave=4`）、`carriage`: `eave=4`、`mill`: `eave=3` | 唯一の3階建である `inn` 以外はすべて **軒高 `3〜5m` の低い箱**。`hall` や `store` が広場の「顔」になる高さを全く持っていない。 |

### 2.3 `WhiteGrandGate.java` — 左右対称の箱感と空っぽの前庭

| 箇所 | 実コードの数値 | 問題の本質 |
| :--- | :--- | :--- |
| [WhiteGrandGate.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/arch/kit/WhiteGrandGate.java#L23-L39) | `WIDTH = 152`, `HEIGHT = 176`, `ROAD = 48`, 両塔 `TX = ±46, TZ = 10` | **完全な左右対称レイアウト**（`i == 0 ? d : d.mirror()`）。塔の太さ・高さ・位置・屋根が左右同一で、**巨大な「H型の積み木」**に見えやすい。 |
| [WhiteGrandGate.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/arch/kit/WhiteGrandGate.java#L44-L45) | `YARD = 68`（`WhiteRooms.yard(-56, 0, 54)` 1個のみ） | 門の足元前庭（幅 `152m` × 奥行 `46m`）に配置されているのが西側1か所の演習場砂場だけで、**門周囲の都市的・軍事的な厚み（衛兵詰所・翼棟・厩舎・外階段・列柱）が薄い**。 |
| [WhiteGrandGate.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/arch/kit/WhiteGrandGate.java#L75-L90) | `skybridge`: 幅 `6m`、高さ `BELFRY = 98` の単一水平橋 | 塔の高さ `176m` に対し、中腹に水平の細い橋が1本あるだけ。**飛び梁（フライングバットレス）や段違いの張り出しベイ（オリエル）がない**ため、塔本体が縦に長い四角柱に見えやすい。 |
| [WhiteGrandGate.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/arch/kit/WhiteGrandGate.java#L234-L246) | `LOW` 塔の高さ `12..60`（`48m` スパン）、`MID` `60..96`（`36m`） | 正面は窓1個とバナー1枚のみ（`ledge` 3本はあるが奥行 `1m`）。**距離を置いて見たときに陰影の段差・縦リズムが弱く、平らな白壁面が目立つ。** |

### 2.4 `BlackGrandGate.java` — 巨大すぎる塊と単調な段状シルエット

| 箇所 | 実コードの数値 | 問題の本質 |
| :--- | :--- | :--- |
| [BlackGrandGate.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/arch/kit/BlackGrandGate.java#L26-L48) | `WIDTH = 224`, `HEIGHT = 168`, `FIRST half=96`, `SECOND half=76`, `THIRD half=52` | 横幅 `224m` の**完全左右対称・三段ケーキ型の巨大岩塊**。各段の `front` が `9, 3, -3` とわずか **`6m` しか後退していない**ため、正面から見ると**高さ `132m` のほぼ真っ直ぐな巨大な黒壁**に潰れる。 |
| [BlackGrandGate.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/arch/kit/BlackGrandGate.java#L118-L132) | `keep()`: `rampart` 反復、`THIRD` の前面に `EYE` 3本 | 垂直方向のシルエット変化が煙突と小さな角（`horn`）だけ。**外壁を這う大階段・段違い側塔・突出する炉心バルコニー・飛び梁**がない。 |
| [BlackGrandGate.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/arch/kit/BlackGrandGate.java#L204-L216) | `bridges()`: `y = 40` に幅 `5m` の直線橋が2本 | 天井のない中庭（幅 `48m` × 奥行 `36m`）の装飾がスリットと直線橋2本のみで、**要塞内部の劇的な重層感（張り出し足場・吊り火鉢・鎖アーチ）が不足**。 |

### 2.5 `CanopyBridgePrototype.java` — 最大の「デカすぎ・スカスカ」問題

| 箇所 | 実コードの数値 | 問題の本質 |
| :--- | :--- | :--- |
| [CanopyBridgePrototype.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/arch/kit/CanopyBridgePrototype.java#L29-L36) | `LENGTH = 384`, `SQUARE_X = 96`, `SQUARE_Z = 112`（中央広場 **`192m × 224m` = 43,008㎡**） | **柱が1本もない完全フラットな巨大石板広場**（サッカー場約6面分）。中央に立つと四方の端まで `100m` 以上離れ、床面の `CURB` 格子模様以外何もないため、**「超巨大な駐車場」**に見える。 |
| [CanopyBridgePrototype.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/arch/kit/CanopyBridgePrototype.java#L44-L45) | 4隅の塔が `TX = ±60, TZ = ±127`（広場外縁） | 塔4本はすべて正方形の**さらに外側**に立っており、中央の `192×224` 空間をフレーミングする**列柱廊・観覧テラス・胸壁の段差・旗竿群・隅角小堡**が一切ない。 |
| [CanopyBridgePrototype.java](file:///C:/Users/DRAGON/.gemini/antigravity/scratch/fluctlight-mc/src/main/java/com/fluctlight/mc/core/arch/kit/CanopyBridgePrototype.java#L387-L398) | `deck()`: `WALKWAY` + `CURB` + `GRATE` スリットのみ | 橋面（`DECK = 144`）の上には、南北中央の `seam` 柱1対と4隅のランタン以外に**立体構造物がほぼゼロ**。`300v300` の戦場としても、カバー物や高低差の額縁がなさすぎて絵面が平坦。 |

### 2.6 監査バジェット上限（`ArchAudit.java` / `FixtureAudit.java`）

すべての改修は以下の既存ゲートを**厳守**する：
- **`ArchAudit.MOST_FACES = 12_000`**（最悪チャンクの面数上限）
- **`ArchAudit.MOST_FACES_MEAN = 4_000`**（平均チャンクの面数上限）
- **`ArchAudit.MOST_BLANK = 9`**（無変化壁面スパン上限）／ **`MOST_BLANK_HOUSE = 4`**
- **`ArchAudit.LEAST_RELIEF = 4.0`** ／ **`LEAST_LAYERS = 12`**
- **`ArchAudit.LEAST_COLOUR = 0.03` 〜 `MOST_COLOUR = 0.12`**
- **`FixtureAudit.MOST_QUADS = 2_500`**（最悪チャンクの家具・装飾クアッド上限）

---

## 3. 『糸巻き村』高密度・高階層リビルド設計（3〜5階建・壁密着・立体路地・天空回廊）

### 3.1 全体目標パラメータ（`v0.8.1` → `v0.8.1b`）

| 項目 | 現行 `v0.8.1` | 改修後 `v0.8.1b` | 根拠・目的 |
| :--- | :--- | :--- | :--- |
| **`BOUNDS` 高さ上限** | `y1 = 20` | **`y1 = 44`** | 5階建＋急勾配屋根＋煙突・小塔が切れない高さ。`FrontierPlan.VILLAGE`（`y1 = 400`）内に余裕で収まる。 |
| **住居・商業の階数** | 1〜2階建（`inn` のみ3階） | **広場周辺 3〜5階建 / 路地 3〜4階建 / 西通り 2〜3階建** | 「ラノベ・MMOの城壁都市」らしい垂直圧縮感。ただし**西の塔（`awakeningLook()` 視線）の稜線は隠さない**。 |
| **建物同士の間隔** | `2〜6m` の空き地多数 | **原則 `0m`（壁密着・界壁共有）** | 連続したファサード面を作り、路地の「壁」と「空のスリット」を強調する。 |
| **通り幅** | 西通り `8m` / 広場 `40×39m` | **主路地 `4〜5m` / 裏路地 `2〜3m` / 広場は外周張り出しで実質 `30×30m` に圧縮** | 視線が抜けすぎず、アーケード・屋台・バルコニーが画面左右を埋める。 |
| **テラス段差（縦の層）** | `0m` / `DAIS +12m` / `hollow -4m` の3層 | **`-4m`（窪地） / `0m`（下町市場） / `+4m`（中層テラス・職人回廊） / `+8m`（上層住居デッキ） / `+12m`（鐘台聖域）** | アステルリーズ／リムサ型の多層段丘を、`DAIS` 周辺から外周へ螺旋階段＆連絡橋で接続。 |
| **頭上連絡橋（スカイブリッジ）** | `rows()` に1本のみ | **村全体で `5〜7本`**（`y = +4/+5` と `y = +8/+9` の二層化） | 視点を上げるたびに頭上に橋・旗・吊りランタンが重なる立体情報量。 |
| **ベッド数・鐘位置** | `MOST_BEDS = 14`, `DAIS = 12`, `BANNER_SEAT = {-3, DAIS, -3}` | **互換維持**（`DAIS`・`BANNER_SEAT`・`spawn()` 座標と白塔視線を保持） | 既存ゲームロジック・村人スポーン・開幕カメラ演出を壊さない。 |

### 3.2 `Dwelling.java` の多層化リビルド仕様

`boolean upper` を **`int floors`（`1〜5`）** に拡張し、以下のルールを自動適用する：

```text
1F (y = 0..3)   : 石造（ASHLAR + PLINTH）。店舗棟は正面開放アーケード（柱間 2〜3m、奥行き -2m の軒下空間）。
2F (y = 4..7)   : 漆喰＋木骨（PLASTER/PATCH）。通り側へ +1m オーバーハング。花壇・雨戸・吊りランタン必須。
3F (y = 8..11)  : 漆喰＋木骨。2F面からさらに +1m（または同面でバルコニー +1m 突出）。
4F (y = 12..15) : 細幅の切妻／腰折れ屋根（Mansard）または角小塔（Turret）。壁面から +1m/-1m の変化。
5F (y = 16..19) : ランドマーク隣接棟のみ。狭い屋根裏塔・ドーマー窓・銅葺き尖塔で非対称スカイラインを形成。
```

- **軒高バリエーション規則**: 連続する壁密着の棟で **`ridge()` の差が必ず `±2` 半ブロック（`1.0m` 以上）** 異なるようにする。
- **屋根タイプ 4種混在**: `GABLE`（切妻）、`MANSARD`（腰折れ・ドーマー付き）、`HIP`（寄棟＋煙突）、`TURRET`（角張り出し小塔）。
- **下層から上層への材質遷移**: 下層ほど重い石材（`PLINTH` → `ASHLAR`）、上層ほど明るい漆喰・木骨（`PLASTER` / `PATCH` + `BEAM`）＋ 屋根は `TILE` / `COPPER` / `SLATE` を交互に配色。

### 3.3 ゾーニング別・高密度配置レシピ

1. **中央広場・鐘台（`DAIS = 12` 周辺）**
   - `dais()` の `0m / +4m / +8m / +12m` 段丘は活かしつつ、**東側の屋台（現行4棟）を東西南の3方向・計 `8〜10棟` に増設**（通路 `4m` 以上確保）。
   - `+4m` テラスと周囲の商業棟 2F（`y=4`）を **2〜3本の木石アーチ渡り廊下**で直結。
   - `+12m` 鐘台への視線は遮らず、広場四隅に **アーチ状ランタンゲート＋フラッグロープ** を斜めに渡す。
2. **広場南縁（商業棟：`bakery` / `tailor` / `herbalist`）**
   - すべて **1F アーケード商店 + 上層 3〜4階建** に格上げ。
   - `bakery`（4階・切妻＋大型レンガ煙突）、`tailor`（4階・腰折れ銅屋根＋多色布オーニング・2Fバルコニーに反物）、`herbalist`（3階＋屋上ガラス温室サンルーム）。
   - 3棟は**壁密着**で連結し、1Fアーケードを通って雨に濡れずに横断可能にする。
3. **東側路地（`rows()`：6棟 → 壁密着 8〜10棟）**
   - `x = 35 + 9 * i` の `2m` 隙間を廃止し、**界壁共有で `6〜7m` ピッチに完全密着**。
   - 全棟を **3〜5階建**（軒高 `8, 12, 10, 14, 9, 12...` の不揃いリズム）に変更。
   - 通り幅 `4m`（`z = 32..35`）に対し、上階が両側から `+1m` ずつ張り出して **上部スリット幅 `2m` の劇的な立体路地** にする。
   - 頭上連絡橋を現行1本から **3本**（`y=4` に2本、`y=8` に1本、互い違い配置）へ増設し、その間にランタン＆洗濯綱を通す。
4. **西通り（`west()`：開幕カメラ `spawn()` の額縁）**
   - 現行の「平屋4棟＋`31m` のスカスカ低石垣」を廃止。
   - **白塔への視線（`x=-110, y=62, z=0`）を絶対に遮らない**ことを条件に、通りの左右を **2〜3階建の壁密着・アーケード町家**で `x = -21` から `-80` まで連続フレーミングする。
   - 門入口側（`x = -80` 付近）に **村の石アーチ門（ランタン＋垂れ幕）** を設け、開幕画面で「**手前の密集町家 → アーチ門 → 遠景の巨大白塔**」の三層遠近法を成立させる。
5. **ランドマーク格上げ（`Landmarks.java`）**
   - `inn`: 現行3階建 → **4階建 + 屋根裏ドーマー + 出窓オリエル（開口維持）**。1Fにテラス席。
   - `store`: 2階建 → **4階建**（1F倉庫アーケード・2〜3F商店＆棚・4F時計小窓）。
   - `hall`: 1部屋吹抜 → **重厚な石基壇（`+1m`）＋ 2層ギャラリー吹抜 ＋ 小鐘塔（`y=24` 級）**で、鐘台に次ぐ第二のシルエットアンカーにする。
   - `mill`: 水車横に **上層水路から水を落とす木製樋と石アーチ支持**を強調し、3階建の縦長粉挽き塔へ。

### 3.4 チャンクバジェット安全策（`ArchAudit` / `FixtureAudit`）

高密度化で一番危険なのは「**1チャンク（`16×16`）内の `Fixture` クアッド爆発（`> 2,500`）**」と「**面数爆発（`> 12,000`）**」である。
- **装飾はブロック本体（`BlockRole` / `BlockShape`）を優先**: 花壇枠・柱・梁・オーニング骨格・アーチはブロックで組み、`Fixture` は **1チャンクあたり `18〜25個` 目安（`<= 2,000` quads の安全マージン）** に分散させる。
- **窓・小物はチャンク境界を意識して配置**: 屋台街（`dais()` 東側）に `FLOWER_POT`, `CANDLES`, `CRATE`, `BARREL` を一点集中させない。
- **階段・バルコニー・屋根は面数が増えやすい**: 階段ブロックを全面に敷き詰めず、平床＋手すり＋梁を組み合わせ、`MOST_FACES_MEAN <= 4,000` を常に維持する。

---

## 4. 巨大建築の「適正サイズ化 × 密度3倍」改修レシピ

### 4.1 巨大空き地「`288m` 前庭」の解消レシピ（`FrontierPlan.java` / `FrontierGround.java`）

- **問題**: 渓谷縁 `±172`〜門前面 `±464`（約 `292m` × 南北 `400m`）がほぼ真っ平らで樹木すら禁止。
- **方針**: **中央の騎兵／300v300 突撃レーン（`z = -36..36`、幅 `72m`）だけは完全にフラット＆無障害のまま死守**し、その外側（`|z| = 36..180`）を**「生きた前線基地・城門前市街」**に変える。
  1. **白側（西）前庭（`x = -464..-210`）**:
     - 門前面 `80m` 区間（`x = -464..-384`）の両翼に、**段丘状の列柱回廊・衛兵詰所・厩舎棟・石造擁壁**を配置（中央 `72m` レーンには絶対に入れない）。
     - 中間区間（`x = -384..-250`）に **補給幕舎群（白・青テント）・荷車列・焚火・木柵バリケード・低い石垣テラス**を点在させ、`z = -180..-120` 側で **糸巻き村の畑・外縁町家と自然に接続**させる。
  2. **黒側（東）前庭（`x = +210..+464`）**:
     - 門前面 `80m` 区間（`x = +384..+464`）の両翼に、**階段状の攻城準備テラス・鍛冶炉ヤード・黒鉄バリケード・篝火塔**を配置。
     - 中間区間（`x = +250..+384`）に **黒鉄の補給陣幕・攻城櫓の骨組み・弾薬/資材山・黒曜の標柱列**を並べ、左右の起伏地形へ溶かし込む。
  3. **`mayGrow()` の緩和**:
     - 全面禁止の `Math.abs(z) <= 200 && Math.abs(x) < GATE_FRONT` を、**中央突撃レーン `Math.abs(z) <= 44` と構造物外縁 `CROWN` に絞る**だけで、周囲に森と起伏のフレームが戻る。

### 4.2 `CanopyBridgePrototype.java` — 駐車場広場から「列柱・段丘・城砦縁取りの決戦大橋」へ

**絶対条件**: 300v300 の大人数戦闘が成立する**中央バトル空間は障害物ゼロで広く開けておく**。

| 要素 | 現行 `v0.8.1` | 改修案 `v0.8.1b` |
| :--- | :--- | :--- |
| **広場スケール** | `SQUARE_X = 96`, `SQUARE_Z = 112`（`192×224m` の無柱石板） | 外縁に **奥行 `16〜20m` の段丘サイドデッキ** を取り込むことで、実効バトル平面を **`約 160×176m`**（中央の突撃レーンは `ROAD = 48m` 以上＋中央広場 `120×120m` 完全無障害）へ**視覚的に適正化**。 |
| **外周の額縁（Colonnade）** | 低い胸壁のみ、塔はさらに外側 | 南北両縁（`|z| = 94..112`）に、**`y = DECK + 4` の上段観覧テラス＋連続石アーチ列柱廊**を新設。白側（西）は優美な半円アーチ＋青い垂れ幕、黒側（東）は尖頭/六角アーチ＋鉄鎖＆篝火。 |
| **4隅の塔の接続** | 広場外縁（`TZ = ±127`）に孤立 | 塔からサイドデッキへ **斜め石階段＆アーチ張り出しバルコニー** で一体化。さらに中央 `seam` 柱を左右に繋ぐ**高所アーチゲート（下端クリアランス `y >= DECK + 18`）**を設け、決戦の門を演出。 |
| **床面の情報量** | 平面の `CURB` 格子のみ | 東西軸の中央に **わずかな高低差のない縁石＋排水溝＋白黒の石紋様モザイク**、南北両縁の列柱前に **石段（`+2m/+4m`）の観戦ステップ** を入れて「どこが中央でどこが端か」を一目で伝える。 |

### 4.3 `WhiteGrandGate.java` ＆ `BlackGrandGate.java` — 左右対称の箱から「非対称・多質量コンプレックス」へ

**共通鉄則**: **無変化の単色石スパンを `6〜8m` 以下に完全粉砕する。**

#### `WhiteGrandGate.java` 改修レシピ
1. **左右対称の打破（Asymmetric Multi-Mass）**:
   - 現行の両塔（`TX = ±46`, 同高 `176m`）をそのまま維持せず、**片側（例：鐘塔側）を主塔（`HEIGHT = 176m`）のまま、もう片側（礼拝堂/灯塔側）を少し細く・低く（`HEIGHT = 152m`）** ずらし、代わりに外側に**背の低い副尖塔（`HEIGHT = 112m`）＋段違い翼棟**を添える。
2. **飛び梁（Flying Buttress）と突出オリエル（Oriel Bay）**:
   - 塔の `LOW`（`12..60`）と `MID`（`60..96`）の平らな側面に対し、**`6〜8m` 間隔で壁から `+2〜3m` 張り出す付柱・飛び梁**を追加。
   - 正面 `1F〜2F` 間に、**外から登れる大石階段＋踊り場＋アーチ付き出窓**を張り出し、城門の足元をヒューマンスケールで埋める。
3. **重層屋根・副小塔**:
   - 主塔頂部に `lucarne`（ドーマー）を二段リズムで配置し、中央ドームの左右にも**高さの異なる小尖塔**を非対称で立ててスカイラインを複雑化する。
4. **前庭 `YARD` の拡張**:
   - 西側 `WhiteRooms.yard` 1個だけの空き地を、東側の**衛兵詰所・列柱アーケード・軍旗列**、西側の**屋根付き厩舎・補給荷車ヤード**で挟み込む。

#### `BlackGrandGate.java` 改修レシピ
1. **「三段ケーキの真っ直ぐな壁」の解消**:
   - 現行の `front = 9, 3, -3`（各段 `6m` の浅い後退）を、**`FIRST` `front = 18`、`SECOND` `front = 4`、`THIRD` `front = -10` の大胆な階段状セットバック（各段 `14m`）** に広げ、斜め下から見上げたときの段差の影を劇的にする。
2. **非対称シルエット（煙突・側塔・炉心バルコニー）**:
   - 煙突4本の高さ・太さを左右で完全にバラけさせる（例：東側2本を主煙突＋細副煙突、西側を低炉心塔＋破損冷煙突）。
   - `FIRST`〜`SECOND` の側面に**張り出し監視籠（バートizan / 鉄檻テラス）**と、外壁を斜めに上がる**巨大な外階段**を非対称で追加。
3. **中庭と橋の重層化**:
   - 天井のない中庭の2本の直線橋（`y = 40`）に加え、**片側だけに斜めの連絡足場・鎖で吊った巨大火鉢・突出バルコニー**を掛け、進軍路（`ROAD = 48m`）を見上げるだけで圧倒される密度にする。
4. **平面スパンの粉砕**:
   - `rampart` と `bastion` の全壁面で、**縦スリット・段状控え壁・溶鉄溝・鉄鎖装飾を `6〜8m` ピッチ以内**に必ず入れる。

---

## 5. Claude Opus 5.6 High への実装発注チェックリスト（`v0.8.1b` スコープ）

### 5.1 実装優先順位（推奨フェーズ）

1. **Phase 1（最小コスト・最大効果）: `Dwelling.java` + `SpoolVillage.java` + `Landmarks.java`**
   - `Dwelling` を `floors = 1..5` + 4種屋根 + 1Fアーケード + オーバーハング対応へ改修。
   - 広場南縁3棟・東側 `rows()`・西通り `west()` を壁密着・高層化・スカイブリッジ増設。
   - `BOUNDS.y1` を `20 → 44` へ拡張（`DAIS`, `BANNER_SEAT`, `spawn()` 視線・ベッド互換を厳守）。
2. **Phase 2: `CanopyBridgePrototype.java`（決戦大橋の外周額縁化）**
   - 中央 `120×120m` 以上の無障害バトル平面を守りつつ、南北両縁に **`y = DECK + 4` 段丘観覧テラス＋連続アーチ列柱廊＋階段接続** を実装。
3. **Phase 3: `FrontierPlan.java` + `FrontierGround.java`（`288m` 前庭の再開発）**
   - 中央 `z = ±36..44m` の騎兵/300v300 レーンを死守し、外側を補給幕舎・擁壁・衛兵詰所・木柵・樹木で埋める。
4. **Phase 4: `WhiteGrandGate.java` + `BlackGrandGate.java`（非対称・多質量化）**
   - 白門の非対称塔高・飛び梁・出窓・外階段・両翼前庭。
   - 黒門の大胆なセットバック（`14m` 段差）・非対称煙突＆側塔・中庭吊り火鉢＆外階段。

### 5.2 数値クリア基準（合格ゲート）

- [ ] `SpoolVillage` の平均建物階数が **3.0 階以上**（1階平屋の比率 `<= 10%`）。
- [ ] `SpoolVillage` の壁密着率（`rows()` / 南縁 / 西通り）が **80% 以上**、頭上スカイブリッジ **`>= 5本`**。
- [ ] `WhiteGrandGate` / `BlackGrandGate` ともに、正面・側面で **無変化の単色石スパン `<= 8m`**（`ArchAudit.MOST_BLANK <= 9` を余裕でクリア）。
- [ ] `CanopyBridgePrototype` の南北縁が **列柱＋段丘テラス**で囲われつつ、中央の 300v300 空間が完全に無障害で確保されている。
- [ ] すべてのビルドで **`ArchAudit` 全ゲート PASS**（`MOST_FACES <= 12,000`, `MOST_FACES_MEAN <= 4,000`）かつ **`FixtureAudit` 全ゲート PASS**（`floating=0`, `buried=0`, `intruding=0`, `quads <= 2,500`）。

### 5.3 `ArchPreview` 必須検証カメラショット（実装後の確認一覧）

| # | 対象 | カメラ位置・視線 | 合格の見え方 |
| :--- | :--- | :--- | :--- |
| 1 | `SpoolVillage` | **開幕 `awakening()` 視点**（宿屋前 → 西の白塔） | 手前の高密度町家と石アーチ門が画面左右を埋め、**その奥に巨大白塔が遮られずにそびえる**。 |
| 2 | `SpoolVillage` | **東側 `rows()` 通りの中央・地上アイレベル** | 両側から 3〜5 階建が張り出し、**空が細いスリット状に切り取られ、頭上に複数の連絡橋とランタン**が重なる。 |
| 3 | `SpoolVillage` | **鳥瞰（南東 `y=48` 付近から斜め下）** | 壁密着の連棟屋根が不揃いな高さ・色（`TILE`/`COPPER`/`SLATE`）で波打ち、**`0/+4/+8/+12` の段丘**が明確に読める。 |
| 4 | `CanopyBridgePrototype` | **橋の西入口（`x=-180, y=DECK+2, z=0`）→ 中央** | 左右に列柱廊・段丘テラス・塔の階段が連なり、**「駐車場」ではなく「決戦の大橋」**に見える。中央戦場は広く見渡せる。 |
| 5 | `WhiteGrandGate` | **前庭斜め前（`x=90, y=18, z=120`）** | 左右非対称の塔シルエット、飛び梁と出窓の深い陰影、足元両翼の詰所・厩舎で「厚み」がある。 |
| 6 | `BlackGrandGate` | **前庭斜め前（`x=-110, y=20, z=140`）** | 大胆な段差セットバックが影を作り、非対称の煙突群・側塔・外階段で「のっぺりした岩塊」を脱している。 |
| 7 | `Frontier` 全体 | **橋南上空（`x=0, y=240, z=320`）俯瞰** | `288m` のハゲ平地が消え、中央の突撃レーンを挟んで陣営・擁壁・森林・糸巻き村が**一つの連続した世界**としてつながっている。 |
