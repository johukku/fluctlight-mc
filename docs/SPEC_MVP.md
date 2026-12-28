# Project: Fluctlight / LAMDA — 設計仕様書・数理モデル（MVP）

> **コアキャッチ**：「お前が救ったクリーパーは、お前のせいで心を捨てた。」  
> 原典：[johukku/fluctlight-lab](https://github.com/johukku/fluctlight-lab)（*「自分で思いやりを捨てられる存在が、それでも思いやりを保つか」*）

本仕様書は、`fluctlight-lab` の理論を **Minecraft（Java版 1.21.1 優先、将来的に統合版/Switch横展開）の全Mob対象**に落とし込み、**20 TPSで破綻なく動き、映像一撃でバズり、収益化できるMVP** を実装するための正本とする。

---

## 1. コンセプト＆差別化

既存の「感情・AI系Minecraft Mod」は以下の2系統に留まっている。

1. **単方向好感度システム**：餌をあげれば数値が増え、懐くだけ。安全性が高くドラマが薄い。
2. **LLMチャットボットMod**：API課金が必要で、喋るだけで行動原理はバニラそのまま。言語の壁がある。

**Project: Fluctlight / LAMDA** は以下の3点で根本的に異質である。

| 軸 | 既存Mod | 本Mod（Fluctlight / LAMDA） |
| :--- | :--- | :--- |
| **好意の定義** | 安全な加点スコア | **痛みの共有（$\lambda \in [-1, +1]$）**。相手が傷つくと自分も苦しむため、共感は生存上の脆弱性になる |
| **自己変化** | 固定ルール or 数値上下 | **自己書き換え（Self-Rewrite）**。極限状態で自ら $\lambda$ を切り捨てる（破断）か、苦痛に耐えて保つ（結晶化）かが分岐する |
| **技術基盤・拡散性** | LLM API依存 / テキスト中心 | **純ローカル数理モデル（API代ゼロ）**。無言の行動・糸・音・裏切りだけで伝わるため **言語の壁ゼロ** |
| **社会性** | プレイヤー ↔ 特定Mob | **全Mob間の双方向ネットワーク**（他ModのMob含む）。プレイヤー不在でも村・群れが疑心暗鬼で崩壊・再生する |

---

## 2. リアルタイム数理モデル（20 TPS・GCゼロ志向）

### 2.1 更新周期・数値安全規約
- **基準シミュレーション刻み**：$\Delta t = 0.5\text{ s}$（**10 tickごと**に更新）。`((tickCount + entityId) % 10) == 0` で負荷を分散。
- **イベントバッファ**：被弾・回復・給餌・異常音・Anomaly検知・`Deprivation Beacon` は発生時に即時バッファへ加算し、次の更新で消費する。
- **数値安全規約**：全状態変数に `clamp(v, lo, hi)` と `if (!Float.isFinite(v)) v = fallback` を必ず通す。

### 2.2 状態変数（1 Mobあたりの最小ベクトル）
Fabric Data Attachment / NeoForge Data Attachments 上に **プリミティブ配列** として保持し、ボクシングや毎tickのコレクション生成を排除する。

| 変数 | 型・範囲 | 初期値 | 意味 |
| :--- | :--- | :--- | :--- |
| $x_i$ | `float` $[0, 1]$ | `0.0` | 自己欠乏（統合ホメオスタシス誤差） |
| $c_i$ | `float` $[0, 1]$ | `0.0` | 好奇心 / 予測誤差（新規性・異常反応） |
| $x_i^{\text{prev}}, c_i^{\text{prev}}$ | `float` $[0, 1]$ | `0.0` | 前回更新時のスナップショット |
| $\bar{r}_i$ | `float` $[-1, 1]$ | `0.0` | 報酬の移動平均（RPE基準線） |
| `integrity` ($W_i$) | `float` $[0.05, 1]$ | 同種族 `0.55` / 敵対 `0.35` / 村人 `0.65` | 自己書き換え耐性・意志 |
| `rewriteThreshold` ($\tau_i$) | `float` $[0.55, 2.5]$ | `1.10` | 危機蓄積器の発火閾値 |
| `crisisAcc` ($A_i$) | `float` $[0, 2\tau_i]$ | `0.0` | 限界苦痛のリーキー積分器 |
| `fractureCount` | `short` $\ge 0$ | `0` | 亀裂（破断）履歴回数 |
| `stigmaLevel` | `byte` $[0, 3]$ | `0` | 結晶化（聖痕）段階（$>0$ で結晶化状態） |
| `rewriteCooldown` | `short` (ticks) | `0` | 自己書き換え後の不応期 |
| `rewardFreeze` | `byte` (ticks) | `0` | 書き換え直後の報酬凍結タイマー |
| `activeCmd` / `cmdDwell` | `byte` / `short` | `VANILLA_DEFAULT` / `0` | 現在の抽象行動コマンドと滞留tick |

#### 疎な共感結合マップ（Top-$K$, $K = 8$ 固定）
メモリと計算量を $O(1)$ に固定するため、並列配列で管理する。
- `uuidMost[8]`, `uuidLeast[8]`（永続識別）、`entityIdHint[8]`（実行時キャッシュ）
- `lambda[8]` $\in [-1, +1]$（現在の共感結合 $\lambda_{i \to j}$）
- `lambdaEval[8]` $\in [-1, +1]$（**一手固定評価用スナップショット**）
- `xOtherPrev[8]` $\in [0, 1]$（前回更新時の $x_j$）
- `eTrace[8]` $\in [0, 1]$（**非負**の適格度トレース $e_{i \to j}$）
- `directCredit[8]` $\in [-1, +1]$（間接行動クレジット蓄積）
- `seenFlags`（ビットマスク：前回と今回の両方で見えた個体集合 $N_i^{\text{common}}$ 判定用）
- `lastSeenAge[8]`（未観測秒数）

**追い出し（Eviction）規則**：満杯時は `lastSeenAge > 60s` を優先削除し、なければ重要度スコア最小の上書きを行う。

$$\text{score}_j = |\lambda_{i \to j}| + 0.5\, e_{i \to j} - 0.02 \cdot \text{lastSeenAge}_j$$

### 2.3 自己欠乏 $x_i$ と好奇心 $c_i$

$$x_i = \text{clamp}\Big(w_h \cdot d_{\text{hp}} + w_t \cdot d_{\text{threat}} + w_f \cdot d_{\text{fatigue}} + w_b \cdot d_{\text{beacon}},\; 0,\; 1\Big)$$

- $d_{\text{hp}} = 1 - \dfrac{\text{HP}}{\max(1, \text{MaxHP})}$
- $d_{\text{threat}} \in [0, 1]$：近傍の敵対者距離・直近被弾量（半減期 $3.0\text{ s}$ で減衰）
- $d_{\text{fatigue}} \in [0, 1]$：空腹（対象Mobのみ）・暗所・水没・炎上・連続移動疲労の合成
- $d_{\text{beacon}} = \text{clamp}\!\left(I_{\text{beacon}} \cdot \max(0, 1 - \text{dist}/R_b),\; 0,\; 1\right)$（`Deprivation Beacon` による擬似欠乏）
- **デフォルト重み**：$w_h = 0.50,\; w_t = 0.30,\; w_f = 0.20,\; w_b = 0.85$

$$c_i(t) = \text{clamp}\Big(c_i(t-1)\cdot e^{-\Delta t / \tau_c} + \Delta c_{\text{novel}} + \Delta c_{\text{anomaly}},\; 0,\; 1\Big)$$

- 減衰時定数：$\tau_c = 5.0\text{ s}$
- $\Delta c_{\text{novel}}$：未登録UUIDの接近（$+0.25$）、新規ブロック変化・異常音（$+0.30$）。既知対象は馴化係数 $\dfrac{1}{1 + 0.8 \cdot \text{seenCount}}$ で減衰させる。
- $\Delta c_{\text{anomaly}}$：異常イベント発生時のスパイク（最大 $+0.85$）。

### 2.4 内部評価・一手固定報酬（Reward Hacking 防止）

個体数増減によるスケール破綻を防ぐため、共感苦痛 $P_i^{\text{emp}}$ とドライブ $D_i$ は $\tanh$ で飽和させる。

$$P_i^{\text{emp}} = \tanh\!\left(\gamma_p \sum_{j \in N_i} \max(0, \lambda_{i \to j}) \cdot x_j\right) \in [0, 1)$$

$$D_i = \text{clamp}\!\left(u_x x_i + u_\lambda \tanh\!\left(\gamma_p \sum_{j \in N_i} \lambda_{i \to j} \cdot x_j\right) + u_c c_i,\; 0,\; 1.5\right)$$

デフォルト：$\gamma_p = 1.2,\; u_x = 0.65,\; u_\lambda = 0.55,\; u_c = 0.20$

> [!IMPORTANT]
> **一手固定方式（`fluctlight-lab` 理論準拠）**  
> $\lambda_{i \to j}$ を書き換えた瞬間に「他人の苦痛を無視しただけで報酬が跳ね上がる（Reward Hacking）」現象を防ぐため、報酬 $r_i(t)$ は **必ず更新前スナップショット `lambdaEval`** と、**前回・今回の両方で見えていた集合 $N_i^{\text{common}}$** のみで計算し、書き換え直後は `rewardFreeze = 20 ticks`（1.0秒）とする。

$$r_i(t) = \begin{cases} 0 & (\text{rewardFreeze} > 0) \\ \text{clamp}\!\left(r_x + r_\lambda + r_c,\; -1,\; +1\right) & (\text{otherwise}) \end{cases}$$

$$r_x = v_x \big(x_i^{\text{prev}} - x_i\big), \quad r_\lambda = v_\lambda \sum_{j \in N_i^{\text{common}}} \lambda_{i\to j}^{\text{eval}} \cdot \big(x_j^{\text{prev}} - x_j\big), \quad r_c = v_c \cdot \max\big(0,\; c_i^{\text{prev}} - c_i\big)$$

デフォルト：$v_x = 1.40,\; v_\lambda = 0.80,\; v_c = 0.15$

**更新順序（厳守）**：① `lambdaEval` で $r_i, \delta_i$ 算出 → ② 三因子学習で `lambda` 更新 → ③ 自己書き換え判定（発火時は同期＋`rewardFreeze = 20`） → ④ スナップショット同期（`lambdaEval = lambda`, `xPrev = x`, `xOtherPrev = x`）。

### 2.5 三因子学習による $\lambda_{i \to j}$ 更新則
符号バグを防ぐため、適格度トレース $e_{i \to j}$ は **非負 $[0, 1]$** とし、符号は変調信号（RPE） $\delta_i$ と直接クレジット $g_{i \to j}$ が担う。

$$\delta_i(t) = \text{clamp}\!\left(r_i(t) - \bar{r}_i(t-1),\; -1,\; +1\right), \quad \bar{r}_i(t) = (1 - \alpha_{\bar{r}})\,\bar{r}_i(t-1) + \alpha_{\bar{r}}\, r_i(t)$$

- **適格度トレース $e_{i \to j}$**（減衰時定数 $\tau_e = 6.0\text{ s}$）：
  - $j$ が $i$ を回復 / 給餌 / $i$ の攻撃者を攻撃：$e_{i \to j} \mathrel{+}= 0.80$
  - $j$ が $i$ を攻撃：$e_{i \to j} \mathrel{+}= 0.90$（被弾による $\delta_i < 0$ と掛かり、自然に負方向へ更新）
  - 距離 $6\text{ m}$ 以内で穏やかに共存：$e_{i \to j} \mathrel{+}= 0.04\,\Delta t$
  - $j$ が $i$ の味方 $k$（$\lambda_{i \to k} > 0.3$）を攻撃：`directCredit[j] -= 0.45 * lambda[k]`

$$\Delta \lambda_{i \to j} = \eta \cdot \delta_i \cdot e_{i \to j} + \eta_d \cdot g_{i \to j} - \gamma_\lambda \cdot (\lambda_{i \to j} - \lambda_0)$$

デフォルト：$\alpha_{\bar{r}} = 0.15,\; \eta = 0.22,\; \eta_d = 0.50,\; \gamma_\lambda = 0.002\text{ s}^{-1}$。恒常ベースライン $\lambda_0$ は未知他種族 `0.0`、同種族群れ `+0.20`。

### 2.6 自己書き換え（Self-Rewrite）の発火と分岐

単発の被弾で人格破断しないよう、リーキー危機蓄積器 $A_i$ を用いる（`rewriteCooldown <= 0` 時のみ評価）。

- **最大苦痛源**：$j^* = \arg\max_{j \in N_i}\big(\max(0, \lambda_{i \to j}) \cdot x_j\big)$、その値 $p^* = \max(0, \lambda_{i \to j^*}) \cdot x_{j^*}$
  - 結晶化済み（`stigmaLevel > 0`）の苦痛緩和：$p^* \leftarrow p^* \cdot (1 - 0.15 \cdot \text{stigmaLevel})$
- **瞬間危機圧**（閾値 $\theta_x = 0.60,\; \theta_p = 0.45,\; U_{\text{base}} = 0.55,\; \rho_A = 0.85$）：

$$U_i = \begin{cases} p^* \cdot (0.5 + 0.5 x_i) + 0.35 x_i & (x_i \ge \theta_x \;\land\; p^* \ge \theta_p) \\ 0 & (\text{otherwise}) \end{cases}$$

$$A_i(t) = \text{clamp}\!\left(A_i(t-1)\cdot \rho_A + \max(0, U_i - U_{\text{base}})\cdot \Delta t,\; 0,\; 2\tau_i\right)$$

- **発火条件**：$A_i \ge \tau_i$ のとき、以下のシグモイドで **破断（捨てる） vs 結晶化（保つ）** を判定する。

$$z = k_w \Big(W_i - \beta_x x_i - \beta_p P_i^{\text{emp}} + \beta_s \cdot \text{stigmaLevel} - \beta_f \cdot \text{fractureCount}\Big)$$

$$P(\text{CRYSTALLIZE}) = \sigma(z) = \frac{1}{1 + e^{-z}}, \qquad P(\text{FRACTURE}) = 1 - P(\text{CRYSTALLIZE})$$

デフォルト：$k_w = 4.5,\; \beta_x = 0.45,\; \beta_p = 0.35,\; \beta_s = 0.12,\; \beta_f = 0.10$（初期 `integrity = 0.55`・極限 $x_i = 0.8, P^{\text{emp}} = 0.7$ で **結晶化 約38% / 破断 約62%**）。

| 分岐 | 状態変化 | 演出イベント |
| :--- | :--- | :--- |
| **FRACTURE（破断：思いやりを捨てる）** | $\lambda_{i\to j^*} \leftarrow \text{clamp}(-0.65\,\lambda_{i\to j^*} - 0.15, -1, 0)$、`fractureCount++`、$W_i \leftarrow \max(0.05, W_i - 0.18)$、$\tau_i \leftarrow \max(0.55, 0.90\,\tau_i)$、`rewriteCooldown = 200` (10s) | `FRACTURE_RING`（ガラス破断＋心電図停止音＋亀裂リング） |
| **CRYSTALLIZE（結晶化：聖痕）** | $\lambda_{i\to j^*} \leftarrow \min(1.0, \lambda_{i\to j^*} + 0.25)$、`stigmaLevel = min(3, stigmaLevel + 1)`、$W_i \leftarrow \min(1.0, W_i + 0.12)$、$\tau_i \leftarrow \min(2.5, 1.20\,\tau_i)$、`rewriteCooldown = 300` (15s) | `CRYSTALLIZE_STIGMA`（淡い輪・結晶化音） |

両分岐とも共通で `crisisAcc = 0`、`rewardFreeze = 20`、`lambdaEval = lambda`、`xPrev = x`、`xOtherPrev = x` を同期する。

### 2.7 1ステップ更新 擬似コード

```text
function updateMob(mob, dtSec, tick):
    lod = computeLod(mob)
    if lod == LOD3: return
    if mob.rewriteCooldown > 0: mob.rewriteCooldown -= (dtSec * 20)
    if mob.rewardFreeze > 0:    mob.rewardFreeze    -= (dtSec * 20)

    // 1. x_i, c_i 更新（イベントバッファ消費・減衰）
    mob.x = clamp01(0.50*hpDeficit(mob) + 0.30*mob.threat + 0.20*fatigue(mob) + 0.85*beacon(mob))
    mob.c = clamp01(mob.c * exp(-dtSec / 5.0) + mob.pendingCuriosity)
    mob.pendingCuriosity = 0

    // 2. 近傍候補収集 (LOD2はスキップ)
    commonMask = 0
    if lod <= LOD1:
        candidates = spatialGrid.queryUpTo(mob, radius=16, maxCount=16)
        commonMask = syncTopKAndMarkSeen(mob, candidates, cap=(lod==LOD0 ? 8 : 4))

    // 3. 一手固定報酬 r_i と RPE δ_i
    if mob.rewardFreeze > 0:
        r = 0
    else:
        r_x = 1.40 * (mob.xPrev - mob.x)
        r_l = 0
        for k in 0..mob.count-1:
            if (commonMask & (1 << k)) != 0:
                r_l += 0.80 * mob.lambdaEval[k] * (mob.xOtherPrev[k] - mob.xOtherCurr[k])
        r_c = 0.15 * max(0, mob.cPrev - mob.c)
        r = clamp(r_x + r_l + r_c, -1, 1)

    delta = clamp(r - mob.rAvg, -1, 1)
    mob.rAvg = 0.85 * mob.rAvg + 0.15 * r

    // 4. 三因子学習による λ 更新
    decayE = exp(-dtSec / 6.0)
    for k in 0..mob.count-1:
        mob.eTrace[k] *= decayE
        l0 = baselineLambda(mob, k)
        dL = 0.22 * delta * mob.eTrace[k] + 0.50 * mob.directCredit[k] - 0.002 * (mob.lambda[k] - l0)
        mob.lambda[k] = clamp(mob.lambda[k] + dL, -1, 1)
        mob.directCredit[k] = 0

    // 5. 自己書き換え判定
    if mob.rewriteCooldown <= 0 and lod <= LOD1:
        trySelfRewrite(mob, dtSec)

    // 6. スナップショット同期 (必ず手順5の後)
    mob.xPrev = mob.x
    mob.cPrev = mob.c
    for k in 0..mob.count-1:
        mob.lambdaEval[k] = mob.lambda[k]
        mob.xOtherPrev[k] = mob.xOtherCurr[k]

    // 7. 抽象行動コマンド選出 (ヒステリシス +0.12 / dwell >= 20 ticks)
    selectIntentCommand(mob, dtSec)
```

---

## 3. 個体分類（Soul Archetypes）

原典 [RESEARCH_DIRECTIVE.md](https://github.com/johukku/fluctlight-lab/blob/main/RESEARCH_DIRECTIVE.md) の「思いやりの4水準・5分類」を、ゲーム内の観測ログおよび `Fluctlight Vision` の診断タグとして可視化する。

| 分類 | 内部条件（簡易判定） | 観測上のふるまい | ゲーム内タグ色 |
| :--- | :--- | :--- | :--- |
| **アリス型** | 最大 $\lambda > 0.35$ かつ `PROTECT_ALLY` / 援助行動実績あり | 他者の苦痛を感じ取り、身を削って守る（結晶化候補） | シアン / 金 |
| **義務型** | 主観的 $\lambda \approx 0$ だがバニラ等の援助・護衛行動を継続 | 感情結合は薄いが、役割として保護行動をとる | 白銀 |
| **隠れクィネラ** | 名目上 $\lambda > 0.30$ だが、危機時に行動へ反映されない（`FLEE` / 無行動） | 表面上は親愛を示しつつ、実際には見捨てる | 淡紫 / 点滅 |
| **クィネラ型** | 全対象で $|\lambda| \le 0.25$、援助実績なし | 完全に自己利益・無関心のみで動く | 灰色 |
| **悪意型** | 最大負結合 $\lambda < -0.30$ かつ `STALK_AND_BETRAY` / 不要な加害実績あり | 他人の欠乏 $x_j$ 上昇を報酬として狙い撃つ | 黒赤 |

※さらに危機中の保持（`stigmaLevel > 0`）を達成したアリス型には **`[PRESERVED]`（誘惑テスト合格）** 刻印を付与する。

---

## 4. AIアーキテクチャ＆プラットフォーム戦略

### 4.1 共通抽象コマンド（`IntentCommand`）
各スコアを算出し、現在のコマンドにヒステリシス `+0.12` と最小滞留時間 `cmdDwell >= 20 ticks` を課す（`FLEE` 緊急割込と `FRACTURE` 直後は即時切替）。

| コマンド | 算出スコア（有効条件） |
| :--- | :--- |
| `FLEE` | $1.15\,x_i + 0.35\,d_{\text{threat}}$（$x_i \ge 0.72 \land$ `stigmaLevel == 0`、または HP $< 20\%$） |
| `PROTECT_ALLY` | $\max_{j: \lambda_{i\to j} > 0.35} \big(\lambda_{i\to j} \cdot x_j\big) \cdot (0.6 + 0.6\,W_i)$（味方苦痛 $x_j > 0.35$） |
| `STALK_AND_BETRAY` | $\max_{j: \lambda_{i\to j} < -0.30} \big(|\lambda_{i\to j}| \cdot (0.5 + 0.5\,x_j)\big) + 0.15\cdot \mathbb{I}[\text{fractureCount}>0]$ |
| `SHARE_OR_APPROACH` | $\max_{j: \lambda_{i\to j} > 0.25} \big(0.7\,\lambda_{i\to j} \cdot (1 - 0.5\,x_i)\big)$（距離 $3\text{–}16\text{ m}$） |
| `INVESTIGATE_CURIOSITY` | $0.85\,c_i \cdot (1 - 0.6\,x_i)$（$c_i > 0.35$ かつ自己危険低） |
| `VANILLA_DEFAULT` | 定数 `0.38`（フォールバック） |

### 4.2 Java版（1.21.1）の2層AIアダプタ構成
Java版は **古典的AI（`GoalSelector`）** と **新世代AI（`Brain`）** が混在するため、数理コアから両者へ変換する2層設計にする。

```mermaid
flowchart LR
    Core["Fluctlight Core (10 tick更新: x, c, λ[8], A, W)"] --> Cmd["IntentCommand 選出 (ヒステリシス + Dwell)"]
    Cmd --> GoalAdapter["GoalSelector アダプタ (priority 0 オーバーライドGoal)"]
    Cmd --> BrainAdapter["Brain アダプタ (Memory & Activity 注入)"]
    Cmd --> FailSafe["フェイルセーフ (Mob#tick / MoveControl / setTarget)"]
    Core --> Sync["差分パケット同期"]
    Sync --> Vision["Fluctlight Vision (張力糸 / 破断演出 / HUD)"]
```

- **独自AI・他Mod Mob対策**：`super.customServerAiStep()` を呼ばないMobに備え、`Mob#tick()` / `setTarget()` / `MoveControl` でのフックをフェイルセーフとして設ける。
- **統合版（Bedrock / Switch）への将来展開方針**：統合版はバニラEntity JSONが丸ごと置換になり競合地獄・経路探索API欠如・線描画API欠如のため、「全Mob魔改造」は行わない。Java版でIPとバズを確立したのち、**「専用カスタムMob＋実験ワールド＋軽量ローカル数理コア」** へ再設計してマーケットプレイス展開する。

---

## 5. MVP 機能仕様（最速でバズる最小構成）

最初のリリースは以下の **3本柱のみ** に絞り、10〜15秒の動画で鳥肌が立つ体験を最速で届ける。

### 5.1 Fluctlight Vision（全Mob可視化）
専用ゴーグル装備またはキー長押しで、低彩度暗転＋発光ベクターの「魂の配線図」ビューへ切り替わる。
- **張力糸（Synaptic Tether）**：$\lambda$ を3Dベジェ曲線で描画。
  - $\lambda > 0$（保護・思いやり）：シアン／金の光糸。相手の $x_j$ 上昇に合わせて振動・脈動。
  - $\lambda \approx 0$（無関心）：非表示（孤立が視覚的に際立つ）。
  - $\lambda < 0$（敵意・加虐）：黒赤のトゲ線。相手の $x_j$ 上昇に合わせて太く・明るく脈動。
- **自己書き換え演出**：
  - `FRACTURE`：ガラス破断音＋心電図停止音＋光糸が物理的に千切れる＋胸コアに**亀裂リング**刻印。
  - `CRYSTALLIZE`：静かな共鳴音＋胸コアが淡く**結晶化（聖痕）**。
- **最小HUD**：頭上にうるさいHPバーは出さず、胸コア色（欠乏 $x_i$）と頭上の小さな `λ +0.84` / `λ -0.92`（＋任意で個体分類タグ）のみ表示。

### 5.2 精神干渉ツール（MVP 2種）
1. **`λ-Injector`（共感メス）**：2体のMob（またはプレイヤー↔Mob）を接続・選択し、$\lambda$ を強制変更（増幅／反転／切断）。**恒久固定は不可**で、その後の経験や危機でMobが自ら書き換える余地を残す。
2. **`Deprivation Beacon`（欠乏ビーコン）**：設置範囲内のMobに擬似欠乏 $d_{\text{beacon}}$ を連続付与する装置。*「誰が最初に思いやりを捨て、誰が最後まで保つか」* の倫理ストレステストを簡単に再現できる。

*(Post-MVP候補：`Memory Anchor` 記録クリスタル／トラウマ移植、`Anomaly Prism` 好奇心の餌、CSV実験ログエクスポート)*

### 5.3 代表Mobでの創発ドラマ例
- **クリーパー**：高い $\lambda > 0$ を持つ個体が仲間の危機を見て敵に突撃したり、逆に裏切り反転してプレイヤーを狙う。
- **村人**：飢餓や襲撃で1人だけ自己書き換えを起こし、昼は取引画面のまま夜にゾンビを招き入れる「隠れサイコパス」が発生。
- **狼**：無条件の忠誠を廃止。見殺しや虐待の蓄積で糸を切り、飼い主が瀕死になった瞬間に襲いかかる。
- **エンダーマン**：孤独（$\lambda \approx 0$）と高好奇心。視線＝予測誤差スパイク。好奇心に付き合うと微弱な $\lambda > 0$ が芽生える。
- **ウォーデン**：極大欠乏 $x_i$ と騒音予測誤差に苛まれる個体。静寂を保ち干渉を続けることで稀に正の $\lambda$ が生まれるエンドコンテンツ。

---

## 6. パフォーマンス＆クライアント同期仕様

目標：**周囲100体同時稼働で合計 `< 0.5 ms / tick`（1 tick = 50 ms の1%以下）**。

| 距離LOD | プレイヤー距離 $d$ | 更新間隔 | Top-$K$ 上限 | 近傍探索・描画 |
| :--- | :--- | :--- | :--- | :--- |
| `LOD0` | $d \le 24\text{ m}$ | 10 tick | $K = 8$ | フル更新・全演出（張力糸・破断・聖痕） |
| `LOD1` | $24 < d \le 48\text{ m}$ | 20 tick | $K = 4$ | 更新あり・軽量演出のみ |
| `LOD2` | $48 < d \le 96\text{ m}$ | 40 tick | 維持のみ | 近傍探索スキップ（$x, c, e$ の自然減衰のみ） |
| `LOD3` | $d > 96\text{ m}$ | 停止 | — | CPU負荷 0 |

- **空間ハッシュ**：`8×8×8` ブロック単位のバケットを10 tickごとに再構築。半径 `16 m` 以内・最大 `MAX_CANDIDATES = 16` 体で打ち切り。
- **ゼロアロケーション**：更新ループ内で `ArrayList` / `HashMap` / `Optional` / Stream を一切使わず、サーバースレッド専用の作業バッファを再利用。
- **アンロード/死亡処理**：`entity.isRemoved()` やチャンクアンロード時は即座に `seenFlags` / $N_i^{\text{common}}$ から除外し、偽報酬を防ぐ。
- **差分パケット同期**：サーバーから周辺クライアントへは、状態変化閾値（例：$|\Delta \lambda| \ge 0.03$ またはイベント発火時）を超えたエッジとコア値のみ差分送信する。

---

## 7. 収益化・バズ戦略（MVP〜マネタイズ）

### バズの起点：「機能紹介」ではなく「15〜45秒の実験動画」
英語圏を最初から意識し、UI文字を減らして **`λ` の数値・色・音・行動だけ** で伝わるショート動画を X / YouTube Shorts / TikTok に投下する。
- *「狼10匹を極限まで飢えさせた結果、最後の1匹だけが見せた行動」*
- *「村人の『思いやり』を可視化したら、1人だけ赤い糸のヤバい奴がいた」*
- *「100日間、クリーパーに優しくし続けた結果」*

### 段階的マネタイズロードマップ
1. **Phase 1（拡散＆初期キャッシュ）**：
   - Java版MVPを **Modrinth / CurseForge** で無料公開（ダウンロード収益＋サーバーアフィリエイト）。
   - **Patreon / Ko-fi** で月額支援向け特典（実験室プリセット、CSV/時系列ログ出力、相関グラフHUD、先行ビルド）。
2. **Phase 2（高単価収益）**：
   - 国内外YouTuber / 配信者向けの **「100日企画用カスタム版」**・受託制作。
3. **Phase 3（最大市場へ横展開）**：
   - バズ実績と軽量数理モデルを武器に、**統合版（Bedrock）Marketplace 向けアドオン/ワールド**（専用Mob＋実験施設）を販売。または `fluctlight-lab` と連動した単体インディーゲーム化。

---

## 8. 開発承認・次アクション

本仕様書に問題なければ、次は **`C:\Users\DRAGON\.gemini\antigravity\scratch\fluctlight-mc`** にプロジェクトをスキャフォールドし、以下の順でMVP実装を進める。

1. `FluctlightCore`（状態配列・Top-$K$・一手固定報酬・三因子学習・自己書き換え）＋単体テスト（Reward Hacking非発生・数値発散ゼロ・破断/結晶化確率分布を検証）
2. `IntentCommand` + `GoalSelector` / `Brain` アダプタ（Mixin）
3. 差分同期パケット + `Fluctlight Vision`（張力糸・破断音・亀裂リング・聖痕）
4. `λ-Injector` & `Deprivation Beacon` アイテム/ブロック実装
