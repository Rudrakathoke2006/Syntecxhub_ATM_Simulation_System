# RBU Bank ATM - Build & Run (PowerShell)
Write-Host ""
Write-Host "  ======================================" -ForegroundColor Cyan
Write-Host "    RBU Bank ATM - Build System" -ForegroundColor Cyan
Write-Host "  ======================================" -ForegroundColor Cyan
Write-Host ""

# Create necessary directories
if (-not (Test-Path "out")) {
    New-Item -ItemType Directory -Path "out" | Out-Null
}
if (-not (Test-Path "logs")) {
    New-Item -ItemType Directory -Path "logs" | Out-Null
}

# Compile Java files
Write-Host "  [1/2] Compiling Java sources..." -ForegroundColor Yellow
$javacArgs = @("-d", "out", "-encoding", "UTF-8", "src\atm\*.java")
$compileResult = Start-Process -FilePath "javac" -ArgumentList $javacArgs -Wait -NoNewWindow -PassThru

if ($compileResult.ExitCode -ne 0) {
    Write-Host "  X  Compilation failed. Install Java 11+ and ensure javac is on PATH." -ForegroundColor Red
    exit 1
}
Write-Host "  OK Compilation successful." -ForegroundColor Green
Write-Host ""

# Run the ATM
Write-Host "  [2/2] Starting ATM Simulation..." -ForegroundColor Yellow
Write-Host ""
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$javaArgs = @(
    "-cp", "out",
    "-Dfile.encoding=UTF-8",
    "-Duser.dir=$PWD",
    "atm.Main"
)
Start-Process -FilePath "java" -ArgumentList $javaArgs -NoNewWindow -Wait
