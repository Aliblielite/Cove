[English](README.md) | **简体中文**

# 方寸 · Cove

**给一天留一方寸。** 待办、四象限、速记，三块桌面小组件随时跟得上。不登录、不联网、不打扰，数据只在你手机里。

![platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![version](https://img.shields.io/badge/version-2.0-4A6591)
![license](https://img.shields.io/badge/license-MIT-blue)
![package](https://img.shields.io/badge/com.cove.todo-2F4858)

## 截图

| 待办 | 四象限 | 笔记 |
| --- | --- | --- |
| <img src="docs/screenshots/app-todo-light.png" width="240"> | <img src="docs/screenshots/app-quadrant-light.png" width="240"> | <img src="docs/screenshots/app-notes-light.png" width="240"> |

| 深色 | English |
| --- | --- |
| <img src="docs/screenshots/app-todo-dark.png" width="240"> | <img src="docs/screenshots/app-todo-en.png" width="240"> |

三块桌面组件，浅色与深色并排展示：

| 浅色 | 深色 |
| --- | --- |
| <img src="docs/screenshots/widgets-light.png" width="480"> | <img src="docs/screenshots/widgets-dark.png" width="480"> |

| 组件 | 浅色 | 深色 |
| --- | --- | --- |
| 待办 | <img src="docs/screenshots/widget-todo-light.png" width="300"> | <img src="docs/screenshots/widget-todo-dark.png" width="300"> |
| 轻重缓急 | <img src="docs/screenshots/widget-quadrant-light.png" width="300"> | <img src="docs/screenshots/widget-quadrant-dark.png" width="300"> |
| 笔记 | <img src="docs/screenshots/widget-notes-light.png" width="150"> | <img src="docs/screenshots/widget-notes-dark.png" width="150"> |

## 为什么顺手

- **快，不用等。** 没有登录、没有转圈、没有云端来回，点开就能写。
- **只在本机。** 应用完全没有网络权限，清单就是一个存在你手机里的文件。
- **做完的事自动让位。** 已完成沉到最底下，还查得到，但不挡视线。
- **组件会算空间。** 高度够就多显示几条，不够就收成 `+N`，绝不缩小字号硬塞。
- **两种语言，一个开关。** 中文或 English，App 内切换，连组件文案一起换。

## 功能

- ✅ **待办** — 勾选完成，完成的条目自动沉底；取消勾选，回到它原来的位置。
- ↔️ **手动排序** — 按住 `≡` 上下拖，只有未完成项会动，顺序不会和历史记录打架。
- 🧭 **四象限** — 长按待办即可归入重要 / 紧急；点组件里的区块，直接跳到 App 对应象限。
- 📝 **笔记** — 整页编辑，首行当标题，实时行数与字数，返回前先确认再丢弃。
- 🧩 **三块可缩放组件** — 待办（4×2）、四象限（4×3）、笔记（2×3），各自按拿到的空间排版。
- 🌗 **浅色 / 深色** — 一套配色，App 与组件同步。
- 🌍 **中文与英文** — 默认跟随系统，也可在 App 内选语言；数量文案按单复数正确显示。
- 💾 **覆盖安装不丢** — 纯本地存储，升级装回去，条目和笔记都还在。

## 安装

1. 到 [Releases](../../releases) 下载 `Cove-2.0-release.apk`（也可以自己构建，见下）。
2. 安装：

```powershell
adb install -r Cove-2.0-release.apk
```

3. 先打开一次方寸，然后长按桌面 → **微件 / 小组件** → 添加「待办」「四象限」或「笔记」。

> 从 1.x 过来？2.0 换了新的包名（`com.cove.todo`）。请先卸载旧版本，再安装 2.0，并重新添加三块组件。

## 构建

不需要 Gradle，也不需要 Android Studio，直接用 Android SDK 命令行。依赖：**JDK 17**、`build-tools;35.0.0`、`platforms;android-35`。

SDK 与 JDK 路径两种给法：

```powershell
# A) 本地文件（已被 .gitignore 忽略）
#    build.local.ps1
#    $sdk = 'C:\Android\sdk'
#    $javaHome = 'C:\Program Files\...\jdk-17'

# B) 环境变量
$env:ANDROID_SDK_ROOT = 'C:\Android\sdk'
$env:JAVA_HOME = 'C:\Program Files\...\jdk-17'
```

然后：

```powershell
cd Cove
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
```

产物：在 `build.local.ps1` 里配好发布密钥时输出 `dist/Cove-2.0-release.apk`（见下）；没配则输出 `dist/Cove-2.0-debug.apk`，用自动生成的 `debug.keystore` 签名。

要出发布签名包，在 `build.local.ps1` 里指向自己的 keystore —— 该文件被 git 忽略，密钥不会进仓库：

```powershell
$releaseStore     = 'C:\keys\my-release.jks'
$releaseAlias     = 'myalias'
$releaseStorePass = '...'
$releaseKeyPass   = '...'
```

> 改版本号要改三处：`build.ps1` 顶部的 `$versionCode`/`$versionName`（输出文件名跟着变）、`AndroidManifest.xml` 里对应的值、`install.ps1` 里的 APK 路径。

## 项目结构

```
Cove/
├─ app/src/main/
│  ├─ java/com/cove/todo/
│  │  ├─ MainActivity.java           待办 / 四象限 / 笔记三页（含拖动排序）
│  │  ├─ NoteEditorActivity.java     笔记整页编辑
│  │  ├─ TodoStore.java              本地数据：待办、笔记、配色、语言
│  │  ├─ WidgetCore.java             配色与三块组件的 RemoteViews 渲染
│  │  ├─ Lang.java                   语言包装（跟随系统 / 中文 / English）
│  │  ├─ TodoWidgetProvider.java
│  │  ├─ QuadrantWidgetProvider.java
│  │  └─ NotesWidgetProvider.java
│  ├─ res/layout/                    三个页面、笔记编辑页、组件与预览布局
│  ├─ res/values/                    中文文案、颜色、主题
│  ├─ res/values-en/                 英文文案
│  ├─ res/drawable/, res/mipmap-*/   自适应图标、背景与勾选图形
│  └─ AndroidManifest.xml
├─ build.ps1                         命令行构建
├─ install.ps1                       安装脚本
├─ docs/screenshots/                 上文引用的截图
├─ dist/                             构建产物（不入库）
└─ LICENSE / README.md / README.zh-CN.md
```

## 实现说明

- **纯 Java，零运行时依赖** — 三个 Activity、三个组件 Provider、一个数据仓库；不依赖 Jetpack，也不依赖 Gradle 插件。
- **顺序是数据，不是布局** — 勾选完成时存储顺序完全不变，界面渲染的是稳定分区，所以“取消勾选回到原位”是自然结果。
- **组件自己算像素** — 每块组件先量自己拿到的高度，再决定放几行，剩下的收成 `+N`，字号不为了凑条数而缩小。
- **一套配色管全部** — App 与三块组件读同一份表面色，深色模式只切一处。
- **自适应图标** — 矢量 background / foreground / monochrome 三层，外加五档密度 PNG 兼容旧桌面。
- **中英文** — `values/` 与 `values-en/` 逐条对应，数量走 `<plurals>`，所选语言在 `attachBaseContext` 注入。

## License

[MIT](LICENSE) © 2026 Cove
