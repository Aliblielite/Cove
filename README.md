# 方寸 · Cove

一个极简的本地待办 / 四象限 / 速记 App，带三个可缩放的桌面小组件。没有账号、没有网络、没有广告，数据只存在本机。

- 版本：2.0（versionCode 11）
- 平台：Android 8.0+（minSdk 26，targetSdk 34）
- 包名：`com.cove.todo`
- 许可证：[MIT](LICENSE)

> **从 1.x 升级请先卸载旧版**：2.0 起包名改为 `com.cove.todo`，与旧版数据不互通。旧版本需要卸载后重新安装，并在桌面重新添加三个小组件（旧的组件会失效）。

## 截图

| 待办 | 四象限 | 笔记 |
| --- | --- | --- |
| <img src="docs/screenshots/app-todo-light.png" width="240"> | <img src="docs/screenshots/app-quadrant-light.png" width="240"> | <img src="docs/screenshots/app-notes-light.png" width="240"> |

| 深色主题 | English |
| --- | --- |
| <img src="docs/screenshots/app-todo-dark.png" width="240"> | <img src="docs/screenshots/app-todo-en.png" width="240"> |

桌面小组件（待办 / 四象限 / 笔记）：

<p>
<img src="docs/screenshots/widget-todo.png" width="420">
</p>
<p>
<img src="docs/screenshots/widget-quadrant.png" width="420">
</p>
<p>
<img src="docs/screenshots/widget-notes.png" width="220">
</p>

## 功能

- **待办**：勾选完成；完成的条目自动沉底（未完成在上、已完成在下）；取消勾选会回到原来的位置
- **排序**：按住右侧 ≡ 上下拖动排序，只支持未完成项；已完成项没有拖动手柄，也不会被拖进未完成区
- **四象限**：重要 / 紧急四格，长按待办可归入或移出象限；点区块直接进入 App 对应页并高亮
- **笔记**：整页多行编辑，首行作标题、其余作摘要，显示行数与字数；有改动时返回会二次确认
- **桌面小组件**：待办、四象限、笔记三个组件，均可缩放；按实际高度自动决定显示条数，放不下的条目用 `+N` 提示，不缩小字号硬塞
- **配色**：浅色 / 深色两套，App 与三个组件共用同一份设置
- **语言**：默认跟随系统，也可在 App 内手动切换「跟随系统 / 中文 / English」，App 文案、对话框、提示与组件文案同步切换；中英文资源一一对应（含数量相关的单复数）
- **数据**：全部保存在本机 SharedPreferences（JSON），覆盖安装不丢

## 构建

不需要 Gradle / Android Studio，直接用 Android SDK 命令行工具打包（Windows + PowerShell）。

依赖：

- JDK 17（脚本里默认使用 `C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot`）
- Android SDK：`build-tools;35.0.0`、`platforms;android-35`（脚本里默认使用 `C:\Android\sdk`）

路径都在 [build.ps1](build.ps1) 顶部，改成自己机器上的路径即可：

```powershell
cd Cove
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1
```

产物：`dist/Cove-2.0-debug.apk`（首次构建会自动生成 `debug.keystore` 并用它签名）。

安装：

```powershell
adb install -r dist\Cove-2.0-debug.apk
# 或
powershell -NoProfile -ExecutionPolicy Bypass -File .\install.ps1
```

> 改版本号需要同时改三处：`AndroidManifest.xml` 的 `versionCode/versionName`、`build.ps1` 的 `--version-code/--version-name` 与输出文件名、`install.ps1` 里的 APK 路径。

## 目录结构

```
Cove/
├─ app/src/main/
│  ├─ java/com/cove/todo/
│  │  ├─ MainActivity.java          待办 / 四象限 / 笔记三个页面（含拖动排序）
│  │  ├─ NoteEditorActivity.java    笔记整页编辑
│  │  ├─ TodoStore.java             本地数据（待办、笔记、配色、语言）
│  │  ├─ WidgetCore.java            配色、三个小组件的 RemoteViews 渲染
│  │  ├─ Lang.java                  语言包装（跟随系统 / 中文 / English）
│  │  ├─ TodoWidgetProvider.java    待办小组件
│  │  ├─ QuadrantWidgetProvider.java四象限小组件
│  │  └─ NotesWidgetProvider.java   笔记小组件
│  ├─ res/layout/                   App 三个页面、笔记编辑页、组件与预览布局
│  ├─ res/values/                   中文文案、颜色、主题
│  ├─ res/values-en/                英文文案
│  ├─ res/drawable/, res/mipmap-*/  图标与背景
│  └─ AndroidManifest.xml
├─ build.ps1                        命令行构建脚本
├─ install.ps1                      安装脚本
├─ docs/screenshots/                README 里引用的截图（App 界面与三个组件）
├─ dist/                            构建产物（不入库）
├─ LICENSE / README.md / .gitignore
```

## 已知限制

- 只有 debug 签名，没有 release 签名配置，不适合直接上架
- 小组件是 RemoteViews 静态列表，不能滚动；超出部分只显示 `+N`，需要点进 App 查看
- 小组件的最终尺寸由桌面决定：如果桌面把它压到 1~2 列宽，象限标签会按系统规则省略（App 内的四分页不受影响）
- App 内切换语言后：App 界面立即生效，桌面组件要等一次刷新（打开 App 会自动刷新一次）；桌面「添加小组件」里的组件名仍跟随系统语言
- 深色 / 浅色只在 App 内选择，不跟随系统深色模式
- 拖动排序只支持未完成项；四象限页里已完成的条目仍会显示（组件里不显示已完成）
- 数据只存本机，没有导入 / 导出与云同步；卸载会清空数据（系统备份开启时由系统负责恢复）
- 只做了简体中文与英文两套文案
