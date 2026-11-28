# RBK-Display-Reset（RBMK 显示屏 · 重置版）

Minecraft 1.12.2 Forge 模组 —— 《RBMK 显示屏》18.1 的**重置版**：监控屏渲染体系彻底重写，**TileEntitySpecialRenderer 全部移除**，命名空间独立（`rbmkdisplay`）。当前版本：**18.1-reset**。

> **官网 / 下载中心**：<https://baldih-bili.github.io/>  
> 收录两个版本线（原版线 RBMK 显示屏 / 重置版 RBMK 显示屏（重置版））的发行版、百科与署名说明。


## 原作与二次创作声明

> **本作品脱胎于节枝特效工具 JiezhiMod 二次创作**；重置版已完全重写监控屏渲染体系，不再包含原作代码与资源。
>
> - **原作者**：树上的节枝（jiezhi）
> - **原作者主页**：<https://space.bilibili.com/3494363348863838>
> - **原作项目**：节枝特效工具（DFC-Map-Creation-Tool / JiezhiMod），<https://gitee.com/yi-sichen-jiezhi/DFC-Map-Creation-Tool>
>
> 发布、转载本模组时请保留本声明与原作者署名。

## 重置版改了什么

| 旧版 18.1（jiezhirbmkmod）                        | 重置版 18.1-reset（rbmkdisplay）                                                                        |
| --------------------------------------------- | -------------------------------------------------------------------------------------------------- |
| 监控屏整块由 TESR（`RenderRbmkMonitorScreen`）每帧画壳+画面 | **TESR 已删除**：屏体=自研方块模型（钛灰板段+吊梁，进区块静态网格），画面=自研 `ScreenWorldRenderer`（世界渲染事件层）把 768×576 高清动态画面贴到模型板面 |
| 屏体不可见的占位模型                                    | 自研板段贴图与模型（`rbmk_screen_panel` / `rbmk_screen_te`）                                                  |
| 模组 id `jiezhirbmkmod`                         | 模组 id `rbmkdisplay`                                                                                |
| 连续俯仰倾斜挂屏                                      | 屏体平贴（俯仰数据保留但不再影响外观，重置版视觉重设计）                                                                       |

**功能与物品和 18.1 一致**：总览/热图/自定义/曲线四页屏（含 `_real` 真实版，HE/FE 双源供电、断电黑屏提示）、遥控器、终端/便携终端、轮播屏、媒体屏、报警灯、巡屏/聚合中控、曲线历史落盘（放置即自动记录）、审计日志、终端管道/宏、剪辑式部分导出（图形/视频）、三卷手册。

## 安装

- Forge 1.12.2（推荐 14.23.5.2860）+ HBM 核技术 → 把 `RBMK-Display-Reset-18.1-reset.jar` 放进 `mods/`
- **禁止与旧版《RBMK 显示屏》（jiezhirbmkmod）同装**：同款物品会互相干扰
- 与旧版存档**不互通**（命名空间不同，物品注册前缀 `rbmkdisplay:`）；指令示例 `/give rbmkdisplay:rbmk_screen`
- 数据目录沿用 `<游戏目录>/rbmk_history/`、`rbmk_export/`、`rbmk_audit.log`（与旧版格式兼容，但请勿两版同用一套存档）

## 构建

```bash
JAVA_HOME=/usr/lib/jvm/java-8-openjdk-amd64 GRADLE_USER_HOME=<缓存目录> ./gradlew build --offline
# 产物：build/libs/RBMK-Display-Reset-18.1-reset.jar
```

ForgeGradle 5 + Gradle 7.5.1 + JDK 8。

## 已知限制

- 屏体不再支持连续倾斜（平贴）；挂梁在 TE 格上方模型化绘制
- 光影包下世界渲染事件层与旧 TESR 有同样的兼容风险（固定管线几何）
- 媒体屏仍走其自带的 TESR（视频帧渲染不在本次重写范围）

---

*v18.1-reset · RBMK 显示屏（重置版）· 仅供 Minecraft 游戏娱乐，与任何现实核设施无关。*
