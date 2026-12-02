# 🌾 Sovereign Seasons

*[Español](README.md) · [English](README.en.md) · 简体中文*

[![CI Pipeline](https://github.com/Consterna/sovereign-seasons/actions/workflows/ci.yml/badge.svg)](https://github.com/Consterna/sovereign-seasons/actions/workflows/ci.yml)
[![CodeQL Analysis](https://github.com/Consterna/sovereign-seasons/actions/workflows/codeql.yml/badge.svg)](https://github.com/Consterna/sovereign-seasons/actions/workflows/codeql.yml)
[![Secret Scanning](https://github.com/Consterna/sovereign-seasons/actions/workflows/secret-scanning.yml/badge.svg)](https://github.com/Consterna/sovereign-seasons/actions/workflows/secret-scanning.yml)
[![GitHub Release](https://img.shields.io/github/v/release/Consterna/sovereign-seasons?label=Release&color=blue)](https://github.com/Consterna/sovereign-seasons/releases)
[![Packages](https://img.shields.io/badge/Packages-GHCR%20%7C%20Maven-blue.svg)](https://github.com/Consterna/sovereign-seasons/pkgs/container/sovereign-seasons)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)
[![Security Policy](https://img.shields.io/badge/Security-Policy-brightgreen.svg)](SECURITY.md)
[![Java](https://img.shields.io/badge/Java-21%20Temurin-orange.svg)](https://adoptium.net/)
[![Platform](https://img.shields.io/badge/Minecraft-Paper%20%7C%20Folia%201.21.x-brightgreen.svg)](https://papermc.io)

适用于 Minecraft Paper/Folia 服务器（1.20.4–1.21.x+）的模块化季节气候生态系统，面向注重沉浸式生存与地缘政治玩法的社区，带来活跃的经济体系和真实的农业体验。

季节循环严格以 **Minecraft 游戏内天数**为单位，由世界刻（tick）换算而来（`24,000` 刻 = 1 天），与现实时间完全脱钩。这样，日子的流逝和玩家睡觉都会自然地影响世界的日历。

版本与变更的详细说明请参阅 [CHANGELOG.md](CHANGELOG.md)。

> **说明：** 下文链接的各模块 README 目前仅提供西班牙语版本。

### 🎯 设计理念：*vanilla+*
Sovereign Seasons 为游戏增加**难度与规划**，但不会把 Minecraft 变成另一款游戏。它并不想成为 TerraFirmaCraft 那样的*硬核*整合包，也不是 Vintage Story 那样的模拟器。我们希望玩家需要考虑季节：种什么、种在哪里、如何储存食物、如何保暖。所有这些都使用原版中已有的方案：用玻璃和火做温室，用地下和冰做地窖，用皮革御寒，用阴影或水来避暑。
- 不会有什么东西让你猝不及防地死去：默认情况下寒冷不会造成伤害，反季节作物生长更慢，但不会枯死。
- 每一项机制都可以配置，并且可以单独关闭。

---

## 🏛️ 模块化架构（5 个模块）

项目由 5 个专用模块组成：

| 模块 | 类型 | 说明 | 状态 |
|---|---|---|---|
| [**`sovereign-seasons-core`**](sovereign-seasons-core/README.md) | Paper/Folia 插件 | 核心引擎：游戏日历、冬季与温室、季节温度、适宜气候的作物、季节性降雨与动物、轻度寒冷/炎热、HUD 以及公共 API。 | **v1.1.0（173 项测试 / 100%）** |
| [**`sovereign-seasons-pantry`**](sovereign-seasons-pantry/README.md) | Paper/Folia 插件 | 食物随温度和季节腐败、冷藏地窖、冰箱、木桶、熏制、腐肉堆肥与提醒。 | **v1.0.0（44 项测试 / 100%）** |
| [**`sovereign-seasons-logistics`**](sovereign-seasons-logistics/README.md) | Paper/Folia 插件 | 季节性积雪与泥泞、道路、暴风雪、冰冻湖泊、散装箱与负重。 | **v1.0.0（30 项测试 / 100%）** |
| [**`sovereign-seasons-commerce`**](sovereign-seasons-commerce/README.md) | Paper/Folia 插件 | 以绿宝石和村民为基础的季节经济：按季节定价、流浪商人集市、拒收腐败食物，以及批量收购箱子。 | **v1.0.0（20 项测试 / 100%）** |
| [**`sovereign-seasons-resourcepack`**](sovereign-seasons-resourcepack/README.md) | Paper/Folia 插件 + 资源包 | 随季节变化的草与树叶颜色、箱子的专属模型和季节图标；由插件托管并发送资源包。 | **v1.0.0（20 项测试 / 100%）** |

---

## ❄️ 核心冬季与温室机制（`core`）

在**冬季（`WINTER`）**：
1. **作物暂停生长：** 所有露天作物（`BlockGrowEvent`、`BlockSpreadEvent`、`StructureGrowEvent`）因冻结而停止生长。
2. **枯萎（5–10%）：** 无保护的作物在尝试进入下一生长阶段时，有可配置的概率（默认 `8%`，范围 `5–10%`）枯萎并变成枯死灌木（`DEAD_BUSH`）。
3. **禁用骨粉：** 冬季会取消在露天作物和树苗（包括杜鹃花）上手动使用骨粉施肥。
4. **有效温室：**
   - **垂直玻璃屋顶：** 向上直线检测（最多 `16` 格），中间不能有实心阻挡物（包括台阶、楼梯或墙），可识别普通玻璃、染色玻璃或玻璃板。
   - **点燃的热源：** 在立方体半径（`4` 格）内检测点燃的篝火（未被水淹没）、点燃的熔炉、火把、岩浆、灯笼或岩浆块。
   - **冰雪防护：** 冬季，有效温室内的水不会结冰，也不会积雪层（`prevent-freeze-and-snow: true`）。
   - **高性能 LRU 空间缓存：** 位置判定结果存放在带有存活时间（TTL `30s`）的 Guava LRU 缓存中，并在玻璃或热源方块被破坏或放置、爆炸、活塞、桶、岩浆炼药锅、熔炉燃烧时响应式失效，世界卸载时（`WorldUnloadEvent`）也会清除。这样可避免内存泄漏以及重复扫描造成的卡顿。

---

## 🌱 季节性自然（`core`）

- **每种作物的适宜气候：** 每种作物都有适宜生长的季节和理想的温度区间。温度由生物群系和季节共同决定。
  - 马铃薯、胡萝卜和甜菜根偏好温和的寒冷。
  - 小麦偏好温和的气候。
  - 西瓜、可可豆、甘蔗和仙人掌偏好炎热。
  - 超出适宜季节或气候时，生长更慢，但绝不会因此枯死。
  - 温室无视季节和气候，地下农场无视季节。
- **季节性降雨：** 夏季更干燥，并且通过命令更改天气永远不会被拦截。
- **动物：**
  - 春季，繁殖动物可能产下双胞胎。
  - 冬季，在寒冷地区，会生成*流浪者*而不是骷髅。
  - 夏季，在炎热地区，会生成*尸壳*而不是僵尸。

## 🌡️ 轻度寒冷与炎热（`core`）

- **寒冷**（冰冻区域、暴露在户外）：视觉霜冻效果和缓慢，默认**不造成伤害**。穿戴*一件皮革装备*即可保护，与细雪的规则相同，附近有火或火把也可以。
- **炎热**（炎热区域、白天且处于阳光下）：饥饿略微加快。阴影、水或防火效果可以保护你。

## 🍲 食物保存（`pantry`）

- **季节性腐败：** 易腐食物的保质期以游戏内天数计算，高温（夏季、沙漠、下界）会加快腐败，低温则会减缓。
- **地窖与冰箱：** 没有天空光的地下容器和被冰包围的容器能大幅延长食物保存时间。
- **熏制：** 从烟熏炉里取出的食物会带上`熏制`标记，保质期延长四倍。
- **木桶：** 比箱子保存得更好（×0.75）。
- **堆肥：** 腐肉可以放入堆肥桶。
- **提醒：** 背包里的食物即将变质时会收到提醒。
- **腐败：** 变质的食物会造成*饥饿*，完全腐烂后变成腐肉。
- 机制、命令（`/pantry`）和配置请参阅 [sovereign-seasons-pantry/README.md](sovereign-seasons-pantry/README.md)。

---

## 📦 运输与移动（`logistics`）

- **积雪与泥泞：** 积雪和泥泞（春秋下雨时）会减慢玩家和坐骑的速度。皮革靴子和皮革马铠可抵御积雪。
- **道路：** 土径、沙砾、圆石、砖块、木板或混凝土可消除薄雪和泥泞，并加快坐骑速度。冬季需要清除厚雪。
- **暴风雪：** 在冰冻区域的露天下雪时移动变慢，不造成伤害。躲进遮蔽处即可免除。
- **冰冻湖泊：** 冬季静止的水面会结冰，形成冰上通道。春季只有由插件放置的冰会融化。
- **散装箱：** 潜行并手持 9 份作物对空气右键即可打包。配合 Pantry，箱内的食物保质期延长一倍。
- **负重**（可选）：携带过多会减慢速度。骡子、羊驼和矿车不计入。
- 请参阅 [sovereign-seasons-logistics/README.md](sovereign-seasons-logistics/README.md)。

---

## 💰 季节经济（`commerce`）

- **无需经济插件：** 像原版一样，用绿宝石和村民交易。
- **按季节定价：** 作物在当季充裕，冬季稀缺。原本 22 根胡萝卜换一颗绿宝石的农民，收获季会要 28 根，冬季只要 16 根，并用删除线显示原价。羊毛、煤炭和鱼在冬季更值钱，肉类在秋季充裕。关闭交易界面后，价格调整随之消失。
- **流浪商人集市：** 春季卖种子，夏季卖用于地窖的冰，秋季卖抵御积雪的皮革，冬季卖用于温室的篝火和玻璃。
- **配合 Pantry：** 村民会拒收正在腐败的食物。
- **配合 Logistics：** 潜行并手持箱子时，村民会批量收购（+15%），每日有数量上限。
- 请参阅 [sovereign-seasons-commerce/README.md](sovereign-seasons-commerce/README.md)。

---

## 🎨 季节资源包（`resourcepack`）

- **按季节变色：** 春季草和树叶更鲜亮，秋季呈金色、橙色和红色，冬季暗淡。夏季使用正常颜色。季节变化时只替换这一个资源包。
- **Logistics 箱子的专属模型**，以及标题、时钟和 BossBar 中的**季节图标**（花、太阳、树叶、雪花），仅对已加载资源包的玩家显示。
- **无需配置：** 插件通过自带的极简 HTTP 服务器（端口 8163）托管资源包，并在玩家加入时发送。玩家可自由选择是否使用，拒绝后不会再次询问。
- 同一个资源包适用于 **1.20.4 到 26.3**，并已用游戏的真实读取器验证。
- 请参阅 [sovereign-seasons-resourcepack/README.md](sovereign-seasons-resourcepack/README.md)。

---

## 🕹️ 命令

- `/season` 或 `/season info [世界]`：显示当前季节、季节内第几天、百分比进度条、年份，以及玩家是否受温室保护（权限 `sovereignseasons.command.info`）。
- `/season hud`：开启或关闭显示季节、天数、年份和温度的 BossBar（权限 `sovereignseasons.command.hud`）。使用**时钟**（右键）时，日期会显示在动作栏。
- `/season greenhouse`：对当前方块进行全面诊断（玻璃屋顶是否有效、距离、热源和缓存状态；权限 `sovereignseasons.command.greenhouse`）。
- `/season set <spring|summer|autumn|winter> [世界]`：立即更改世界的季节（权限 `sovereignseasons.admin`）。
- `/season setday <天数> [世界]`：修改当前季节的天数，并校验范围 `1..daysPerSeason`（权限 `sovereignseasons.admin`）。
- `/season stats`：显示空间缓存的实时统计（命中、未命中、大小和命中率）。
- `/season reload`：重新加载 `config.yml` 并清空温室缓存。
- `/pantry`、`/logistics`（别名 `/carga`）、`/commerce`（别名 `/mercado`）和 `/seasonpack`（别名 `/texturas`）：请参阅各模块的 README。

---

## 🖥️ 服务器安装

| 要求 | 详情 |
|---|---|
| 软件 | **Paper 1.20.4 – 26.3** 或 **Folia**。已在真实服务器验证：Paper **1.21.11** 和 **26.1.2**（全部游戏内测试）以及 **26.3**（冒烟测试）。 |
| Java | Paper 1.21.x 需要 21 或更高版本；Paper 26.x 需要 **25**（这是 Paper 的要求，不是插件的要求）。 |
| 插件 | `sovereign-seasons-core-1.1.0.jar`（必需）。`sovereign-seasons-pantry-1.0.0.jar`、`sovereign-seasons-logistics-1.0.0.jar`、`sovereign-seasons-commerce-1.0.0.jar` 和 `sovereign-seasons-resourcepack-1.0.0.jar`（可选，相互独立；需要 Core 1.1.0+）。组合使用时彼此互补：Logistics 的箱子保留 Pantry 的新鲜度，Commerce 拒收腐败食物并批量收购箱子，资源包负责绘制箱子和各个季节的颜色。 |
| 可选 | [PlaceholderAPI](https://github.com/PlaceholderAPI/PlaceholderAPI) 2.10+（已用 2.12.3 验证），提供 `%sovereignseasons_season%`、`_subseason`、`_day`、`_days_per_season`、`_year`、`_progress`、`_temperature` 和 `_band`。 |

1. 将 JAR 文件复制到服务器的 `plugins/` 文件夹并重启服务器（不要使用 `/reload`）。
2. 编辑 `plugins/SovereignSeasons-Core/config.yml`：在 `calendar.enabled-worlds` 中添加你的世界，并调整季节时长。
3. 如需修改食物的保质期，编辑 `plugins/SovereignSeasons-Pantry/config.yml`。
4. 使用 `/season reload` 和 `/pantry reload` 应用更改。周期性任务的间隔需要重启服务器才能生效。

无需其他依赖：FoliaLib 已内置，并在每个 JAR 中重定位。

---

## 🛠️ 构建与测试

项目使用 Java 21 和独立的 Gradle Wrapper：

```bash
# 运行全部单元测试（287 项自动化测试：173 core + 44 pantry + 30 logistics + 20 commerce + 20 resourcepack）
./gradlew test

# 构建包含重定位依赖的最终产物
./gradlew shadowJar
```

此外还有使用本地 Paper 服务器和机器人（Mineflayer）的**真实游戏内测试**，无需 Docker：共 103 项检查（core、pantry、logistics、commerce、资源包、自然降雨和生物生成），已在 Paper 1.21.11 和 26.1.2 上验证。请参阅 [tools/e2e/README.md](tools/e2e/README.md)；如需用自己的客户端检查视觉效果，请参阅 [tools/e2e/MANUAL_CHECKS.md](tools/e2e/MANUAL_CHECKS.md)。

构建产物将生成在：
- `sovereign-seasons-core/build/libs/sovereign-seasons-core-1.1.0.jar`
- `sovereign-seasons-pantry/build/libs/sovereign-seasons-pantry-1.0.0.jar`
- `sovereign-seasons-logistics/build/libs/sovereign-seasons-logistics-1.0.0.jar`
- `sovereign-seasons-commerce/build/libs/sovereign-seasons-commerce-1.0.0.jar`
- `sovereign-seasons-resourcepack/build/libs/sovereign-seasons-resourcepack-1.0.0.jar`（以及每个资源包的 zip，位于 `sovereign-seasons-resourcepack/build/packs/`）

---

## 🐳 使用 Docker 部署与测试（Paper 1.21.x）

仓库完整支持部署容器化的 Paper 1.21.x 服务器，预装 `sovereign-seasons-core` 和 `sovereign-seasons-pantry` 插件，并使用 Aikar 优化的 JVM 参数：

### 快速开始（多阶段 Dockerfile）

```bash
# 构建镜像并在后台启动 Paper 服务器
docker compose up -d

# 持续查看服务器控制台日志
docker compose logs -f

# 进入 Minecraft 服务器的交互式控制台
docker attach sovereign-seasons-paper
# （退出控制台而不停止服务器：先按 Ctrl + P，再按 Ctrl + Q）

# 安全地停止服务器
docker compose down
```

### 来自 GitHub Container Registry（GHCR）的预构建镜像

你也可以直接运行 GitHub Packages 上发布的官方镜像，无需本地构建：

```bash
# 拉取并运行公共容器镜像
docker run -d --name sovereign-seasons-paper \
  -p 25565:25565 \
  -e EULA=true \
  -v ./docker/data:/server/data \
  ghcr.io/consterna/sovereign-seasons:1.0.0
```

### 使用社区镜像（`itzg/minecraft-server`）的备选配置

如果你更愿意使用社区镜像 `itzg/minecraft-server:java21`，并挂载本地已构建的 JAR：

```bash
# 先构建 shaded JAR
./gradlew shadowJar

# 使用 itzg 配置启动服务器
docker compose --profile itzg up -d
```

### 可配置的环境变量

| 变量 | 默认值 | 说明 |
|---|---|---|
| `EULA` | `true`（compose 中） | 是否接受 Mojang 的最终用户许可协议（EULA）。 |
| `MEMORY` | `2G` | 分配给 JVM 的内存（`-Xms` 和 `-Xmx`）。 |
| `MINECRAFT_VERSION` | `1.21.11` | 自动下载并运行的 Paper 版本。 |
| `SERVER_PORT` | `25565` | Minecraft 服务器对外暴露的端口。 |

世界数据、插件配置和日志会保存在本地的 `./docker/data` 目录中。

---

## 📜 治理、知识产权与安全

- **许可证：** 以 **GNU 通用公共许可证 v3.0（GPL-3.0）** 发布。详情请参阅 [LICENSE](LICENSE)。
- **法律声明与版权：** 关于作者归属、商标政策、反抄袭要求以及 Mojang AB 商标免责声明，请参阅 [NOTICE](NOTICE) 和 [COPYRIGHT](COPYRIGHT)。
- **贡献指南：** 关于代码规范、测试、DCO（开发者原创证明）以及分叉/更名政策，请参阅 [CONTRIBUTING.md](CONTRIBUTING.md)。
- **安全与 SAST 分析：** 关于协调漏洞披露政策以及 CodeQL 持续分析集成，请参阅 [SECURITY.md](SECURITY.md)。
- **支持：** 想知道在哪里寻求帮助，请参阅 [SUPPORT.md](SUPPORT.md)。
- **行为准则：** 社区行为规范请参阅 [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)。
