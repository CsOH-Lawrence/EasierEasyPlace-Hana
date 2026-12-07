# 更轻松的轻松放置 · 投影打印机 Hana 联动版（EasierEasyPlace-Hana）

`EasierEasyPlace` 的独立联动分支，面向同时安装 **投影打印机 Hana 版（`litematica-printer-hana` / `litematica-printer`）** 的 Minecraft Fabric 客户端玩家（同步提供 `26.3` / `26.2` / `26.1.2` / `1.21.1` / `1.20.1` 五个端口）。

> 本模组与原版 `easiereasyplace` 使用相同的 `mod_id`（防止同时放进 `mods/` 导致重复注入），请**二选一**安装，无需重复安装普通版。即使未安装 `litematica-printer-hana`，本模组也可独立运行，零硬依赖。

## 新增：投影打印机 Hana 版专属支持

在配置菜单（`G+C` / `F6`）的 **「兼容 / Compat」** 标签页中提供三项联动能力（纯安全反射桥 `LitematicaPrinterCompat`，适配 `Hana-r1` 与 `Hana-Beta28` 多版本）：

1. **自动冲突避让（`兼容投影打印机（Hana版）`，默认开启）**
   - 当 Hana 打印机总开关（`WORK_SWITCH`）开启，或正在执行容器同步、QuickShulker / TakeItOut / 虚空仓库补料及手动轻松放置等待时，自动暂停本模组的放置/挖掘/排流体，不抢夺数据包、不打断打印机进度、不关闭静默潜影盒会话。
   - 发送朝向旋转包时自动调用 Hana 的 `NetworkUtils.sendLookPacketIgnoringQueuedLook`，避免其 `MixinServerboundMovePlayerPacket` 用残留视角覆写本模组的方块朝向。
2. **背包 / 潜影盒 / 虚空仓库补料与全背包选镐联动（`联动打印机背包/潜影盒补料`，默认开启）**
   - 远距轻松放置或排流体时，若快捷栏缺少所需方块，自动借用 Hana 打印机的 `InventoryUtils` 与 `QuickShulkerBridge` 从主背包、QuickShulker、TakeItOut 或虚空仓库自动取料。
   - 轻松挖掘时联动 Hana 打印机的全背包选镐器（同时遵守其挖掘保留耐久设置），结束后自动恢复原快捷栏槽位。
3. **可选工作范围同步（`跟随打印机范围与触及设置`，默认关闭）**
   - 开启后直接复用 Hana 打印机的 `WORK_RANGE` 与 `CHECK_PLAYER_INTERACTION_RANGE`，一处修改两边同步生效。

## 核心功能（继承自 EasierEasyPlace v0.11.0）

- **远距轻松放置**：区块包围盒索引（1–256 格零卡顿）、冷却期零泄露、全向朝向修正（活塞/侦测器/楼梯/活板门/漏斗/原木）、双半砖合并、零层地面支撑、容器防误触与铁轨 V3 协议校验。
- **智能轻松挖掘与安全排流体**：东北到西南由上到下顺序清理、跳过基岩与方块实体、相邻流体回流无缝续接、玩家完整 AABB 岩浆挂机保护。
- **配置与交互体验**：MaLiLib 6 分类标签页（全部 / 远距放置 / 轻松挖掘 / 排流体 / 兼容 / 快捷键）、实时搜索双栏选块器、中英双语与彩色动作栏提示。

## 构建

```powershell
./gradlew.bat build
```

成品位于 `build/libs/easiereasyplace-hana-0.12.0.jar`。
