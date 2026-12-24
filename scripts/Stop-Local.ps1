$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$pidFile = Join-Path $projectRoot '.runtime\processes.json'
if (!(Test-Path $pidFile)) { Write-Host 'No processes were recorded by Start-Local.ps1'; exit }
foreach ($item in @(Get-Content $pidFile -Raw | ConvertFrom-Json)) {
    if (!$item) { continue }
    $process = Get-CimInstance Win32_Process -Filter "ProcessId=$($item.Id)" -ErrorAction SilentlyContinue
    if ($process -and $process.CommandLine -and $process.CommandLine.Contains($projectRoot)) {
        Stop-Process -Id $item.Id
        Write-Host "Stopped $($item.Name)"
    }
}
