param(
    [string]$Version = "1.0.0"
)

$ErrorActionPreference = "Stop"

$ProjectRoot = Split-Path -Parent $PSScriptRoot
$ReleaseDir  = Join-Path $ProjectRoot "target\release"
$OutZip      = Join-Path $ReleaseDir "AESS-$Version-source.zip"

if (-not (Get-Command "git" -ErrorAction SilentlyContinue)) {
    throw "Required tool 'git' was not found in PATH."
}

Push-Location $ProjectRoot
try {
    $dirty = & git status --porcelain
    if ($dirty) {
        Write-Warning "Working tree has uncommitted changes. Only committed files in HEAD will be archived."
    }

    New-Item -ItemType Directory -Path $ReleaseDir -Force | Out-Null
    if (Test-Path $OutZip) {
        Remove-Item -Force $OutZip
    }

    & git archive --format=zip --prefix="AESS-$Version-source/" HEAD -o $OutZip
    if ($LASTEXITCODE -ne 0) {
        throw "git archive failed with exit code $LASTEXITCODE."
    }
} finally {
    Pop-Location
}

$sizeKB = [Math]::Round((Get-Item $OutZip).Length / 1KB, 1)
Write-Host "SUCCESS: $OutZip ($sizeKB KB)" -ForegroundColor Cyan