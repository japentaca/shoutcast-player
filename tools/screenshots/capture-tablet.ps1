param(
    [string]$Device = "10HF35FCNP0009B",
    [string]$Package = "dev.jape.shoutcastplayer",
    [string]$Activity = "dev.jape.shoutcastplayer.MainActivity",
    [int]$Width = 1280,
    [int]$Height = 800,
    [string]$OutDir = "play-store\tablet-7",
    [ValidateSet("dark", "light", "auto")]
    [string]$Theme = "dark",
    [int]$FavoriteCount = 3
)

$ErrorActionPreference = "Stop"
$global:ScreenW = 0
$global:ScreenH = 0
$script:Dev = if ($Device) { @('-s', $Device) } else { @() }

function Invoke-Adb { & adb @($script:Dev) @args 2>&1 | Out-Null }
function Invoke-AdbOut { & adb @($script:Dev) @args 2>&1 }
function Get-TopActivity {
    $line = (Invoke-AdbOut shell dumpsys activity activities) | Select-String "topResumedActivity" | Select-Object -First 1
    if ($line -match 'u0\s+(\S+)\s') { return $matches[1] }
    return ""
}

function Wait-Ms { param([int]$Ms = 1000) Start-Sleep -Milliseconds $Ms }
function Tap-XY { param([int]$X, [int]$Y) Invoke-Adb shell input tap $X $Y; Wait-Ms 800 }
function Press { param([string]$Code) Invoke-Adb shell input keyevent $Code; Wait-Ms 500 }

function Capture {
    param([string]$Name)
    $path = Join-Path $OutDir "$Name.png"
    Invoke-Adb shell screencap -p /sdcard/.capture.png
    $prevErr = $ErrorActionPreference; $ErrorActionPreference = 'SilentlyContinue'
    & adb @($script:Dev) pull /sdcard/.capture.png $path 2>&1 | Out-Null
    $ErrorActionPreference = $prevErr
    Invoke-Adb shell rm /sdcard/.capture.png
    $bytes = (Get-Item $path).Length
    Write-Host "  -> $Name.png  ($([math]::Round($bytes/1KB)) KB, ${global:ScreenW}x${global:ScreenH})"
}

function Dismiss-PermissionDialog {
    param([int]$MaxWaitMs = 6000)
    $elapsed = 0
    while ($elapsed -lt $MaxWaitMs) {
        $top = Get-TopActivity
        if ($top -notmatch 'permissioncontroller') { return $false }
    Invoke-Adb shell uiautomator dump /sdcard/u.xml | Out-Null
    $prevErr = $ErrorActionPreference; $ErrorActionPreference = 'SilentlyContinue'
    & adb @($script:Dev) pull /sdcard/u.xml "$OutDir/.ui.xml" 2>&1 | Out-Null
    $ErrorActionPreference = $prevErr
        $c = Get-Content -Raw "$OutDir/.ui.xml" -ErrorAction SilentlyContinue
        if ($c) {
            $m = [regex]::Match($c, 'text="No permitir"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"')
            if ($m.Success) {
                $cx = [int](([int]$m.Groups[1].Value + [int]$m.Groups[3].Value) / 2)
                $cy = [int](([int]$m.Groups[2].Value + [int]$m.Groups[4].Value) / 2)
                Invoke-Adb shell input tap $cx $cy
                Wait-Ms 1500
                return $true
            }
        }
        Wait-Ms 500
        $elapsed += 500
    }
    return $false
}

function Find-ButtonCenter {
    param([string]$DumpFile, [string]$ContentDescPattern)
    $c = Get-Content -Raw $DumpFile -ErrorAction SilentlyContinue
    if (-not $c) { return $null }
    $m = [regex]::Match($c, "content-desc=`"$ContentDescPattern`"[^>]*?bounds=`"\[(\d+),(\d+)\]\[(\d+),(\d+)\]`"")
    if ($m.Success) {
        return @{
            x = [int](([int]$m.Groups[1].Value + [int]$m.Groups[3].Value) / 2)
            y = [int](([int]$m.Groups[2].Value + [int]$m.Groups[4].Value) / 2)
        }
    }
    return $null
}

function Find-FirstRow {
    param([string]$DumpFile)
    $c = Get-Content -Raw $DumpFile -ErrorAction SilentlyContinue
    if (-not $c) { return $null }
    $matches = [regex]::Matches($c, 'clickable="true"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"')
    foreach ($m in $matches) {
        $x1 = [int]$m.Groups[1].Value
        $y1 = [int]$m.Groups[2].Value
        $x2 = [int]$m.Groups[3].Value
        $y2 = [int]$m.Groups[4].Value
        $cx = [int](($x1 + $x2) / 2)
        $cy = [int](($y1 + $y2) / 2)
        $w = $x2 - $x1
        if ($w -gt 400 -and $cy -gt 200 -and $cy -lt 700) {
            return @{ x = $cx; y = $cy }
        }
    }
    return $null
}

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

Invoke-Adb shell input keyevent KEYCODE_WAKEUP
Invoke-Adb shell input keyevent 82
Wait-Ms 500

Write-Host "Cambiando resolucion a ${Width}x${Height}..."
Invoke-Adb shell wm size ${Width}x${Height}
Wait-Ms 1500
$prev = $ErrorActionPreference
$ErrorActionPreference = 'SilentlyContinue'
$sizeOut = & adb @($script:Dev) shell wm size 2>&1
$ErrorActionPreference = $prev
$sizeOutText = if ($sizeOut -is [array]) { ($sizeOut -join "`n") } else { [string]$sizeOut }
$sizeLine = if ($sizeOutText -match 'Override size:\s*(\d+x\d+)') { $matches[1] } elseif ($sizeOutText -match '(\d+x\d+)') { $matches[1] } else { '720x1608' }
$parts = $sizeLine -split 'x'
$global:ScreenW = [int]$parts[0]
$global:ScreenH = [int]$parts[1]
Write-Host "Resolucion actual: ${global:ScreenW}x${global:ScreenH}"

switch ($Theme) {
    "dark"  { Invoke-Adb shell "cmd uimode night yes" }
    "light" { Invoke-Adb shell "cmd uimode night no" }
    "auto"  { Invoke-Adb shell "cmd uimode night auto" }
}
Wait-Ms 800

Write-Host "[1/2] Home"
Invoke-Adb shell am force-stop $Package
Wait-Ms 800
Invoke-Adb shell am start -n "$Package/$Activity"
Wait-Ms 2500
$dismissed = Dismiss-PermissionDialog
if ($dismissed) { Write-Host "  (dialogo descartado)" }
Wait-Ms 2000

Capture "01-home"

Write-Host "  Agregando $FavoriteCount favoritos..."
for ($i = 0; $i -lt $FavoriteCount; $i++) {
    $xRatio = 0.92
    $yRatio = 0.18 + ($i * 0.10)
    Tap-XY ([int]($xRatio * $global:ScreenW)) ([int]($yRatio * $global:ScreenH))
}
Wait-Ms 800

Write-Host "[2/2] Player"
$dumpFile = "$OutDir/.ui.xml"
Invoke-Adb shell uiautomator dump /sdcard/u.xml | Out-Null
$prevErr = $ErrorActionPreference; $ErrorActionPreference = 'SilentlyContinue'
& adb @($script:Dev) pull /sdcard/u.xml $dumpFile 2>&1 | Out-Null
$ErrorActionPreference = $prevErr
$row = Find-FirstRow -DumpFile $dumpFile
if ($row) {
    Tap-XY $row.x $row.y
} else {
    Tap-XY ([int](0.4 * $global:ScreenW)) ([int](0.20 * $global:ScreenH))
}
Wait-Ms 3500
Capture "02-player"

Remove-Item $dumpFile -ErrorAction SilentlyContinue

Write-Host "Restaurando resolucion..."
Invoke-Adb shell wm size reset
Wait-Ms 1000
Write-Host "Listo. Capturas en: $(Resolve-Path $OutDir)/"
