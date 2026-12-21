param(
    [Parameter(Mandatory=$true)][ValidatePattern('^emulator-\d+$')][string]$Serial,
    [int]$Port=5037,
    [string]$Adb='adb.exe',
    [switch]$English
)
# Only for a disposable 720x1520 emulator with both APKs installed.
$ErrorActionPreference='Stop'
$script:failed=0
function Invoke-ZhiAdb { & $Adb -P $Port -s $Serial @args }
# Android prints an override after the physical size when wm size is in use.
$displaySize=Invoke-ZhiAdb shell wm size | Where-Object { $_ -match '\d+x\d+' } | Select-Object -Last 1
if ("$displaySize" -notmatch '\b720x1520\s*$') { throw 'Expected 720x1520' }
if ((Invoke-ZhiAdb shell getprop ro.kernel.qemu) -ne '1') {throw 'Test emulator required'}
if ((Invoke-ZhiAdb shell settings get secure enabled_accessibility_services) -notmatch 'cn\.zhihua\.focus') {
    throw 'Enable the service on your test emulator first.'
}
if (!(Invoke-ZhiAdb shell pm path cn.zhihua.sample)) { throw 'Install the sample first.' }
Invoke-ZhiAdb shell am start -W -n cn.zhihua.focus/.MainActivity
function Get-ZhiActivity {
    $line=Invoke-ZhiAdb shell dumpsys activity activities | Select-String 'topResumedActivity|mResumedActivity' | Select-Object -First 1
    return "$line"
}
function Start-ZhiScenario([String]$name) {
    Invoke-ZhiAdb shell am force-stop cn.zhihua.sample
    Invoke-ZhiAdb shell am start -W -n cn.zhihua.sample/.Sample --es case $name --ez english ($English.IsPresent.ToString().ToLowerInvariant()) | Out-Null
}
function Test-ZhiScenario([string]$name,[bool]$expectSample,[int]$delay=1700) {
    Start-Sleep -Milliseconds $delay
    $result=Get-ZhiActivity
    $present=$result -match 'cn\.zhihua\.sample'
    $pass=$present -eq $expectSample -and $result.Length -gt 0
    Write-Output "$name pass=$pass $result"
    if(!$pass) { $script:failed++ }
    if(!$expectSample) {
        # Check the service's observation after the action too. A successful Android
        # request by itself must not increment the history.
        $verified=$false
        for($i=0;$i -lt 6;$i++) {
            $line=Invoke-ZhiAdb shell dumpsys activity service cn.zhihua.focus/.GuardService zhihua-check |
                Select-String 'actions=.*verification=' | Select-Object -First 1
            if("$line" -match 'ageMs=(\d+) .*verification=.*(LEFT|SAME_WINDOW_CLEAR,SAME_WINDOW_CLEAR)' -and [int]$Matches[1] -lt 6500) {
                $verified=$true
                break
            }
            Start-Sleep -Milliseconds 340
        }
        Write-Output "$name verified=$verified $line"
        if(!$verified) { $script:failed++ }
    }
}
function Invoke-ZhiSwipe {
    Invoke-ZhiAdb shell input swipe 315 1210 315 216 270
}
foreach($case in @("feed","chat","course","album","list","race","sticky")) {
    Start-ZhiScenario $case
    if(@('list','chat','course','album') -contains $case) {
        Invoke-ZhiSwipe
        Start-Sleep -Milliseconds 650
        Invoke-ZhiSwipe
    }
    Test-ZhiScenario $case (@('feed','sticky') -notcontains $case) 2350
}
Start-ZhiScenario sparse
Test-ZhiScenario sparse_idle $true
Invoke-ZhiAdb shell input swipe 620 710 65 706 200
Start-Sleep -Milliseconds 600
Invoke-ZhiAdb shell input swipe 620 710 65 706 200
Test-ZhiScenario sparse_horizontal $true
Invoke-ZhiSwipe
Test-ZhiScenario sparse_one $true 850
Invoke-ZhiSwipe
Test-ZhiScenario sparse_two $false 2000
Invoke-ZhiAdb logcat -b crash -d -t 20
if ($script:failed) {throw "$script:failed activity assertions failed"}
