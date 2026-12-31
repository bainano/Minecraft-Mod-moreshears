# 更多剪刀 · More Shears

给 Minecraft 增加木、石与全部原版矿物（铁除外）材质的剪刀。每种材质各有一把自己的剪刀、一张独立贴图，配方与原版铁剪刀完全同构（两种材料斜放），功能逻辑与原版剪刀一致。

煤炭与红石粉是松散物料，压不出刀刃，因此不收录；实际共 **10** 种材质。

支持 **Fabric** 与 **Forge** 两个加载器，当前版本面向 **Minecraft 26.4.1**。

![10 把剪刀](docs/preview.png)

> 上图为模组内全部 10 张物品贴图（透明底，每种材质单独绘制）。

## 剪刀一览

| 剪刀 | 物品 ID | 合成材料 | 耐久 |
| --- | --- | --- | --- |
| 木板剪刀 | `moreshears:wooden_shears` | 任意**两种不同**木板 | 118 |
| 石剪刀 | `moreshears:stone_shears` | 任意**两种不同**石头类方块 | 156 |
| 铜剪刀 | `moreshears:copper_shears` | 铜锭 ×2 | 190 |
| 金剪刀 | `moreshears:gold_shears` | 金锭 ×2 | 64 |
| 青金石剪刀 | `moreshears:lapis_shears` | 青金石 ×2 | 208 |
| 石英剪刀 | `moreshears:quartz_shears` | 下界石英 ×2 | 224 |
| 紫水晶剪刀 | `moreshears:amethyst_shears` | 紫水晶碎片 ×2 | 320 |
| 绿宝石剪刀 | `moreshears:emerald_shears` | 绿宝石 ×2 | 780 |
| 钻石剪刀 | `moreshears:diamond_shears` | 钻石 ×2 | 1100 |
| 下界合金剪刀 | `moreshears:netherite_shears` | 下界合金锭 ×2 | 1560 |

## 配方

和原版铁剪刀一模一样：两种材料各占一格、斜着放，`/` 与 `\` 两个方向都认。

```
. #        # .
# .         . #
```

* **木板 / 石头**：材料来自物品标签（`#minecraft:planks` 与 `#moreshears:shears_materials/stone`），标签内任意两种**不同**材料即可；同种材料、横着放都合不出来。
* **矿物**：每种矿物各有一把独立剪刀，必须用同一种矿物的两个材料（铜锭 + 钻石合不出剪刀）。
* 石头类材料包含原石、圆石、深板岩、凝灰岩、花岗岩、闪长岩、安山岩、黑石、玄武岩、下界岩、末地石等 21 种方块。
* 实现上是一个自定义配方类型 `moreshears:shears_crafting`，它**直接继承原版 `ShapedRecipe`**，只多了一个 `different_ingredients` 开关；配方 JSON 用原版的有序写法（`key` + `pattern`），因此配方书点一下就能按 2×2 斜放摆出来。原版 `minecraft:shears` 配方未被改动。

## 与原版剪刀一致的行为

所有新剪刀都继承原版的 `ShearsItem` 并挂上与铁剪刀相同的 `minecraft:tool`、`minecraft:dispense_behavior` 组件，因此剪羊毛、剪蘑菇牛、剪雪傀儡、剪铜傀儡、剪沼骸、剪蜂巢、剪蛛网、剪拴绳结、雕刻南瓜、剪树叶掉落等行为全部与铁剪刀一致，只有耐久度不同。

原版把 `is(Items.SHEARS)` 硬编码在了这些地方，两个加载器用各自的方式接入：

* **Fabric**：一个 `TypedInstance` mixin 让这些硬编码判定接纳本模组的剪刀；同时覆盖 `minecraft:tool/can_shear` 战利品谓词，保证剪树叶的掉落与铁剪刀相同。
* **Forge**：不需要 mixin。Forge 已把这些判定替换成 `ToolActions.SHEARS_HARVEST / SHEARS_CARVE / SHEARS_DIG`，继承 `ShearsItem` 即可自动生效。

## 版本

| 加载器 | 目标版本 | 依赖 |
| --- | --- | --- |
| Fabric | Minecraft 26.4.1 | Fabric Loader ≥ 0.20.1，Fabric API（26.4.1 版） |
| Forge | Minecraft 26.4.1 | Forge 68.0.4（声明范围 `[68,)`） |

26.x 起 Mojang 改用年份版本号，26.1 → 26.4 之间资源包/数据包格式号与 API 都有变动，因此每个 Minecraft 版本需要各自编译一次；本仓库默认配置锁定 26.4.1，切版本时改 `fabric/gradle.properties`（`minecraft_version`、`fabric_api_version`）与 `forge/gradle.properties`（`minecraft_version`、`forge_version`、`minecraft_version_range`），并重新跑一次自检。

## 下载

成品 jar 见 [Releases](https://github.com/bainano/Minecraft-Mod-moreshears/releases)：

| 文件 | 适用 |
| --- | --- |
| `moreshears-1.0.1.jar` | Fabric |
| `moreshears-forge-1.0.1.jar` | Forge |

放进 `mods/` 即可，客户端与服务端装同一个文件。

## 自检

两个加载器都内置了一条服务端指令，用来回归验证（无需进入游戏）：

```
/moreshears selftest
```

它会在专用服务器上跑完整一轮检查，当前 1316 项全部通过：

* 配方正例：每种材料的**全部组合** × 两种斜向，核对产物 ID；
* 配方负例：同种材料、两块木板横放、铜锭 + 钻石混搭，都必须合不出剪刀；
* 原版兼容：铁剪刀仍是两撮铁锭斜放出剪刀；`圆石 + 闪长岩` 仍按原版产出安山岩（原版优先，不抢原版配方）；
* 配方书摆放：对每种材质跑一遍原版的 `PlaceRecipeHelper`，核对点击配方后材料确实落在 2×2 的两个对角格（而不是被摆成一横排）；
* 真实界面合成：真的开一个背包 2×2 与合成台 3×3 界面，把材料放进格子，核对结果格出现对应剪刀；
* 物品属性：耐久度、`minecraft:tool`、发射器行为与原版剪刀一致，剪刀动作齐全；
* 实际使用：拿每把剪刀真的剪一只羊、雕一个南瓜，并核对只消耗 1 点耐久。

## 构建

需要 JDK 25（Minecraft 26.x 的运行版本）。

```bash
# Fabric
cd fabric
./gradlew build          # 产物：fabric/build/libs/moreshears-1.0.1.jar

# Forge
cd forge
./gradlew build          # 产物：forge/build/libs/moreshears-forge-1.0.1.jar
```

`forge` 的构建依赖 ForgeGradle 7 的 Mavenizer，首次构建会下载并反编译 Minecraft，耗时较长。

## 目录结构

```
fabric/    Fabric 版工程（源码、资源、自检指令）
forge/     Forge 版工程（与 Fabric 版共享同一套资源与玩法设计）
tools/     资源生成脚本
docs/      README 用图
```

`tools/gen_textures.py` 生成 10 张物品贴图：以原版 `shears.png` 的 8 色调色板为底图逐像素按材质重绘，再补少量点缀（铜绿、青金石金色点、钻石高光等）。`tools/gen_data.py` 生成模型、语言文件、配方、标签、进度与战利品谓词，`--loader` 参数区分两个加载器的差异。

## 许可证

MIT，见 [LICENSE](LICENSE)。
