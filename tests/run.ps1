param([string]$Jdk = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
if (!$Jdk) { $Jdk = (Get-ChildItem -Path "$env:TEMP\zhihua-android-36\jdk17*" -Directory | Select-Object -First 1).FullName }
function Get-MessageSchema([string]$Folder) {
    [xml]$doc = Get-Content -LiteralPath "$PSScriptRoot\..\app\src\main\res\$Folder\messages.xml" -Encoding UTF8 -Raw
    foreach ($node in $doc.SelectNodes('/resources/*')) {
        # Plural categories depend on the language. Compare the required default form.
        if ($node.LocalName -eq 'plurals') {
            $other = $node.SelectSingleNode("item[@quantity='other']")
            if (!$other) { throw 'Each plural needs an other form' }
            $node.SelectNodes("item[@quantity!='other']") | ForEach-Object { [void]$node.RemoveChild($_) }
        }
        $argsUsed = [regex]::Matches($node.InnerText, '%\d+\$[sd]') | ForEach-Object { $_.Value } | Sort-Object
        '{0} {1} {2} {3}' -f $node.LocalName,$node.GetAttribute('name'),$node.SelectNodes('item').Count,($argsUsed -join ',')
    }
}
$en = Get-MessageSchema 'values'
$zh = Get-MessageSchema 'values-zh'
$diff = Compare-Object $en $zh -CaseSensitive
if ($diff) { throw "English and Chinese resources differ: $($diff.InputObject -join ', ')" }
Write-Output "PASS $($en.Count) bilingual resources, array lengths and format arguments"
$dir = Join-Path $env:TEMP 'zhihua-rule-tests'
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$src = "$PSScriptRoot\..\app\src\main\java\cn\zhihua\focus"
& "$Jdk\bin\javac.exe" -encoding UTF-8 -d $dir "$src\BannerTime.java" "$src\DeviceProfile.java" "$src\FeedRule.java" "$src\StoreFeed.java" "$src\PageMotion.java" "$src\Recheck.java" "$src\RecordBook.java" "$src\ExitCheck.java" "$src\ReminderText.java" "$src\FocusWindow.java" "$src\PinProof.java" "$PSScriptRoot\RuleTests.java"
if ($LASTEXITCODE) { throw 'Compilation failed' }
& "$Jdk\bin\java.exe" -cp $dir cn.zhihua.focus.RuleTests
if ($LASTEXITCODE) { throw 'Tests failed' }
