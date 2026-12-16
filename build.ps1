# 直接用 Android SDK 命令行工具构建 APK（不依赖 Gradle / Android Studio）
$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot

# 本机路径不写进仓库：优先读 build.local.ps1（已在 .gitignore 里），其次读环境变量
$localConfig = Join-Path $root 'build.local.ps1'
if (Test-Path $localConfig) { . $localConfig }
if (-not $sdk -and $env:ANDROID_SDK_ROOT) { $sdk = $env:ANDROID_SDK_ROOT }
if (-not $sdk -and $env:ANDROID_HOME) { $sdk = $env:ANDROID_HOME }
if (-not $javaHome -and $env:JAVA_HOME) { $javaHome = $env:JAVA_HOME }
if (-not $sdk) { throw '未找到 Android SDK：设置 ANDROID_SDK_ROOT，或在 build.local.ps1 里写 $sdk = ''C:\Android\sdk''' }
if (-not $javaHome) { throw '未找到 JDK：设置 JAVA_HOME，或在 build.local.ps1 里写 $javaHome = ''...\jdk-17''' }

# 版本号（改版本只改这里）
$versionCode = 11
$versionName = '2.0'

# 发布签名（可选）：在 build.local.ps1 里配置 $releaseStore / $releaseAlias / $releaseStorePass / $releaseKeyPass
# 四项齐全就走 release 签名并产出 Cove-<版本>-release.apk，否则退回 debug 签名（仅本地调试用）
$isRelease = ($releaseStore -and $releaseAlias -and $releaseStorePass -and (Test-Path $releaseStore))

$buildTools = Join-Path $sdk 'build-tools\35.0.0'
$androidJar = Join-Path $sdk 'platforms\android-35\android.jar'

$env:JAVA_HOME = $javaHome
$env:PATH = (Join-Path $javaHome 'bin') + ';' + $env:PATH

$src = Join-Path $root 'app\src\main'
$work = Join-Path $root 'build'
$dist = Join-Path $root 'dist'
$genDir = Join-Path $work 'gen'
$classDir = Join-Path $work 'classes'
$dexDir = Join-Path $work 'dex'

foreach ($tool in @('aapt2.exe', 'd8.bat', 'zipalign.exe', 'apksigner.bat')) {
    if (-not (Test-Path (Join-Path $buildTools $tool))) { throw "缺少工具: $tool" }
}
if (-not (Test-Path $androidJar)) { throw "缺少 android.jar: $androidJar" }

if (Test-Path $work) { Remove-Item -Recurse -Force $work }
New-Item -ItemType Directory -Force -Path $work, $genDir, $classDir, $dexDir, $dist | Out-Null

Write-Host '[1/7] aapt2 compile 资源'
& (Join-Path $buildTools 'aapt2.exe') compile --dir (Join-Path $src 'res') -o (Join-Path $work 'res.zip')
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile 失败' }

Write-Host '[2/7] aapt2 link 生成资源 APK 与 R.java'
& (Join-Path $buildTools 'aapt2.exe') link `
    -o (Join-Path $work 'base.apk') `
    -I $androidJar `
    --manifest (Join-Path $src 'AndroidManifest.xml') `
    --java $genDir `
    --min-sdk-version 26 `
    --target-sdk-version 34 `
    --version-code $versionCode `
    --version-name $versionName `
    (Join-Path $work 'res.zip')
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link 失败' }

Write-Host '[3/7] javac 编译 Java 源码'
$sources = @()
$sources += (Get-ChildItem -Recurse -Filter *.java (Join-Path $src 'java')).FullName
$sources += (Get-ChildItem -Recurse -Filter *.java $genDir).FullName
& (Join-Path $javaHome 'bin\javac.exe') `
    -source 8 -target 8 -Xlint:-options -encoding UTF-8 `
    -classpath $androidJar `
    -d $classDir $sources
if ($LASTEXITCODE -ne 0) { throw 'javac 失败' }

Write-Host '[4/7] d8 生成 dex'
$classes = (Get-ChildItem -Recurse -Filter *.class $classDir).FullName
& (Join-Path $buildTools 'd8.bat') --lib $androidJar --min-api 26 --output $dexDir @classes
if ($LASTEXITCODE -ne 0) { throw 'd8 失败' }

Write-Host '[5/7] 把 classes.dex 打进 APK'
Copy-Item (Join-Path $work 'base.apk') (Join-Path $work 'unsigned.apk') -Force
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open((Join-Path $work 'unsigned.apk'), 'Update')
$entry = $zip.GetEntry('classes.dex')
if ($entry) { $entry.Delete() }
[System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
    $zip, (Join-Path $dexDir 'classes.dex'), 'classes.dex',
    [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
$zip.Dispose()

Write-Host '[6/7] zipalign'
& (Join-Path $buildTools 'zipalign.exe') -f -p 4 (Join-Path $work 'unsigned.apk') (Join-Path $work 'aligned.apk')
if ($LASTEXITCODE -ne 0) { throw 'zipalign 失败' }

$aligned = Join-Path $work 'aligned.apk'
if ($isRelease) {
    Write-Host '[7/7] 签名（release keystore）'
    $keyPwd = $releaseKeyPass
    if (-not $keyPwd) { $keyPwd = $releaseStorePass }
    $apk = Join-Path $dist ("Cove-{0}-release.apk" -f $versionName)
    & (Join-Path $buildTools 'apksigner.bat') sign `
        --ks $releaseStore --ks-key-alias $releaseAlias `
        --ks-pass "pass:$releaseStorePass" --key-pass "pass:$keyPwd" `
        --out $apk $aligned
    if ($LASTEXITCODE -ne 0) { throw 'apksigner 失败' }
} else {
    Write-Host '[7/7] 签名（自动生成 debug keystore）'
    $ks = Join-Path $root 'debug.keystore'
    if (-not (Test-Path $ks)) {
        & (Join-Path $javaHome 'bin\keytool.exe') -genkeypair -v `
            -keystore $ks -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 `
            -storepass android -keypass android `
            -dname 'CN=Android Debug,O=Android,C=US' | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'keytool 失败' }
    }
    $apk = Join-Path $dist ("Cove-{0}-debug.apk" -f $versionName)
    & (Join-Path $buildTools 'apksigner.bat') sign `
        --ks $ks --ks-key-alias androiddebugkey `
        --ks-pass pass:android --key-pass pass:android `
        --out $apk $aligned
    if ($LASTEXITCODE -ne 0) { throw 'apksigner 失败' }
}
& (Join-Path $buildTools 'apksigner.bat') verify --print-certs $apk

Write-Host ''
Write-Host ("构建完成: {0} ({1:N1} KB)" -f $apk, ((Get-Item $apk).Length / 1KB))
