param([string]$JavaHome=$env:JAVA_HOME, [switch]$SkipInfrastructure)
$ErrorActionPreference='Stop'
$repo=Split-Path -Parent $PSScriptRoot
Set-Location -LiteralPath $repo
if (!$JavaHome) {
    $jdk=Get-ChildItem -LiteralPath "$env:USERPROFILE\.jdks" -Directory -ErrorAction SilentlyContinue |
        Where-Object Name -Like '*17*' | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if ($jdk) { $JavaHome=$jdk.FullName }
}
$java=if ($JavaHome) { Join-Path $JavaHome 'bin\java.exe' } else { (Get-Command java -ErrorAction Stop).Source }
New-Item -ItemType Directory -Force -Path 'data','logs/v8' | Out-Null
if (!$SkipInfrastructure) {
    docker compose up -d kafka kafka-ui
    if (!(Get-NetTCPConnection -State Listen -LocalPort 1025 -ErrorAction SilentlyContinue)) {
        docker compose --profile mail up -d mailpit
    }
    if ($LASTEXITCODE -ne 0) { throw 'Infrastructure Docker indisponible' }
    & "$PSScriptRoot\create-topics.ps1"
}
$statePath=Join-Path $repo 'data/v8-processes.json'
$state=@()
if (Test-Path -LiteralPath $statePath) { $state=@(Get-Content -Raw -LiteralPath $statePath | ConvertFrom-Json) }
$apps=@(
    @{name='config-server';port=8888;path='/service-patients/default'},
    @{name='eureka-server';port=8761;path='/'},
    @{name='service-patients';port=8082;path='/api/ping'},
    @{name='service-praticiens';port=8081;path='/api/ping'},
    @{name='service-rendezvous';port=8083;path='/api/ping'},
    @{name='service-notifications';port=8084;path='/api/ping'},
    @{name='api-gateway';port=8080;path=''}
)
foreach ($app in $apps) {
    if (Get-NetTCPConnection -State Listen -LocalPort $app.port -ErrorAction SilentlyContinue) {
        Write-Host "$($app.name) deja demarre sur $($app.port)"; continue
    }
    $jar=Join-Path $repo "$($app.name)/target/$($app.name)-0.0.1-SNAPSHOT.jar"
    if (!(Test-Path -LiteralPath $jar)) { throw "Compiler d'abord : jar absent $jar" }
    $process=Start-Process -FilePath $java -ArgumentList @('-Xms64m','-Xmx256m','-jar',('"'+$jar+'"')) `
        -WorkingDirectory $repo -WindowStyle Hidden -PassThru `
        -RedirectStandardOutput (Join-Path $repo "logs/v8/$($app.name).log") `
        -RedirectStandardError (Join-Path $repo "logs/v8/$($app.name).err.log")
    $state=@($state | Where-Object name -NE $app.name)
    $state+=@{name=$app.name;pid=$process.Id;jar=$jar;startedAt=(Get-Date).ToString('o')}
    ConvertTo-Json -InputObject @($state) | Set-Content -LiteralPath $statePath -Encoding utf8
    $ready=$false
    for ($i=0; $i -lt 120; $i++) {
        if ($process.HasExited) { throw "$($app.name) arrete : voir logs/v8" }
        if (Get-NetTCPConnection -State Listen -LocalPort $app.port -ErrorAction SilentlyContinue) {
            if (!$app.path) { $ready=$true; break }
            try {
                $response=Invoke-WebRequest "http://127.0.0.1:$($app.port)$($app.path)" -TimeoutSec 5
                if ($response.StatusCode -eq 200) { $ready=$true; break }
            } catch { }
        }
        Start-Sleep -Seconds 1
    }
    if (!$ready) { throw "Demarrage trop long : $($app.name), voir logs/v8" }
    Write-Host "$($app.name) demarre, PID $($process.Id), port $($app.port)"
}
Write-Host 'Med-RDV V8 pret. Eureka : http://localhost:8761/ ; Kafka UI : http://localhost:8090/ ; Mailpit : http://localhost:8025/'
