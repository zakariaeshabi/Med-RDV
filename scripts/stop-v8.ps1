param([string[]]$Services=@())
$ErrorActionPreference='Stop'
$repo=Split-Path -Parent $PSScriptRoot
$statePath=Join-Path $repo 'data/v8-processes.json'
if (!(Test-Path -LiteralPath $statePath)) { return }
$state=@(Get-Content -Raw -LiteralPath $statePath | ConvertFrom-Json)
$remaining=@()
foreach ($entry in $state) {
    if ($Services.Count -gt 0 -and $entry.name -notin $Services) { $remaining+=$entry;continue }
    $process=Get-CimInstance Win32_Process -Filter "ProcessId=$($entry.pid)" -ErrorAction SilentlyContinue
    # Ne jamais stopper une application IntelliJ ou un PID reutilise pour autre chose.
    if ($process -and $process.CommandLine.Contains($entry.jar)) {
        Stop-Process -Id $entry.pid
        Write-Host "$($entry.name) arrete"
    }
}
ConvertTo-Json -InputObject @($remaining) | Set-Content -LiteralPath $statePath -Encoding utf8
