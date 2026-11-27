# EntityDetection 简体中文版

查找实体、掉落物或方块实体密集的已加载区块，按数量排序，并点击结果传送现场查看。

本仓库是 [Minebench/EntityDetection](https://github.com/Minebench/EntityDetection) 的中文 fork，由 ColdTearsYY 维护。原作者 Phoenix616，许可证仍为 MPL-2.0。[上游英文说明](README.en.md)。

## 安装与更新

从 [本仓库 Releases](https://github.com/ColdTearsYY/EntityDetection/releases) 下载中文版 JAR。完整关闭服务器，将其放入 `plugins`，移走旧版 EntityDetection JAR，再启动服务器。同名插件只保留一个版本。

需要 Paper 或 Folia 及其衍生服务端，无必需前置插件。`WorldGuard 7` 为可选联动。本 fork 保留 `folia-supported: true`，当前 26.3 实测环境为工作区 Lophine/Folia 26.3-992；详细覆盖范围见 [验证记录](docs/validation-26.3.md)。

## 常用命令

| 命令 | 用途 |
| --- | --- |
| `/detect` | 查看中文帮助 |
| `/detect search` | 默认搜索怪物 |
| `/detect search monster` | 搜索怪物密集的区块 |
| `/detect search passive` | 搜索动物、村民等友好生物 |
| `/detect search item` | 查找掉落物堆积的区块；旧版可使用 `dropped_item` |
| `/detect search experience_orb` | 查找经验球堆积 |
| `/detect search villager` | 查找村民繁殖机或交易区 |
| `/detect search hopper` | 查找漏斗密集的区块 |
| `/detect search tile` | 搜索漏斗、箱子等方块实体 |
| `/detect search entity` | 搜索所有实体 |
| `/detect search all` | 合并统计实体与方块实体 |
| `/detect search item experience_orb` | 同时搜索多种类型 |
| `/detect search --regions monster` | 按 WorldGuard 领地区域汇总 |
| `/detect list` | 重新查看上次结果 |
| `/detect list 2` | 查看第 2 页 |
| `/detect list 1 hopper` | 查看之前保存的漏斗搜索结果 |
| `/detect tp 1` | 传送到第 1 项结果；仅玩家可用 |
| `/detect stop` | 停止当前搜索 |

命令参数保留英文 ID，显示名称为中文。`misc` 代表掉落物、船、矿车及投射物等杂项实体；`block` 代表盔甲架、展示框、画等装饰实体，`tile` 才是方块实体。结果中的坐标为 **区块坐标**，可点击行传送。

**扫描只统计已加载的实体和区块，不能用来查找从未加载或当前已卸载的农场。** 掉落物数量指 Item 实体数；一堆 64 个圆石通常计为一个实体，本版不按物品材质或堆叠件数细分，也没有自动清理功能。

## 中文与配置

首次启动后生成 `plugins/EntityDetection/config.yml`：

```yaml
language: zh_cn
use-player-locale: false
```

默认玩家与控制台都用中文。改为 `language: en` 可切换英文；将 `use-player-locale` 设为 `true` 可跟随玩家客户端语言，缺少对应语言时使用默认语言。上游 JVM 参数 `-Dde.themoep.entitydetection.default-language=...` 仍可覆盖 `language`。

提示、颜色、翻页悬停与实体显示名称可在 `plugins/EntityDetection/languages/lang.zh_cn.yml` 修改。请保留 `%占位符%` 和点击事件内的命令。未知名称会回退为英文，可自行补充 `types` 节点。修改配置或语言文件后完整重启服务器。

本版汉化了帮助、搜索结果、类型名称、分页、权限/参数错误、停止搜索及传送提示；服务端自身、依赖库的日志与异常原因保留原文，便于排错。

## 权限

默认 OP 拥有全部命令权限。普通管理员可按需分配：

| 权限 | 用途 |
| --- | --- |
| `entitydetection.command` | 主命令 |
| `entitydetection.command.search` | 发起搜索 |
| `entitydetection.command.list` | 查看结果 |
| `entitydetection.command.tp` | 结果传送 |
| `entitydetection.command.stop` | 停止搜索 |

## 构建

使用 JDK 17 或以上及 Maven：

```text
mvn package
```

主插件产物为 `target/EntityDetection.jar`，不要安装 `original-EntityDetection.jar`。源码按 Java 11 字节码编译，服务器运行所需 Java 版本由服务端决定；26.3 测试使用 Java 25。

实体与掉落物管理的后续设计见 [功能建议](docs/entity-management-ideas.md)。这些为后续建议，不属于当前版本功能。
