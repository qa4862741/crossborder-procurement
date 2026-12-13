# Captures the after-state screenshots for the UI consistency task.
# Requires: emulator-5554 online, app signed in as customer1, locale en-US, font_scale 1.0.
param(
    [string]$Adb = 'C:\Users\Administrator\Documents\deepseek-harness\default-workspace\.android-sdk\platform-tools\adb.exe',
    [string]$Out = (Join-Path $PSScriptRoot '..\deliverables\screenshots\ui-consistency\after')
)

$env:ANDROID_SERIAL = 'emulator-5554'
New-Item -ItemType Directory -Force -Path $Out | Out-Null

function Get-Ui {
    & $Adb shell uiautomator dump /sdcard/ui.xml 2>$null | Out-Null
    return ((& $Adb shell cat /sdcard/ui.xml) -join '')
}

function Wait-Text([string]$Pattern, [int]$Tries = 15) {
    for ($i = 0; $i -lt $Tries; $i++) {
        $t = Get-Ui
        if ($t -match $Pattern) { return $t }
        Start-Sleep -Milliseconds 350
    }
    return $null
}

function Tap-Bounds($Bounds) {
    if ($Bounds -match '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') {
        $x = [int](([int]$matches[1] + [int]$matches[3]) / 2)
        $y = [int](([int]$matches[2] + [int]$matches[4]) / 2)
        & $Adb shell input tap $x $y | Out-Null
    }
}

function Tap-Id([string]$Id, [xml]$Ui) {
    $n = $Ui.SelectSingleNode("//node[@resource-id='com.crossborder.procurement.android:id/$Id']")
    if (-not $n) { return $false }
    Tap-Bounds $n.bounds
    return $true
}

function Screenshot([string]$Name) {
    cmd /c "`"$Adb`" exec-out screencap -p > `"$Out\$Name.png`""
}

function Tap-Nav([int]$X) {
    & $Adb shell input tap $X 2169 | Out-Null
}

function GoHome {
    Tap-Nav 108
    return (Wait-Text 'homeTitle')
}

# 01 - home
$ui = GoHome
Screenshot '01-home'

# 02 - demand detail
& $Adb shell input swipe 540 1700 540 700 250 | Out-Null
$t = Wait-Text 'titleText'
[xml]$x = $t
$n = $x.SelectSingleNode("//node[@resource-id='com.crossborder.procurement.android:id/titleText']")
while ($n -and $n.clickable -ne 'true') { $n = $n.ParentNode }
Tap-Bounds $n.bounds
if (Wait-Text 'productTitle') { Screenshot '02-demand-detail' } else { Write-Host 'FAIL demand detail' }
& $Adb shell input keyevent 4 | Out-Null

# 03 / 04 - products
Tap-Nav 324
$ui = Wait-Text 'searchInput'
if ($ui) { Screenshot '03-product-list' } else { Write-Host 'FAIL product list' }
[xml]$x = $ui
$n = $x.SelectSingleNode("//node[@resource-id='com.crossborder.procurement.android:id/nameText']")
while ($n -and $n.clickable -ne 'true') { $n = $n.ParentNode }
Tap-Bounds $n.bounds
if (Wait-Text 'Specifications') { Screenshot '04-product-detail' } else { Write-Host 'FAIL product detail' }
& $Adb shell input keyevent 4 | Out-Null

# 05 / 06 - quotes
Tap-Nav 756
$ui = Wait-Text 'quoteNoText'
if ($ui) { Screenshot '05-quote-list' } else { Write-Host 'FAIL quote list' }
[xml]$x = $ui
$n = $x.SelectSingleNode("//node[@resource-id='com.crossborder.procurement.android:id/quoteNoText']")
while ($n -and $n.clickable -ne 'true') { $n = $n.ParentNode }
Tap-Bounds $n.bounds
if (Wait-Text 'totalText') { Screenshot '06-quote-detail' } else { Write-Host 'FAIL quote detail' }
& $Adb shell input keyevent 4 | Out-Null

# 07 / 08 - groups
Tap-Nav 540
$ui = Wait-Text 'statusSpinner'
if ($ui) { Screenshot '07-group-list' } else { Write-Host 'FAIL group list' }
[xml]$x = $ui
$n = $x.SelectSingleNode("//node[@resource-id='com.crossborder.procurement.android:id/titleText']")
while ($n -and $n.clickable -ne 'true') { $n = $n.ParentNode }
Tap-Bounds $n.bounds
if (Wait-Text 'myQuantityText') { Screenshot '08-group-detail' } else { Write-Host 'FAIL group detail' }
& $Adb shell input keyevent 4 | Out-Null

# 09 - notifications
GoHome | Out-Null
& $Adb shell input swipe 540 700 540 1900 250 | Out-Null
$ui = Get-Ui
[xml]$x = $ui
Tap-Id 'notificationButton' $x | Out-Null
if (Wait-Text 'markAllButton') { Start-Sleep -Milliseconds 600; Screenshot '09-notifications' } else { Write-Host 'FAIL notifications' }

# 10 / 11 - profile + edit dialog
Tap-Nav 972
$ui = Wait-Text 'editProfileButton'
if ($ui) { Screenshot '10-profile' } else { Write-Host 'FAIL profile' }
[xml]$x = $ui
Tap-Id 'editProfileButton' $x | Out-Null
$ui = Wait-Text 'alertTitle'
if ($ui) { Screenshot '11-edit-profile' } else { Write-Host 'FAIL edit dialog' }
[xml]$x = $ui
$b = $x.SelectSingleNode("//node[@resource-id='android:id/button2']")
Tap-Bounds $b.bounds

# 12 / 13 - sign out, login, register
Start-Sleep -Milliseconds 500
$ui = Get-Ui
[xml]$x = $ui
Tap-Id 'logoutButton' $x | Out-Null
$ui = Wait-Text 'button1'
[xml]$x = $ui
$b = $x.SelectSingleNode("//node[@resource-id='android:id/button1']")
Tap-Bounds $b.bounds
$ui = Wait-Text 'usernameInput'
if ($ui) { Screenshot '12-login' } else { Write-Host 'FAIL login' }
[xml]$x = $ui
Tap-Id 'registerLink' $x | Out-Null
if (Wait-Text 'contactInput') { Screenshot '13-register' } else { Write-Host 'FAIL register' }
& $Adb shell input keyevent 4 | Out-Null
Wait-Text 'usernameInput' | Out-Null

# sign in again for wizard / follow-up
& $Adb shell input tap 540 856 | Out-Null
& $Adb shell input text 'customer1'
& $Adb shell input tap 540 1049 | Out-Null
& $Adb shell input text 'customer123'
& $Adb shell input tap 540 1298 | Out-Null
$ui = Wait-Text 'homeTitle' 25
if (-not $ui) { Write-Host 'FAIL re-login' }

# 14 - new demand
[xml]$x = $ui
Tap-Id 'promoButton' $x | Out-Null
if (Wait-Text 'formTitle') { Screenshot '14-new-demand' } else { Write-Host 'FAIL new demand' }
& $Adb shell input keyevent 4 | Out-Null
Wait-Text 'homeTitle' | Out-Null

# 15 - follow-up
& $Adb shell input swipe 540 1700 540 700 250 | Out-Null
$t = Wait-Text 'titleText'
[xml]$x = $t
$n = $x.SelectSingleNode("//node[@resource-id='com.crossborder.procurement.android:id/titleText']")
while ($n -and $n.clickable -ne 'true') { $n = $n.ParentNode }
Tap-Bounds $n.bounds
$ui = Wait-Text 'followUpButton'
[xml]$x = $ui
Tap-Id 'followUpButton' $x | Out-Null
if (Wait-Text 'eventsContainer') { Screenshot '15-follow-up' } else { Write-Host 'FAIL follow-up' }

Write-Host 'capture complete'
