param(
    [string]$Device = "",
    [string]$Package = "dev.jape.shoutcastplayer",
    [string]$Activity = "dev.jape.shoutcastplayer.MainActivity",
    [string]$OutDir = "screenshots",
    [ValidateSet("dark", "light", "auto")]
    [string]$Theme = "dark",
    [int]$FavoriteCount = 3
)

$ErrorActionPreference = "Stop"
$global:ScreenW = 0
$global:ScreenH = 0
$script:Device = @()

function Invoke-Adb {
    param([Parameter(ValueFromRemainingArguments=$true)]$Rest)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'SilentlyContinue'
    & adb @($script:Device) @Rest 2>&1 | Out-Null
    $ErrorActionPreference = $prev
}
function Invoke-AdbOut {
    param([Parameter(ValueFromRemainingArguments=$true)]$Rest)
    $prev = $ErrorActionPreference
    $ErrorActionPreference = 'SilentlyContinue'
    $out = & adb @($script:Device) @Rest 2>&1
    $ErrorActionPreference = $prev
    $out
}

function Get-TopActivity {
    $line = (Invoke-AdbOut shell dumpsys activity activities) | Select-String "topResumedActivity" | Select-Object -First 1
    if ($line -match 'u0\s+(\S+)\s') { return $matches[1] }
    return ""
}

function Initialize {
    param([string]$D)
    $script:Device = if ($D) { @('-s', $D) } else { @() }

    $size = (Invoke-AdbOut shell wm size) -replace '.*:\s*' -replace '\s*$'
    $parts = $size -split 'x'
    $global:ScreenW = [int]$parts[0]
    $global:ScreenH = [int]$parts[1]
    Write-Host "Device: $(if ($D) { $D } else { 'default' })  Screen: ${global:ScreenW}x${global:ScreenH}"

    New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

    switch ($Theme) {
        "dark"  { Invoke-Adb shell "cmd uimode night yes" }
        "light" { Invoke-Adb shell "cmd uimode night no" }
        "auto"  { Invoke-Adb shell "cmd uimode night auto" }
    }
    Start-Sleep -Milliseconds 800

    Invoke-Adb shell input keyevent KEYCODE_WAKEUP
    Invoke-Adb shell wm dismiss-keyguard
    Invoke-Adb shell settings put system screen_off_timeout 600000
    Wait-Ms 500

    $exists = Invoke-AdbOut shell pm list packages $Package
    if ($LASTEXITCODE -ne 0 -or -not $exists) {
        throw "Paquete $Package no instalado. Instalalo con: adb install -r app\build\outputs\apk\debug\app-debug.apk"
    }
}

function Wait-Ms { param([int]$Ms = 1000) Start-Sleep -Milliseconds $Ms }

function Tap-F {
    param([double]$XFrac, [double]$YFrac)
    $x = [int]($XFrac * $global:ScreenW)
    $y = [int]($YFrac * $global:ScreenH)
    Invoke-Adb shell input tap $x $y
    Wait-Ms 800
}

function Press { param([string]$Code) Invoke-Adb shell input keyevent $Code; Wait-Ms 500 }

function Tap-ByText {
    param([string]$Pattern)
    Invoke-Adb shell uiautomator dump /sdcard/u.xml | Out-Null
    $prevErr = $ErrorActionPreference; $ErrorActionPreference = 'SilentlyContinue'
    & adb @($script:Device) pull /sdcard/u.xml "$OutDir/.ui.xml" 2>&1 | Out-Null
    $ErrorActionPreference = $prevErr
    $c = Get-Content -Raw "$OutDir/.ui.xml" -ErrorAction SilentlyContinue
    if (-not $c) { Write-Warning "  No se pudo leer la UI para '$Pattern'"; return $false }
    $m = [regex]::Match($c, "(?:content-desc=|text=)`"$Pattern`"[^>]*?bounds=`"\[(\d+),(\d+)\]\[(\d+),(\d+)\]`"")
    if (-not $m.Success) { Write-Warning "  No se encontro '$Pattern' en la UI"; return $false }
    $x = [int](([int]$m.Groups[1].Value + [int]$m.Groups[3].Value) / 2)
    $y = [int](([int]$m.Groups[2].Value + [int]$m.Groups[4].Value) / 2)
    Invoke-Adb shell input tap $x $y
    Wait-Ms 900
    return $true
}

function Capture {
    param([string]$Name)
    $path = Join-Path $OutDir "$Name.png"
    Invoke-Adb shell input keyevent KEYCODE_WAKEUP
    Invoke-Adb shell wm dismiss-keyguard
    Invoke-Adb shell screencap -p /sdcard/.capture.png
    $prevErr = $ErrorActionPreference; $ErrorActionPreference = 'SilentlyContinue'
    & adb @($script:Device) pull /sdcard/.capture.png $path 2>&1 | Out-Null
    $ErrorActionPreference = $prevErr
    Invoke-Adb shell rm /sdcard/.capture.png
    $bytes = (Get-Item $path).Length
    if ($bytes -lt 10KB) {
        Write-Warning "  $path parece vacio ($bytes bytes). Revisa que el device este desbloqueado."
    } else {
        Write-Host "  -> $path  ($([math]::Round($bytes/1KB)) KB)"
    }
}

function Dismiss-PermissionDialog {
    param([int]$MaxWaitMs = 8000)
    $elapsed = 0
    while ($elapsed -lt $MaxWaitMs) {
        $top = Get-TopActivity
        if ($top -notmatch 'permissioncontroller') { return $false }
        Invoke-Adb shell uiautomator dump /sdcard/u.xml | Out-Null
        Invoke-Adb pull /sdcard/u.xml "$OutDir/.ui.xml" 2>&1 | Out-Null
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

function Wait-ForStationList {
    param([int]$MaxWaitMs = 15000)
    $elapsed = 0
    while ($elapsed -lt $MaxWaitMs) {
        Invoke-Adb shell uiautomator dump /sdcard/u.xml | Out-Null
        Invoke-Adb pull /sdcard/u.xml "$OutDir/.ui.xml" 2>&1 | Out-Null
        $c = Get-Content -Raw "$OutDir/.ui.xml" -ErrorAction SilentlyContinue
        if ($c) {
            if ($c -match 'Favoritos' -and $c -notmatch 'Cargando') { return $true }
        }
        Wait-Ms 800
        $elapsed += 800
    }
    return $false
}

function Launch-App {
    Invoke-Adb shell am force-stop $Package
    Wait-Ms 800
    Invoke-Adb shell am start -n "$Package/$Activity"
    Wait-Ms 8000
    $dismissed = Dismiss-PermissionDialog
    if ($dismissed) { Write-Host "  (dialogo de permiso cerrado)" }
}

Initialize -D $Device

Write-Host ""
Write-Host "[1/5] Home"
Launch-App
Capture "01-home"

Write-Host ""
Write-Host "  Agregando $FavoriteCount favoritos..."
for ($i = 0; $i -lt $FavoriteCount; $i++) {
    $y = 0.28 + ($i * 0.125)
    Tap-F 0.90 $y
}
Wait-Ms 800

Write-Host ""
Write-Host "[2/5] Player"
Tap-F 0.50 0.28
Wait-Ms 3500
Capture "02-player"

Write-Host ""
Write-Host "[3/5] Categories"
Press KEYCODE_BACK
Wait-Ms 1500
Tap-ByText "Más opciones"
Tap-ByText "Categorías"
Wait-Ms 2000
Capture "03-categories"

Write-Host ""
Write-Host "[4/5] Favorites"
Press KEYCODE_BACK
Wait-Ms 1500
Tap-ByText "Favoritos"
Wait-Ms 2000
Capture "04-favorites"

Write-Host ""
Write-Host "[5/5] Blacklist"
Press KEYCODE_BACK
Wait-Ms 1500
Tap-ByText "Más opciones"
Tap-ByText "Emisoras bloqueadas"
Wait-Ms 2000
Capture "05-blacklist"

Invoke-Adb shell settings put system screen_off_timeout 60000

Remove-Item "$OutDir/.ui.xml" -ErrorAction SilentlyContinue

Write-Host ""
Write-Host "Listo. Screenshots en: $(Resolve-Path $OutDir)/"
Write-Host ""
Write-Host "Screenshots opcionales que conviene tomar a mano:"
Write-Host "  - Home + mini player visible (volver del player, ya queda la mini)"
Write-Host "  - Busqueda con resultados: tap en la search bar, escribir 'jazz', esperar"
Write-Host "  - Tema claro: correr de nuevo con -Theme light"
