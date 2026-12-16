$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$ProjectRoot = Split-Path -Parent $PSScriptRoot
$AssetsDir   = Join-Path $ProjectRoot "assets"
$OutIco      = Join-Path $AssetsDir "AESS.ico"

if (-not (Test-Path $AssetsDir)) {
    New-Item -ItemType Directory -Path $AssetsDir | Out-Null
}

$size = 256
$bmp  = New-Object System.Drawing.Bitmap($size, $size)
$g    = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit

# Background: deep navy (#1F4E5F) with orange accent bar (#E07A2F)
$bgBrush     = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255, 31, 78, 95))
$accentBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255, 224, 122, 47))
$textBrush   = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)

$g.FillRectangle($bgBrush, 0, 0, $size, $size)
$g.FillRectangle($accentBrush, 0, 0, $size, 36)

$font = New-Object System.Drawing.Font("Segoe UI", 118, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$sf   = New-Object System.Drawing.StringFormat
$sf.Alignment     = [System.Drawing.StringAlignment]::Center
$sf.LineAlignment = [System.Drawing.StringAlignment]::Center

$rect = New-Object System.Drawing.RectangleF(0, 28, $size, ($size - 28))
$g.DrawString("A", $font, $textBrush, $rect, $sf)

# Save PNG-encoded 256x256 ICO (natively supported on Windows 10/11, jpackage & Inno Setup)
$pngStream = New-Object System.IO.MemoryStream
$bmp.Save($pngStream, [System.Drawing.Imaging.ImageFormat]::Png)
$pngBytes = $pngStream.ToArray()

$fs = [System.IO.File]::Create($OutIco)
$bw = New-Object System.IO.BinaryWriter($fs)
$bw.Write([UInt16]0)               # Reserved
$bw.Write([UInt16]1)               # Type: ICO
$bw.Write([UInt16]1)               # Image count
$bw.Write([Byte]0)                 # Width: 256 (0 = 256)
$bw.Write([Byte]0)                 # Height: 256 (0 = 256)
$bw.Write([Byte]0)                 # Color palette
$bw.Write([Byte]0)                 # Reserved
$bw.Write([UInt16]1)               # Color planes
$bw.Write([UInt16]32)              # Bits per pixel
$bw.Write([UInt32]$pngBytes.Length)# Image data size
$bw.Write([UInt32]22)              # Offset (6 + 16)
$bw.Write($pngBytes)

$bw.Dispose(); $fs.Dispose(); $pngStream.Dispose()
$font.Dispose(); $bgBrush.Dispose(); $accentBrush.Dispose(); $textBrush.Dispose()
$g.Dispose(); $bmp.Dispose()

Write-Host "Icon generated: $OutIco"