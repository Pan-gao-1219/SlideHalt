param(
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Jdk = $env:JAVA_HOME,
    [switch]$Fixture
)
$ErrorActionPreference = 'Stop'
if (!$Sdk) { $Sdk = Join-Path $env:TEMP 'zhihua-android-36' }
if (!$Jdk) { $Jdk = (Get-ChildItem -Path "$Sdk\jdk17*" -Directory | Select-Object -First 1).FullName }
$tools = "$Sdk\build-tools\36.0.0"
$api = "$Sdk\platforms\android-36\android.jar"
if (!(Test-Path -LiteralPath $tools)) { $tools = "$Sdk\android-16" }
if (!(Test-Path -LiteralPath $api)) { $api = "$Sdk\android-36\android.jar" }
if (!(Test-Path -LiteralPath $api) -or !(Test-Path "$tools\aapt2.exe") -or !(Test-Path "$Jdk\bin\javac.exe")) {
    throw 'Set -Sdk (Android 36 platform + build-tools 36.0.0) and -Jdk (JDK 17).'
}
function Invoke-CheckedTool([string]$Exe) {
    & $Exe @args
    if ($LASTEXITCODE -ne 0) { throw "Tool failed ($LASTEXITCODE): $Exe" }
}
$project = "$PSScriptRoot\app\src\main"
$packageName = 'cn.zhihua.focus'
$apkName = 'Zhihua-0.5.0-test.apk'
if ($Fixture) {
    $project = "$PSScriptRoot\test-fixture"
    $packageName = 'cn.zhihua.sample'
    $apkName = 'sample.apk'
}
$key = "$PSScriptRoot\.local\test.jks"
$work = Join-Path $env:TEMP ("zhihua-build-" + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Force -Path "$work\generated","$work\classes","$work\dex","$PSScriptRoot\.local","$PSScriptRoot\build" | Out-Null
$manifest = (Get-Content -LiteralPath "$project\AndroidManifest.xml" -Encoding UTF8 -Raw).Replace('<manifest ',('<manifest package="' + $packageName + '" '))
Set-Content -LiteralPath "$work\AndroidManifest.xml" -Encoding UTF8 -Value $manifest
Push-Location -LiteralPath $work
try {
    $resources = @()
    if (Test-Path -LiteralPath "$project\res") {
        Copy-Item -LiteralPath "$project\res" -Destination 'res' -Recurse
        Invoke-CheckedTool "$tools\aapt2.exe" compile --dir res -o resources.zip
        $resources += 'resources.zip'
    }
    Invoke-CheckedTool "$tools\aapt2.exe" link -o unsigned.apk -I $api --manifest AndroidManifest.xml --java generated --min-sdk-version 28 --target-sdk-version 36 --version-code 11 --version-name 0.5.0 @resources
    $sources = @(Get-ChildItem -LiteralPath "$project\java" -File -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
    $sources += @(Get-ChildItem -LiteralPath generated -Filter R.java -Recurse -File | ForEach-Object { $_.FullName })
    Invoke-CheckedTool "$Jdk\bin\javac.exe" -encoding UTF-8 --release 17 -classpath $api -d classes @sources
    Invoke-CheckedTool "$Jdk\bin\jar.exe" cf classes.jar -C classes .
    Invoke-CheckedTool "$Jdk\bin\java.exe" -cp "$tools\lib\d8.jar" com.android.tools.r8.D8 --min-api 28 --lib $api --output dex classes.jar
    Invoke-CheckedTool "$Jdk\bin\jar.exe" uf unsigned.apk -C dex classes.dex
    Invoke-CheckedTool "$tools\zipalign.exe" -f 4 unsigned.apk aligned.apk
    if (!(Test-Path -LiteralPath $key)) {
        Invoke-CheckedTool "$Jdk\bin\keytool.exe" -genkeypair -keystore $key -alias prototype -storepass android -keypass android -dname "CN=Zhihua Local Test" -keyalg RSA -keysize 2048 -validity 3650
    }
    Invoke-CheckedTool "$Jdk\bin\java.exe" -jar "$tools\lib\apksigner.jar" sign --ks $key --ks-pass pass:android --key-pass pass:android --v4-signing-enabled false --out signed.apk aligned.apk
    Invoke-CheckedTool "$Jdk\bin\java.exe" -jar "$tools\lib\apksigner.jar" verify --verbose signed.apk
    Invoke-CheckedTool "$tools\aapt2.exe" dump badging signed.apk | Select-String "^package:|sdkVersion|targetSdkVersion|launchable-activity"
    Copy-Item -LiteralPath signed.apk -Destination "$PSScriptRoot\build\$apkName" -Force
    Get-FileHash -LiteralPath "$PSScriptRoot\build\$apkName" -Algorithm SHA256
} finally { Pop-Location }
