param(
    [switch]$SkipTests
)

$ErrorActionPreference = "Stop"

$ProjectRoot = Split-Path -Parent $PSScriptRoot
$DistDir     = Join-Path $ProjectRoot "target\dist"
$JpkgOutDir  = Join-Path $ProjectRoot "target\jpackage"
$AppImageDir = Join-Path $JpkgOutDir "AESS"
$ReleaseDir  = Join-Path $ProjectRoot "target\release"
$IconPath    = Join-Path $ProjectRoot "assets\AESS.ico"
$HelpSrcDir  = Join-Path $ProjectRoot "docs\help"
$SamplesSrc  = Join-Path $ProjectRoot "samples"
$FallbackSmp = Join-Path $ProjectRoot "src\test\resources\sample"
$IssFile     = Join-Path $ProjectRoot "installer\aess-installer.iss"

function Assert-Tool($name) {
    if (-not (Get-Command $name -ErrorAction SilentlyContinue)) {
        throw "Required tool '$name' was not found in PATH."
    }
}

function Find-Iscc {
    $cmd = Get-Command "ISCC.exe" -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }

    $candidates = @(
        "${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe",
        "${env:ProgramFiles}\Inno Setup 6\ISCC.exe",
        "${env:LOCALAPPDATA}\Programs\Inno Setup 6\ISCC.exe"
    )
    foreach ($p in $candidates) {
        if (Test-Path $p) { return $p }
    }
    throw "Inno Setup 6 (ISCC.exe) not found. Install Inno Setup 6 or add ISCC.exe to PATH."
}

Write-Host "=== AESS Automated Build & Packaging Pipeline ===" -ForegroundColor Cyan

Assert-Tool "mvn"
Assert-Tool "java"
Assert-Tool "jpackage"
$IsccPath = Find-Iscc

if (-not (Test-Path $IconPath)) {
    Write-Host "assets\AESS.ico not found; generating default icon..." -ForegroundColor Yellow
    & (Join-Path $PSScriptRoot "generate-icon.ps1")
}

# --- Stage 1: Compile, Test, and Package (Maven) ---
Write-Host "`n[Stage 1/4] Running Maven build..." -ForegroundColor Green
Push-Location $ProjectRoot
try {
    if ($SkipTests) {
        & mvn clean package -DskipTests
    } else {
        & mvn clean verify
    }
    if ($LASTEXITCODE -ne 0) { throw "Maven build failed with exit code $LASTEXITCODE." }
} finally {
    Pop-Location
}

if (-not (Test-Path (Join-Path $DistDir "aess-1.0.0.jar"))) {
    throw "Expected JAR not found at $DistDir\aess-1.0.0.jar"
}

# --- Stage 2: Create Self-Contained App Image (jpackage) ---
Write-Host "`n[Stage 2/4] Building self-contained app image with jpackage..." -ForegroundColor Green
if (Test-Path $JpkgOutDir) {
    Remove-Item -Recurse -Force $JpkgOutDir
}
New-Item -ItemType Directory -Path $JpkgOutDir | Out-Null

# Core JDK modules required by JavaFX 21 (incl. WebView) and Gson
$jdkModules = @(
    "java.base",
    "java.desktop",
    "java.logging",
    "java.xml",
    "java.scripting",
    "java.sql",
    "java.naming",
    "java.management",
    "java.net.http",
    "jdk.jsobject",
    "jdk.xml.dom",
    "jdk.unsupported",
    "jdk.crypto.ec"
)

# If building with a JavaFX-bundled JDK (e.g., Liberica Full / Zulu FX), add FX modules too
$availableModules = (& java --list-modules) -join "`n"
if ($availableModules -match "javafx\.controls") {
    $jdkModules += @("javafx.base", "javafx.graphics", "javafx.controls", "javafx.fxml", "javafx.web", "javafx.media")
}
$moduleList = $jdkModules -join ","

$jpackageArgs = @(
    "--type", "app-image",
    "--name", "AESS",
    "--app-version", "1.0.0",
    "--vendor", "Izmir University of Economics - SE302 Team 9",
    "--description", "Automated Exam Scheduling System",
    "--input", $DistDir,
    "--dest", $JpkgOutDir,
    "--main-jar", "aess-1.0.0.jar",
    "--main-class", "edu.ieu.se302.examscheduler.AppLauncher",
    "--icon", $IconPath,
    "--add-modules", $moduleList,
    "--java-options", "-Dprism.order=sw"
)

& jpackage @jpackageArgs

if ($LASTEXITCODE -ne 0) { throw "jpackage failed with exit code $LASTEXITCODE." }

# --- Stage 3: Copy Bundled Documentation, Icon & Samples ---
Write-Host "`n[Stage 3/4] Copying offline Help, icon, and sample data..." -ForegroundColor Green
$HelpDest = Join-Path $AppImageDir "docs\help"
New-Item -ItemType Directory -Path $HelpDest -Force | Out-Null
Copy-Item -Path (Join-Path $HelpSrcDir "*") -Destination $HelpDest -Recurse -Force -Exclude ".gitkeep"

Copy-Item -Path $IconPath -Destination (Join-Path $AppImageDir "AESS.ico") -Force

$SamplesDest = Join-Path $AppImageDir "samples"
New-Item -ItemType Directory -Path $SamplesDest -Force | Out-Null
if ((Test-Path $SamplesSrc) -and ((Get-ChildItem $SamplesSrc -File | Where-Object Name -ne ".gitkeep").Count -gt 0)) {
    Copy-Item -Path (Join-Path $SamplesSrc "*") -Destination $SamplesDest -Recurse -Force -Exclude ".gitkeep"
} elseif (Test-Path $FallbackSmp) {
    Copy-Item -Path (Join-Path $FallbackSmp "*") -Destination $SamplesDest -Recurse -Force -Exclude ".gitkeep"
}

# --- Stage 4: Build Single Windows Installer (Inno Setup) ---
Write-Host "`n[Stage 4/4] Compiling Windows installer with Inno Setup..." -ForegroundColor Green
New-Item -ItemType Directory -Path $ReleaseDir -Force | Out-Null

& $IsccPath $IssFile
if ($LASTEXITCODE -ne 0) { throw "Inno Setup (ISCC.exe) failed with exit code $LASTEXITCODE." }

$SetupExe = Join-Path $ReleaseDir "AESS-Setup-1.0.0.exe"
if (-not (Test-Path $SetupExe)) {
    throw "Installer was not generated at $SetupExe"
}

$sizeMB = [Math]::Round((Get-Item $SetupExe).Length / 1MB, 2)
Write-Host "`nSUCCESS: $SetupExe ($sizeMB MB)" -ForegroundColor Cyan