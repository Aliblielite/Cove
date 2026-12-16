# 连接手机后运行本脚本即可安装（需开启「开发者选项 → USB 调试」）
$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
# 优先装发布签名包，没有则退回 debug 包
$apk = Join-Path $root 'dist\Cove-2.0-release.apk'
if (-not (Test-Path $apk)) { $apk = Join-Path $root 'dist\Cove-2.0-debug.apk' }
$adb = 'C:\Android\sdk\platform-tools\adb.exe'
if (-not (Test-Path $adb)) { $adb = 'adb' }

if (-not (Test-Path $apk)) { throw "找不到 APK，请先运行 build.ps1 构建：$apk" }

& $adb start-server | Out-Null
$devices = (& $adb devices) | Where-Object { $_ -match "`tdevice$" }
if (-not $devices) {
    Write-Host '未检测到已授权的设备。'
    Write-Host '1) 手机开启 设置 → 我的设备 → 全部参数 → 连续点击「MIUI/HyperOS 版本」开启开发者模式'
    Write-Host '2) 设置 → 更多设置 → 开发者选项 → 打开「USB 调试」'
    Write-Host '3) 数据线连接电脑，手机弹窗点「允许」'
    Write-Host '4) 重新运行本脚本'
    exit 1
}

Write-Host ("发现设备: " + ($devices -join ', '))
& $adb install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'adb install 失败' }

& $adb shell am start -n com.cove.todo/.MainActivity | Out-Null
Write-Host '安装完成，已在手机上打开「方寸」App。'
