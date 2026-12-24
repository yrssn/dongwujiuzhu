param([switch]$Rebuild)
$ErrorActionPreference = 'Stop'
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$runtime = Join-Path $projectRoot '.runtime'
New-Item -ItemType Directory -Force $runtime | Out-Null
if (Test-Path 'E:\environment\jdk17\bin\java.exe') { $env:JAVA_HOME = 'E:\environment\jdk17' }
if (Test-Path 'E:\environment\nvm\v24.13.0\node.exe') { $env:Path = 'E:\environment\nvm\v24.13.0;' + $env:Path }
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { (Get-Command java).Source }
$node = (Get-Command node).Source
$npm = (Get-Command npm.cmd).Source
$jar = Join-Path $projectRoot 'backend\target\rescue-server-1.0.0.jar'
if ($Rebuild -or !(Test-Path $jar)) {
    $maven = if (Test-Path 'E:\environment\apache-maven-3.9.11\bin\mvn.cmd') { 'E:\environment\apache-maven-3.9.11\bin\mvn.cmd' } else { (Get-Command mvn.cmd).Source }
    Push-Location (Join-Path $projectRoot 'backend')
    try { & $maven -q package; if ($LASTEXITCODE) { throw 'Backend build failed' } } finally { Pop-Location }
}
foreach ($app in @('admin','mobile')) {
    if (!(Test-Path (Join-Path $projectRoot "$app\node_modules"))) {
        Push-Location (Join-Path $projectRoot $app)
        try { & $npm ci --no-audit --no-fund; if ($LASTEXITCODE) { throw "$app dependency installation failed" } } finally { Pop-Location }
    }
}
$specs = @(
    @{Name='backend';Port=8080;Exe=$java;Args=@('-jar',('"'+$jar+'"'));Dir='backend'},
    @{Name='admin';Port=5173;Exe=$node;Args=@(('"'+(Join-Path $projectRoot 'admin\node_modules\vite\bin\vite.js')+'"'),'--host','127.0.0.1','--strictPort');Dir='admin'},
    @{Name='mobile';Port=5174;Exe=$node;Args=@(('"'+(Join-Path $projectRoot 'mobile\node_modules\@dcloudio\vite-plugin-uni\bin\uni.js')+'"'),'--host','127.0.0.1');Dir='mobile'}
)
$started = @()
foreach ($spec in $specs) {
    if (Get-NetTCPConnection -LocalPort $spec.Port -State Listen -ErrorAction SilentlyContinue) {
        Write-Host "$($spec.Name): port $($spec.Port) already occupied; kept existing process."
        continue
    }
    $p = Start-Process -FilePath $spec.Exe -ArgumentList $spec.Args -WorkingDirectory (Join-Path $projectRoot $spec.Dir) -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $runtime "$($spec.Name).log") -RedirectStandardError (Join-Path $runtime "$($spec.Name).error.log")
    $started += @{Name=$spec.Name;Id=$p.Id}
}
$pidFile = Join-Path $runtime 'processes.json'
$existing = if (Test-Path $pidFile) { @(Get-Content $pidFile -Raw | ConvertFrom-Json) } else { @() }
$records = @($existing) + @($started)
ConvertTo-Json -InputObject @($records | Where-Object { $_ }) -Depth 4 | Set-Content $pidFile -Encoding UTF8
Write-Host 'Admin: http://127.0.0.1:5173'
Write-Host 'Mobile H5: http://127.0.0.1:5174'
Write-Host 'Backend: http://127.0.0.1:8080/api/health'
Write-Host "Startup is asynchronous. Logs: $runtime"
