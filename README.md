# 烤太久（Cooking Too Long）

Fabric 1.21.1 服务端模组，基于 [Campfire Keeps Food](https://github.com/emberbocor/campfirekeepsfood)（MIT，Copyright (c) 2026 Ember Bocor）1.1.0 的分支。

- modid：`cooktoolong`　包名：`com.cooktoolong`
- 构建产物：`fabric/build/libs/cooktoolong-fabric-1.21-1.21.1-<version>.jar`（不打包任何配置库）
- 图标：128×128 PNG（jar 内 `assets/cooktoolong/icon.png`），显示在模组列表 / Mod Menu 里

## 示例

营火上的食物熟了之后留在原处，空手右键一次取走一个（掉在地上）：

![Example 1](Image/Example%201.gif)

放太久会变成木炭（灵魂营火则是骨粉），槽位随即空出来：

![Example 2](Image/Example%202.gif)

## 行为

| # | 行为 | 说明 |
|---|---|---|
| 1 | 熟了不弹出来 | 熟食留在原槽位，不会被原版丢到地上 |
| 2 | 空手右键**取一个** | 一次只取一个，且**掉在地上**（不进背包），落在营火上方 |
| 2b | 取哪个 | 只取已熟的（生食不能取）；**离变碳最近的先取**（剩余时间最小），相同则按槽位顺序 |
| 3 | 放久变碳 | 熟了之后按下面的随机/定时规则变碳，槽位清空并弹出物品 |
| 3b | 灵魂营火 | 同样变碳，但弹出的是**骨粉** |

### 变碳时机（2.1.2 的核心）

`charcoalRandom = true`（默认）：**递增危险率**

- 如果食物还在，第 k 秒变成碳的概率 = k / 36；
- 第 1 秒 2.78%、第 6 秒约 10.7%（峰值）、第 36 秒 100%（必变）；
- 平均约 7.2 秒，中位数 6 秒，90% 在 12 秒内变完；
- 峰值在第 6 秒而不是第 36 秒——这是“前紧后松”的分布，越往后总体越少。

`charcoalRandom = false`：**没有随机**

- 烤熟后固定等 `charcoalRampSeconds`（默认 36）秒，到点必变，前后不差一 tick。

细节：

- 熄火（水/铲子/水桶）时计时暂停，重新点燃接着算；破坏营火照原版掉落。
- 随机值在“食物烤熟那一刻”摇一次并写进 NBT，重启/重载不会重摇。
- 弹出的物品是普通掉落物（5 分钟消失、会被下方漏斗吸走）。
- 服务端单装即可，纯净客户端能进服；不需要 Fabric API；与 Lithium 兼容。

## 变碳概率

`charcoalRandom = true`（默认）时，第 n 秒变碳的概率服从递增危险率（R = `charcoalRampSeconds`，默认 36）：

$$P_n = \left(2.77\% \times n\right) \prod_{k=1}^{n-1}\left(1 - 2.77\% \times k\right)$$

也就是「第 n 秒的危险率 2.77%·n」乘上「前 n−1 秒都没变」的生存概率。0–15 秒的数值：

| 秒 n | 第 n 秒变碳 P_n | 累计已变 |
|---:|---:|---:|
| 0 | 0.00% | 0.00% |
| 1 | 2.77% | 2.77% |
| 2 | 5.39% | 8.16% |
| 3 | 7.63% | 15.79% |
| 4 | 9.33% | 25.12% |
| 5 | 10.37% | 35.49% |
| 6 | 10.72% | 46.21% |
| 7 | 10.43% | 56.64% |
| 8 | 9.61% | 66.25% |
| 9 | 8.41% | 74.66% |
| 10 | 7.02% | 81.68% |
| 11 | 5.58% | 87.26% |
| 12 | 4.23% | 91.50% |
| 13 | 3.06% | 94.56% |
| 14 | 2.11% | 96.67% |
| 15 | 1.38% | 98.05% |

- 峰值在第 **6 秒（10.72%）**，不是第 36 秒；之后再缓慢下降。
- 累计到第 36 秒为 100%（第 36 秒危险率到达 100%），平均约 7.2 秒。
- 表中的 2.77% 是 1/36 的近似（精确值 2.7778%）；服务端实际按 k/36 计算，因此与表中数值最多相差约 0.03 个百分点。
- `charcoalRandom = false` 时没有随机：无论上表，食物固定在第 `charcoalRampSeconds` 秒变成碳。

## 命令

```
/cooktoolong reload      # 权限等级 2（OP）
/ctl reload              # 短别名
```

回显：`[Cooking Too Long] 配置已重载: charcoalRandom=true, charcoalRampSeconds=36, cookInStages=false, maxStages=8`

## 配置

```toml
# 熟食在点燃营火上再放（烹饪时长 × 这个倍数）→ 已废弃，见下
cookInStages = false
maxStages = 8

# 危险率爬坡长度（秒）：第 k 秒变碳概率 = k / R，第 R 秒 100%。0 = 关闭（食物一直留着）
charcoalRampSeconds = 36

# 是否随机：true = 上面的爬坡随机；false = 不随机，固定等 charcoalRampSeconds 秒
charcoalRandom = true
```

改完 `/ctl reload`，不用重启。

### 升级注意（从 2.0.x / 2.1.0）

- 删旧 jar，放新 jar，重启。
- 配置键变更两次：`charcoalAfterSeconds`（2.0.x）→ `charcoalMultiplier`（2.1.0）→ `charcoalRampSeconds` + `charcoalRandom`（2.1.1/2.1.2）。旧键会打一条 unknown option 警告并被忽略，需要手动改成新键。
- 旧存档里升级前就摆在营火上的熟食不会变碳，取下重放一次即可。

## 已实测（Fabric 1.21.1 + Lithium，Fabric + Lithium 0.15.1 / MC 1.21.1）

```
默认（random=true, ramp=36）6 个样本：120, 80, 140, 160, 140, 180 tick  ← 各不相同
random=false              6 个样本：720, 720, 720, 720, 720, 720 tick    ← 固定 36 秒
ramp=4, random=false      4 个样本：80, 80, 80, 80 tick
实际观测一次：20 tick 烹饪 + 80 tick 等待 → 5.0 秒后变碳             ← 与 1s + 4s 吻合
```

**没实测到的**：右键“取一个”的排序/掉落（需要真实玩家实体），请自测：营火放 3 块牛肉全熟后空手右键一下，只该掉 1 个、营火剩 2 个；生熟混放时生食始终不被取走。

## 构建

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
./gradlew :fabric:build
```

## 代码来源与声明

- **代码由 AI 编写**：本模组的新增功能与对上游代码的改造，均由 DeepSeek 模型在 DeepSeek Harness 中生成，随后在 Fabric 1.21.1 + Lithium 0.15.1 的真实专用服务器上做过行为、兼容性和性能实测。
- 基于 [Campfire Keeps Food](https://github.com/emberbocor/campfirekeepsfood)（MIT，Copyright (c) 2026 Ember Bocor）1.1.0，原作者的 MIT 许可与版权声明保留在 jar 内 `LICENSE_cooktoolong`。
- 本项目不提供任何担保；用于生产服务器前请自行评估、备份并测试。

## 许可

MIT。本分支的改动同样以 MIT 发布；上游部分的版权归 Ember Bocor 所有，许可全文见 jar 内 `LICENSE_cooktoolong`。
