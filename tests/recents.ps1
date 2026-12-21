param(
    [Parameter(Mandatory=$true)][ValidatePattern('^emulator-\d+$')][string]$Serial,
    [int]$Port=5037,
    [string]$Adb='adb.exe',
    [switch]$English
)
# Disposable AOSP emulator, 800x1780 at 320 dpi, default text size.
# Enable service, sample, automatic return, immediate trigger and omit recent card first.
$ErrorActionPreference='Stop'
function Invoke-ZhiTestAdb { & $Adb -P $Port -s $Serial @args }
if ((Invoke-ZhiTestAdb shell getprop ro.kernel.qemu) -ne '1') {throw 'Test emulator required'}
$size=Invoke-ZhiTestAdb shell wm size | Select-Object -Last 1
if ("$size" -notmatch '\b800x1780\s*$') {throw 'Expected 800x1780'}
function Read-ZhiService {
    $report=(Invoke-ZhiTestAdb shell dumpsys activity service cn.zhihua.focus/.GuardService zhihua-check) -join ' '
    if ($report -notmatch 'mode=0 swipeOnly=false') { throw 'Enable automatic return on recognition first' }
    return $report
}
function Assert-ZhiForeground([string]$pattern) {
    $screen=Invoke-ZhiTestAdb shell dumpsys activity activities | Select-String 'topResumedActivity' | Select-Object -First 1
    if("$screen" -notmatch $pattern) {throw "Unexpected foreground state: $screen"}
}
function Assert-ZhiTaskRemoved {
    $recent=Invoke-ZhiTestAdb shell dumpsys activity recents | Select-String '\* Recent #.*cn\.zhihua\.focus|intent=\{.*cmp=cn\.zhihua\.focus/'
    if($recent) { throw 'Recent task still present' }
    Read-ZhiService | Out-Null
}
if (!(Invoke-ZhiTestAdb shell pm path cn.zhihua.sample)) {throw 'Sample app missing'}
Invoke-ZhiTestAdb shell am start -W -n cn.zhihua.focus/.MainActivity | Out-Null
Start-Sleep -Milliseconds 1200
Assert-ZhiForeground 'cn\.zhihua\.focus/\.MainActivity'
$before=Read-ZhiService
if($before -notmatch 'drawn=(\d+)') {throw 'Banner counter not available'}
$count=[int]$Matches[1]
$practiceY=if($English){948}else{995}
Invoke-ZhiTestAdb shell input tap 680 $practiceY
Start-Sleep -Milliseconds 840
Assert-ZhiForeground 'cn\.zhihua\.focus/\.DemoActivity'
Invoke-ZhiTestAdb shell input swipe 337 1250 337 265 260
Start-Sleep -Milliseconds 1400
Assert-ZhiForeground 'cn\.zhihua\.focus/\.MainActivity'
$after=Read-ZhiService
if($after -notmatch 'result=demo/\w+/true' -or $after -notmatch 'drawn=(\d+)' -or [int]$Matches[1] -ne $count) {
    throw "Expected silent successful practice: $after"
}
Write-Output 'PASS practice swipe returns silently'
Invoke-ZhiTestAdb shell input keyevent KEYCODE_HOME
Start-Sleep -Milliseconds 1700
Assert-ZhiTaskRemoved
Write-Output 'PASS card removed while service still bound'
Invoke-ZhiTestAdb shell am force-stop cn.zhihua.sample
Invoke-ZhiTestAdb shell am start -W -n cn.zhihua.sample/.Sample --es case sticky | Out-Null
Start-Sleep -Milliseconds 3200
Assert-ZhiTaskRemoved
$after=Read-ZhiService
if($after -notmatch 'result=back/\w+/true.*verification=.*LEFT' -or $after -notmatch 'drawn=(\d+)' -or [int]$Matches[1] -ne ($count+1)) {
    throw "Expected one banner and a verified exit: $after"
}
Write-Output 'PASS real sample still blocked with one banner after task removal'
