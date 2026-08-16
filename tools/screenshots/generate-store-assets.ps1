Add-Type -AssemblyName System.Drawing

$NAVY   = [System.Drawing.Color]::FromArgb(255, 10, 14, 39)
$ORANGE = [System.Drawing.Color]::FromArgb(255, 255, 140, 66)
$WHITE  = [System.Drawing.Color]::FromArgb(255, 255, 255, 255)
$INK    = [System.Drawing.Color]::FromArgb(255, 20, 24, 38)
$SUBTLE = [System.Drawing.Color]::FromArgb(255, 130, 135, 150)

function New-Icon {
    param([int]$Size, [string]$Path)

    $bmp = New-Object System.Drawing.Bitmap $Size, $Size
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAlias

    $s = $Size / 108.0

    $bg = New-Object System.Drawing.SolidBrush $NAVY
    $g.FillRectangle($bg, 0, 0, $Size, $Size)

    $fg = New-Object System.Drawing.SolidBrush $ORANGE
    $g.FillRectangle($fg, 0, 0, $Size, $Size)

    $border = New-Object System.Drawing.Pen ([System.Drawing.Color]::FromArgb(255, 255, 255, 255))
    $border.Width = [Math]::Max(1.0, 3 * $s)
    $g.DrawRectangle($border, [int](30*$s), [int](30*$s), [int](48*$s), [int](48*$s))

    $playPts = @(
        (New-Object System.Drawing.PointF ([float](40*$s), [float](36*$s))),
        (New-Object System.Drawing.PointF ([float](40*$s), [float](72*$s))),
        (New-Object System.Drawing.PointF ([float](60*$s), [float](54*$s)))
    )
    $g.FillPolygon((New-Object System.Drawing.SolidBrush $WHITE), $playPts)

    $wavePen = New-Object System.Drawing.Pen $WHITE
    $wavePen.Width = [Math]::Max(1.5, 4 * $s)
    $wavePen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $wavePen.EndCap   = [System.Drawing.Drawing2D.LineCap]::Round
    $waves = @(
        @{ cx = 66; cy = 54; r = 9 },
        @{ cx = 66; cy = 54; r = 5 },
        @{ cx = 66; cy = 54; r = 1.5 }
    )
    $waves | Where-Object { $_.r -gt 0.5 } | ForEach-Object {
        $cx = [double]$_.cx * $s
        $cy = [double]$_.cy * $s
        $r  = [double]$_.r  * $s
        $rect = New-Object System.Drawing.RectangleF ([float]($cx - $r)), ([float]($cy - $r)), ([float](2*$r)), ([float](2*$r))
        $g.DrawArc($wavePen, $rect, -45, 90)
    }

    $bmp.Save($Path, [System.Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $bmp.Dispose()
    Write-Host "  -> $Path  ($([math]::Round((Get-Item $Path).Length/1KB,1)) KB)"
}

function New-FeatureGraphic {
    param([string]$Path)

    $w = 1024
    $h = 500
    $bmp = New-Object System.Drawing.Bitmap $w, $h
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit

    $rect = New-Object System.Drawing.Rectangle 0, 0, $w, $h
    $lgBrush = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        $rect, $NAVY, $INK,
        [System.Drawing.Drawing2D.LinearGradientMode]::Vertical
    )
    $g.FillRectangle($lgBrush, $rect)

    for ($i = 0; $i -lt 80; $i++) {
        $rnd = New-Object System.Random
        $alpha = $rnd.Next(8, 35)
        $size = $rnd.Next(2, 6)
        $x = $rnd.Next(0, $w)
        $y = $rnd.Next(0, $h)
        $dotBrush = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb($alpha, 255, 140, 66))
        $g.FillEllipse($dotBrush, $x, $y, $size, $size)
    }

    $iconSize = 220
    $iconY = [int](($h - $iconSize) / 2)
    $iconRect = New-Object System.Drawing.Rectangle 80, $iconY, $iconSize, $iconSize

    $iconBmp = New-Object System.Drawing.Bitmap $iconSize, $iconSize
    $ig = [System.Drawing.Graphics]::FromImage($iconBmp)
    $ig.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $ig.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAlias

    $s = $iconSize / 108.0
    $ig.FillRectangle((New-Object System.Drawing.SolidBrush $ORANGE), 0, 0, $iconSize, $iconSize)
    $playPts = @(
        (New-Object System.Drawing.PointF ([float](40*$s), [float](36*$s))),
        (New-Object System.Drawing.PointF ([float](40*$s), [float](72*$s))),
        (New-Object System.Drawing.PointF ([float](60*$s), [float](54*$s)))
    )
    $ig.FillPolygon((New-Object System.Drawing.SolidBrush $WHITE), $playPts)
    $wavePen = New-Object System.Drawing.Pen $WHITE
    $wavePen.Width = [Math]::Max(1.5, 4 * $s)
    $wavePen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $wavePen.EndCap   = [System.Drawing.Drawing2D.LineCap]::Round
    $cx = [double]66 * $s; $cy = [double]54 * $s
    @(9, 5) | ForEach-Object {
        $r = [double]$_ * $s
        $rectA = New-Object System.Drawing.RectangleF ([float]($cx - $r)), ([float]($cy - $r)), ([float](2*$r)), ([float](2*$r))
        $ig.DrawArc($wavePen, $rectA, -45, 90)
    }
    $g.DrawImage($iconBmp, [System.Drawing.Rectangle]$iconRect)
    $ig.Dispose(); $iconBmp.Dispose()

    $titleFont = New-Object System.Drawing.Font("Segoe UI", 56, [System.Drawing.FontStyle]::Bold)
    $titleBrush = New-Object System.Drawing.SolidBrush $WHITE
    $titlePt = New-Object System.Drawing.PointF 340, 150
    $g.DrawString("Shoutcast Player", $titleFont, $titleBrush, $titlePt)

    $taglineFont = New-Object System.Drawing.Font("Segoe UI", 26, [System.Drawing.FontStyle]::Regular)
    $taglineBrush = New-Object System.Drawing.SolidBrush $ORANGE
    $taglinePt = New-Object System.Drawing.PointF 340, 240
    $g.DrawString("Radios en vivo del mundo entero.", $taglineFont, $taglineBrush, $taglinePt)

    $subFont = New-Object System.Drawing.Font("Segoe UI", 20, [System.Drawing.FontStyle]::Regular)
    $subBrush = New-Object System.Drawing.SolidBrush $SUBTLE
    $subPt = New-Object System.Drawing.PointF 340, 285
    $g.DrawString("Sin anuncios. Sin registro. Sin tracking.", $subFont, $subBrush, $subPt)

    $bmp.Save($Path, [System.Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $bmp.Dispose()
    Write-Host "  -> $Path  ($([math]::Round((Get-Item $Path).Length/1KB,1)) KB)"
}

New-Icon -Size 512 -Path "play-store\icon-512.png"
New-FeatureGraphic -Path "play-store\feature-graphic-1024x500.png"
