$ErrorActionPreference = "Stop"

$root = "D:\Final_PickME\ai-server"
$python = "$root\.venv\Scripts\python.exe"
$logDir = "$root\local_gateway\logs"

Set-Location $root

New-Item -ItemType Directory -Force -Path $logDir | Out-Null

$log = Join-Path $logDir (
    "gateway_" + (Get-Date -Format "yyyyMMdd_HHmmss") + ".log"
)

function Write-Log($message) {
    $line = "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss') $message"
    Add-Content -Path $log -Value $line -Encoding UTF8
}

Write-Log "Gateway supervisor started"

if (-not (Test-Path $python)) {
    Write-Log "Python executable not found"
    exit 1
}

$env:PYTHONIOENCODING = "utf-8"

while ($true) {

    try {
        Write-Log "Waiting for Ollama"

        $ollamaReady = $false

        for ($i = 0; $i -lt 30; $i++) {
            try {
                Invoke-RestMethod `
                    -Uri "http://127.0.0.1:11434/api/version" `
                    -TimeoutSec 3 `
                    -ErrorAction Stop | Out-Null

                $ollamaReady = $true
                break

            } catch {
                Start-Sleep -Seconds 5
            }
        }

        if (-not $ollamaReady) {
            Write-Log "Ollama unavailable; retry in 30 seconds"
            Start-Sleep -Seconds 30
            continue
        }

        Write-Log "Ollama ready"

        $listener = Get-NetTCPConnection `
            -LocalPort 8765 `
            -State Listen `
            -ErrorAction SilentlyContinue

        if ($listener) {
            Write-Log "Port 8765 already occupied; waiting"
            Start-Sleep -Seconds 30
            continue
        }

        Write-Log "Starting Uvicorn"

        $stamp = Get-Date -Format "yyyyMMdd_HHmmss"

        $process = Start-Process `
            -FilePath $python `
            -ArgumentList @(
                "-m",
                "uvicorn",
                "local_gateway.main:app",
                "--host",
                "127.0.0.1",
                "--port",
                "8765",
                "--env-file",
                ".env"
            ) `
            -WorkingDirectory $root `
            -RedirectStandardOutput "$logDir\stdout_$stamp.log" `
            -RedirectStandardError "$logDir\stderr_$stamp.log" `
            -WindowStyle Hidden `
            -PassThru

        Write-Log "Gateway PID: $($process.Id)"

        $process.WaitForExit()

        Write-Log "Gateway exited: $($process.ExitCode)"

    } catch {
        Write-Log "Supervisor error: $($_.Exception.GetType().Name)"
    }

    Write-Log "Restarting in 15 seconds"

    Start-Sleep -Seconds 15
}
