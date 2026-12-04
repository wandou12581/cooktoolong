# 烤太久（Cooking Too Long）2.2.5

Fabric 1.21.1 服务端模组，基于 [Campfire Keeps Food](https://github.com/emberbocor/campfirekeepsfood)（MIT，Copyright (c) 2026 Ember Bocor）1.1.0 的分支。

- modid：`cooktoolong`　包名：`com.cooktoolong`
- jar：`cooktoolong-fabric-1.21-1.21.1-2.2.5.jar`，**52.9 KB**
- 依赖：**Fabric API**（服务端装即可，客户端原版可进）
- 配置：`config/cooktoolong/config.toml`
- 旧版本：`dist/old/` 保留 2.0.1 / 2.1.0 / 2.1.1 / 2.1.2 / 2.1.3 / 2.2.0 / 2.2.1 / 2.2.2 / 2.2.4

## 示例

营火上的食物熟了之后留在原处，空手右键一次取走一个（掉在地上）：

![Example 1](https://raw.githubusercontent.com/wandou12581/cooktoolong/2.0.0/Image/Example%201.gif)

放太久会变成木炭（灵魂营火则是骨粉），槽位随即空出来：

![Example 2](https://raw.githubusercontent.com/wandou12581/cooktoolong/2.0.0/Image/Example%202.gif)

## 交互规则

所有判断都在**右键那一下**，每 tick 零开销。优先级：黑名单 → 蹲下 → 手持物品分类。

| 手持 / 状态 | 站立 | 蹲下 |
|---|---|---|
| **空手** | 拿一个熟食；**营火点燃时会被烧 1 点**（火焰伤害，同踩营火） | 同左（照样烧） |
| **食物**（有营火配方） | 有空槽 → 原版放置；没空槽且有熟食 → 拿一个；没空槽且全生 → **挥手，无事发生** | 拿一个 |
| **打火石 / 火焰弹** | 已点燃 → 未熟的槽 **+200 tick**、已熟的槽**时钟 +2 秒**，并按点燃的规则消耗；熄灭或被水浸 → 原版点燃 | 拿一个 |
| **铲子** | 燃烧中 → 原版灭火；已熄灭 → 拿一个（没得拿也会挥手） | 拿一个 |
| **水桶** | 原版（浇水/熄灭） | 拿一个 |
| **方块物品** | **原版放置**（不参与拿取，绝不会出现隐形方块） | 原版放置 |
| **其它物品** | **有熟食就接管（拿一个）**；没熟食 → 原版 | 拿一个 |
| **黑名单里的物品** | **完全走原版**，且永远不能拿 | 同左（黑名单优先于蹲下） |

细节：

- “时钟 +2 秒”是把该槽的变炭计时往前推 2 秒，不是改百分比；溢出部分直接丢弃，不计入变炭计时。
- 打火石/火焰弹加速**没有冷却**：每次 +2 秒，平均 3–4 下就能把一份食物烧成炭（打火石 64 耐久 ≈ 60 多份）。
- 加速只对**已点燃且未被水浸**的营火生效。
- 取出的食物是**掉落物**，不进背包；灵魂营火变炭掉**骨粉**。

### 2.2.4 修复：方块不再参与拿取

原版客户端会在发包前本地预测放置（`ItemStack.useOn` → `BlockItem.place`），先扣数量、再在客户端放一个方块。之前服务端接管点击后，这个预测既没被撤销（隐形方块、可站空中），也没同步数量。

现在**方块物品一律走原版**（返回 PASS，不参与拿取），客户端和服务端都执行原版放置，预测与结果自然一致，隐形方块和数量问题一并消失。打火石/火焰弹仍然会被客户端预测消耗，所以模组接管点击后仍会给该玩家补发一次手持槽同步（`ClientboundContainerSetSlotPacket`）纠正耐久/数量。

## 成就

四个成就挂在原版「农牧业」下，**成树状**（`没熟` 是父节点，其余三个挂在它下面）：

```
农牧业
└── 没熟
    ├── 心急吃不了热豆腐
    ├── 熟透了
    └── 无情铁手
```

| 成就 | 条件 | 图标 |
|---|---|---|
| 没熟 | 普通营火上的熟食第一次变成木炭（父节点） | 木炭 |
| 心急吃不了热豆腐 | 用打火石或火焰弹把食物碳化 | 营火 |
| 熟透了 | 灵魂营火第一次产出骨粉 | 灵魂营火 |
| 无情铁手 | 带**抗火药水效果**或**火焰保护附魔**时空手取走熟食 | 烈焰粉 |

- 前两个与「心急」都记给**该营火最后一次交互**的玩家（取食、加速、点火都算）；该玩家不在线则跳过。
- 「心急」需要“加速之后确实变成了炭”，只是点一下没变不算。
- 「无情铁手」只认抗火药水效果或火焰保护附魔，其他保护类附魔/创造模式不算。

## 黑名单（数组 + 通配符 + 排除）

```toml
takeBlacklist = [
  "minecraft:flint_and_steel",
  "minecraft:*_bucket",
]
```

- 支持 `*`（任意长度，含空）和 `?`（单个字符）；匹配的是完整物品 ID，大小写不敏感。
- **以 `!` 开头的是例外：命中即允许拿取，优先级最高，与顺序无关。**

```toml
# 白名单写法：默认全禁，只有木棍能拿
takeBlacklist = [
  "*",
  "!minecraft:stick",
]
```

注意“排除优先”的后果：只要存在命中的 `!` 规则，后面针对同一物品的禁止规则就无效（会静默失效），所以改行为要删掉对应的 `!`，不能靠追加覆盖。

## 变炭机制

`charcoalRandom = true`（默认）：递增变炭率，第 k 秒变炭的概率 = k / 36，第 36 秒必变；平均约 7.2 秒，峰值在第 6 秒（10.72%）。

$$P_n = \left(0.0277 \times n\right) \prod_{k=1}^{n-1}\left(1 - 0.0277 \times k\right)$$

0–15 秒：

| 秒 n | P_n | 累计 |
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

`charcoalRandom = false`：固定等 `charcoalRampSeconds` 秒。

## 命令

```
/cooktoolong reload      # 权限等级 2（OP）
/ctl reload              # 短别名
```

回显：`[Cooking Too Long] 配置已重载: charcoalRandom=true, charcoalRampSeconds=36, cookInStages=false, maxStages=8, takeBlacklist=2 条`

## 配置

位置：`config/cooktoolong/config.toml`（2.2.1 起独立目录；注释为中文）

```toml
cookInStages = false
maxStages = 8
charcoalRampSeconds = 36
charcoalRandom = true
takeBlacklist = []
```

### 从 2.2.0 升级

- 启动时若发现旧的 `config/cooktoolong-server.toml` 且新文件不存在，会**自动复制**到 `config/cooktoolong/config.toml`，旧文件保留不动。
- 旧配置里的逗号串黑名单 `takeBlacklist = a, b` **不再兼容**，会被判为非法并告警忽略（等于空黑名单），需要手动改成数组格式。

## 安装

1. 服务器 `mods/` 放两个 jar：`cooktoolong-....jar` + **Fabric API**（`fabric-api-0.116.18+1.21.1.jar` 或更新）。
2. 客户端不用装，原版客户端可直接进服。
3. Fabric Loader ≥ 0.15.11，Minecraft 1.21 / 1.21.1，Java 21。

## 构建

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
$env:GRADLE_USER_HOME = "D:\minecraft-mod-dev\gradle-home"
gradle -p CKF-Charcoal :fabric:build
```

## 代码来源与声明

- **代码由 AI 编写**：本模组的新增功能与对上游代码的改造，均由 DeepSeek 模型在 DeepSeek Harness 中生成，随后在 Fabric 1.21.1 + Lithium 0.15.1 的真实专用服务器上做过行为、兼容性和性能实测。
- 基于 [Campfire Keeps Food](https://github.com/emberbocor/campfirekeepsfood)（MIT，Copyright (c) 2026 Ember Bocor）1.1.0，原作者的 MIT 许可与版权声明保留在 jar 内 `LICENSE_cooktoolong`。
- 本项目不提供任何担保；用于生产服务器前请自行评估、备份并测试。

## 许可

MIT。本分支的改动同样以 MIT 发布；上游部分的版权归 Ember Bocor 所有，许可全文见 jar 内 `LICENSE_cooktoolong`。
