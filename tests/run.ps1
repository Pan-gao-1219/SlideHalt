param([string]$Jdk = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
if (!$Jdk) { $Jdk = (Get-ChildItem -Path "$env:TEMP\zhihua-android-36\jdk17*" -Directory | Select-Object -First 1).FullName }
$dir = Join-Path $env:TEMP 'zhihua-rule-tests'
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$src = "$PSScriptRoot\..\app\src\main\java\cn\zhihua\focus"
& "$Jdk\bin\javac.exe" -encoding UTF-8 -d $dir "$src\FeedRule.java" "$src\StoreFeed.java" "$src\PageMotion.java" "$src\Recheck.java" "$src\RecordBook.java" "$src\ExitCheck.java" "$src\ReminderText.java" "$src\FocusWindow.java" "$src\PinProof.java" "$PSScriptRoot\RuleTests.java"
if ($LASTEXITCODE) { throw 'Compilation failed' }
& "$Jdk\bin\java.exe" -cp $dir cn.zhihua.focus.RuleTests
if ($LASTEXITCODE) { throw 'Tests failed' }
