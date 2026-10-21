# Tests focales; default con dobles, -SpringPreflight usa contexto propio vivo y Maven real.
param([switch]$SpringPreflight, [string]$Manifest, [string]$WorkDirectory)
$ErrorActionPreference='Stop'
Set-StrictMode -Version Latest
. (Join-Path $PSScriptRoot 'local-mysql-guard.ps1')
if ($SpringPreflight) {
    $context=Get-Content -LiteralPath $Manifest -Raw | ConvertFrom-Json
    Assert-LocalMysqlOwned $context
    $backend=(Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
    $listener=New-Object Net.Sockets.TcpListener([Net.IPAddress]::Loopback,0)
    $listener.Start()
    $alternate="jdbc:mysql://127.0.0.1:$($listener.LocalEndpoint.Port)/synthetic_guard_only"
    $cases=@(
        @{Env='SPRING_DATASOURCE_HIKARI_JDBC_URL'; Value=$alternate},
        @{Env='SPRING_DATASOURCE_HIKARI_JDBCURL'; Value=$alternate},
        @{Env='SPRING_DATASOURCE_HIKARI_USERNAME'; Value='distinct_test_user'},
        @{Property='spring.datasource.hikari.jdbc-url'; Value=$alternate},
        @{Property='spring.datasource.hikari.jdbcUrl'; Value=$alternate},
        @{Property='spring.datasource.hikari.username'; Value='distinct_test_user'},
        @{Property='spring.datasource.hikari.data-source-class-name'; Value='example.AlternativeFactory'},
        @{Property='spring.datasource.jndi-name'; Value='java:comp/env/alternative'},
        @{Property='spring.jpa.properties.hibernate.connection.url'; Value=$alternate},
        @{Property='hikaricp.configurationFile'; Value=(Join-Path (Split-Path $Manifest) 'not-loaded-pool.properties')}
    )
    try {
        $index=0
        foreach ($case in $cases) {
            Assert-LocalMysqlOwned $context # Contexto válido, no rechazo por metadata ausente.
            $arguments=@('test','-Dtest=GeographicMySqlIntegrationTest')
            $child=@{}
            if ($case.ContainsKey('Env')) { $child[$case.Env]=$case.Value }
            else { $arguments+="-D$($case.Property)=$($case.Value)" }
            $result=Invoke-VerificationProcess (Join-Path $backend 'mvnw.cmd') $arguments $backend -ChildEnvironment $child
            $index++
            # No imprimir propiedades/URL/contraseña; guardar sólo recibo saneado.
            if ($result.ExitCode -eq 0 -or $result.Out -notmatch 'Overrides de pool/factory no admitidos antes de Hikari/JPA' -or
                $result.Out -match 'HikariPool-\d+ - Start|Initialized JPA EntityManagerFactory' -or $listener.Pending()) {
                $diagnostic=$result.Out + "`n" + $result.Error
                if ($env:MUSICMATCH_MYSQL031_PASSWORD) { $diagnostic=$diagnostic.Replace($env:MUSICMATCH_MYSQL031_PASSWORD,'<redacted>') }
                $diagnostic=[regex]::Replace($diagnostic,'(?i)(password|secret|token)\s*[=:]\s*\S+','$1=<redacted>')
                [IO.File]::WriteAllText((Join-Path (Split-Path $Manifest) "spring-negative-$index.failed.log"),$diagnostic)
                throw "Negativo Spring $index no acreditó rechazo antes de conectar."
            }
            "NEGATIVE Spring $index exit=$($result.ExitCode) expected; Hikari/JPA not started; alternate connections=0"
        }
    } finally { $listener.Stop() }
    return
}
$script:checks=0
$script:mutations=0
$script:reads=0
$run='a' * 32
$context=[pscustomobject]@{RunId=$run; Owner='MUMA-036'; Change='MUMA-031';
    ContainerName="musicmatch-036-$run"; Volume="musicmatch-036-$run-data";
    VolumeCreated='2026-10-21T00:00:00Z'; Cid=('b' * 64);
    Image='sha256:a532724022429812ec797c285c1b540a644c15e248579c6bfdf12a8fbaab4964';
    Url='jdbc:mysql://127.0.0.1:13306/musicmatch_qa031?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'; User='root';
    Bind='127.0.0.1';HostPort=13306;ContainerPort=3306;Mount='/var/lib/mysql';
    Engine=[pscustomobject]@{Endpoint='npipe:////./pipe/dockerDesktopLinuxEngine';DaemonId='test-daemon-id';SelectionSource='test'};
    UpdatedUtc='';Stage='prepared';Outcome='in-progress';VolumeStatus='not-attempted';ContainerStatus='not-attempted';CleanupStatus='not-started'}
$validTarget=@{Id=$context.Cid; Name="/$($context.ContainerName)"; Image=$context.Image; State=@{Running=$true};
    Config=@{Labels=@{project='musicmatch';change='MUMA-031';'managed-by'='MUMA-036';'run-id'=$run}};
    HostConfig=@{NetworkMode='bridge';Privileged=$false;PortBindings=@{'3306/tcp'=@(@{HostIp='127.0.0.1';HostPort='13306'})}};
    NetworkSettings=@{Ports=@{'3306/tcp'=@(@{HostIp='127.0.0.1';HostPort='13306'})}};
    Mounts=@(@{Type='volume';Name=$context.Volume;Destination='/var/lib/mysql';RW=$true})}
$validVolume=@{Name=$context.Volume;CreatedAt=$context.VolumeCreated;Driver='local';Options=$null;
    Labels=@{project='musicmatch';change='MUMA-031';'managed-by'='MUMA-036';'run-id'=$run}}
function Reset-Fakes {
    $script:target=$validTarget | ConvertTo-Json -Depth 10 | ConvertFrom-Json
    $script:volume=$validVolume | ConvertTo-Json -Depth 10 | ConvertFrom-Json
    $script:mutations=0; $script:reads=0
}
function Invoke-LocalDocker([string[]]$Arguments, $Engine) {
    if ($Arguments[0] -eq 'inspect') { $script:reads++; return ConvertTo-Json -InputObject @($script:target) -Depth 10 }
    if ($Arguments[0] -eq 'volume' -and $Arguments[1] -eq 'inspect') { $script:reads++; return ConvertTo-Json -InputObject @($script:volume) -Depth 10 }
    if ($Arguments[0] -eq 'container' -and $Arguments[1] -eq 'ls') { $script:reads++; return $context.ContainerName }
    if ($Arguments[0] -eq 'volume' -and $Arguments[1] -eq 'ls') { $script:reads++; return $context.Volume }
    $script:mutations++
    'SIMULATED mutation'
}
function Reject([string]$Name,[scriptblock]$Action) {
    $rejected=$false
    try { & $Action | Out-Null } catch { $rejected=$true }
    if (!$rejected -or $script:mutations -ne 0) { throw "${Name}: no rechazó antes de mutar." }
    $script:checks++; "OK $Name; mutaciones=0; lecturas=$script:reads"
}
Reset-Fakes
Invoke-OwnedMysqlDocker $context @('exec',$context.Cid,'SIMULATION') | Out-Null
if ($script:mutations -ne 1 -or $script:reads -ne 2) { throw 'Control positivo del doble no alcanzó la operación.' }
$script:checks++; 'OK control positivo SIMULADO; mutaciones=1'
foreach ($bad in @(
    $context.Url.Replace('127.0.0.1','localhost'), $context.Url.Replace('127.0.0.1','remote.example'),
    $context.Url.Replace('127.0.0.1','root:password@127.0.0.1'), $context.Url.Replace('127.0.0.1','127.0.0.1,other'),
    $context.Url.Replace('13306','13336'), $context.Url.Replace('musicmatch_qa031','musicmatch_qa031_extra'),
    $context.Url.Split('?')[0], ($context.Url + '&allowLoadLocalInfile=true'), $context.Url.Replace('UTC','LOCAL'),
    ($context.Url + '#suffix'), ($context.Url + '&connectionTimeZone=UTC')
)) {
    Reset-Fakes
    Reject 'URL inválida' { Assert-LocalMysqlUrl $bad }
}
Reset-Fakes; Reject 'usuario distinto' { Assert-LocalMysqlUrl $context.Url 'admin' }
foreach ($change in @(
    { $script:target.Id='c' * 64 }, { $script:target.Config.Labels.project='foreign' },
    { $script:target.Config.Labels.change='MUMA-036' }, { $script:target.Config.Labels.'managed-by'='other' },
    { $script:target.Config.Labels.'run-id'='d' * 32 }, { $script:target.State.Running=$false },
    { $script:target.HostConfig.PortBindings.'3306/tcp'[0].HostIp='0.0.0.0' },
    { $script:target.HostConfig.PortBindings.'3306/tcp'[0].HostPort='3306' },
    { $script:target.NetworkSettings.Ports.'3306/tcp'[0].HostIp='::' },
    { $script:target.Mounts[0].Type='bind' }, { $script:target.Mounts[0].Name='foreign' },
    { $script:target.Mounts+= $script:target.Mounts[0] }, { $script:volume.Labels.'run-id'='wrong' },
    { $script:volume.CreatedAt='changed' }, { $script:volume.Options=@{device='/foreign'} }
)) {
    Reset-Fakes; & $change
    Reject 'identidad Docker alterada' { Invoke-OwnedMysqlDocker $context @('exec',$context.Cid,'SIMULATION') }
    if ($script:target.State.Running) {
        Reject 'limpieza identidad alterada' { Assert-LocalMysqlOwned $context -AllowStopped }
    } else {
        Assert-LocalMysqlOwned $context -AllowStopped
        $script:checks++; 'OK limpieza permite detenido con identidad exacta; mutaciones=0'
    }
}
Reset-Fakes
$old=$context.Volume; $context.Volume='foreign'
Reject 'metadata manipulada' { Invoke-OwnedMysqlDocker $context @('exec',$context.Cid,'SIMULATION') }
$context.Volume=$old
Reset-Fakes; Reject 'nombre/volumen preexistentes' { Assert-LocalMysqlNewResources $context.ContainerName $context.Volume }
Reset-Fakes
$listener=New-Object Net.Sockets.TcpListener([Net.IPAddress]::Loopback,13306)
try { $listener.Start(); Reject 'puerto ocupado' { Assert-LocalMysqlPorts } } finally { $listener.Stop() }
Reset-Fakes
$listener=New-Object Net.Sockets.TcpListener([Net.IPAddress]::IPv6Loopback,13306)
try {
    $listener.Server.DualMode=$false; $listener.Start()
    Reject 'puerto IPv6 ocupado' { Assert-LocalMysqlPorts }
} finally { $listener.Stop() }
# Cargar funciones reales: selección de engine sin contactar endpoints remotos.
. (Join-Path $PSScriptRoot 'local-mysql-guard.ps1')
function Get-Command { [pscustomobject]@{Source='docker-simulado.exe'} }
$script:daemonCalls=0; $script:targetCalls=0; $script:fakeEndpoint=$context.Engine.Endpoint
function Invoke-VerificationProcess($File,[string[]]$Arguments,$WorkingDirectory,[int]$TimeoutSeconds,[hashtable]$ChildEnvironment) {
    if ($Arguments[0] -eq 'context') {
        if ($Arguments[1] -eq 'show') { $out='current-test' }
        else { $out=ConvertTo-Json -InputObject @(@{Endpoints=@{docker=@{Host=$script:fakeEndpoint}}}) -Depth 5 }
    } else {
        if ($Arguments[0] -cne '--host' -or $Arguments[1] -cne $context.Engine.Endpoint) { throw 'CLI no fijó endpoint.' }
        foreach ($key in @('DOCKER_HOST','DOCKER_CONTEXT','DOCKER_TLS_VERIFY','DOCKER_CERT_PATH')) {
            if (!$ChildEnvironment.ContainsKey($key) -or $null -ne $ChildEnvironment[$key]) { throw 'Selección ambiental no neutralizada sólo en hijo.' }
        }
        if ($Arguments[2] -eq 'info') { $script:daemonCalls++; $out='test-daemon-id|Docker Desktop|linux' }
        else { $script:targetCalls++; $out='simulated' }
    }
    [pscustomobject]@{ExitCode=0;Out=$out;Error=''}
}
$savedDocker=@{}
foreach ($key in @('DOCKER_HOST','DOCKER_CONTEXT','DOCKER_TLS_VERIFY','DOCKER_CERT_PATH')) {
    $savedDocker[$key]=[Environment]::GetEnvironmentVariable($key,'Process')
    [Environment]::SetEnvironmentVariable($key,$null,'Process')
}
try {
    foreach ($case in @('host-ssh','host-tcp-context-wins','env-context-remote','global-context-remote','unknown-pipe')) {
        $env:DOCKER_HOST=$null; $env:DOCKER_CONTEXT=$null; $script:fakeEndpoint=$context.Engine.Endpoint
        switch ($case) {
            'host-ssh' { $env:DOCKER_HOST='ssh://remote.invalid' }
            'host-tcp-context-wins' { $env:DOCKER_HOST='tcp://remote.invalid:2375'; $env:DOCKER_CONTEXT='local-context' }
            'env-context-remote' { $env:DOCKER_CONTEXT='remote-context'; $script:fakeEndpoint='ssh://remote.invalid' }
            'global-context-remote' { $script:fakeEndpoint='tcp://remote.invalid:2375' }
            'unknown-pipe' { $script:fakeEndpoint='npipe:////./pipe/unaccredited' }
        }
        $script:daemonCalls=0; $script:targetCalls=0; Reset-Fakes
        Reject $case { Resolve-LocalDockerEngine }
        if ($script:daemonCalls -ne 0 -or $script:targetCalls -ne 0) { throw 'Selección negativa contactó engine.' }
    }
    $env:DOCKER_HOST=$null; $env:DOCKER_CONTEXT=$null; $script:fakeEndpoint=$context.Engine.Endpoint
    $engine=Resolve-LocalDockerEngine
    $env:DOCKER_HOST='tcp://changed.invalid:2375'; $env:DOCKER_CONTEXT='changed-after-preflight'
    Invoke-LocalDocker @('version') -Engine $engine | Out-Null
    if ($script:targetCalls -ne 1 -or $env:DOCKER_CONTEXT -cne 'changed-after-preflight') { throw 'Pin cambió padre o no alcanzó CLI fijada.' }
    $script:checks++; 'OK endpoint pinned despite context change; parent restored by finally'
} finally { foreach ($key in $savedDocker.Keys) { [Environment]::SetEnvironmentVariable($key,$savedDocker[$key],'Process') } }

# Límite create: el doble simula efecto daemon seguido de nonzero/timeout.
if (!$WorkDirectory) { $WorkDirectory=Join-Path ([IO.Path]::GetTempPath()) ('musicmatch-guard-'+[guid]::NewGuid().ToString('N')) }
[IO.Directory]::CreateDirectory($WorkDirectory) | Out-Null
function Invoke-LocalDocker([string[]]$Arguments, $Engine) {
    $before=Get-Content -LiteralPath $script:receipt -Raw | ConvertFrom-Json
    if ($before.Stage -cne "$script:kind-create" -or $before."$($script:kind)Status" -cne 'attempting') { throw 'No persistió intención antes de create.' }
    $script:simulatedCreates++
    throw $script:createFailure
}
foreach ($kind in @('Volume','Container')) {
    foreach ($failure in @('simulated nonzero exit=37 after daemon effect','simulated timeout after daemon effect')) {
        $script:kind=$kind; $script:createFailure=$failure; $script:simulatedCreates=0
        $script:receipt=Join-Path $WorkDirectory "$kind-$([guid]::NewGuid().ToString('N')).json"
        $context.Outcome='in-progress'
        $caught=$null
        try { Invoke-LocalMysqlCreation $context $script:receipt $kind @('SIMULATED-create') | Out-Null } catch { $caught=$_ }
        if (!$caught -or $caught.Exception.Message -cne $failure -or $script:simulatedCreates -ne 1) { throw 'Se perdió fallo original o se duplicó create.' }
        $record=Get-Content -LiteralPath $script:receipt -Raw | ConvertFrom-Json
        if ($record.Outcome -cne 'uncertain' -or $record."${kind}Status" -cne 'uncertain' -or !$record.Engine.Endpoint -or !$record.RunId) { throw 'Recibo incierto incompleto.' }
        Remove-LocalMysqlResources $context $true $true
        if ($script:simulatedCreates -ne 1 -or $context.CleanupStatus -cne 'manual-identity-required') { throw 'Cleanup inseguro tras create incierto.' }
        $script:checks++; 'OK create uncertain receipt persisted; original error retained; unsafe cleanup=0; retries=0'
    }
}
# Restablecer proceso real y probar timeout acotado de UN hijo propio.
. (Join-Path $PSScriptRoot 'local-mysql-guard.ps1')
$timedOut=$false
try { Invoke-VerificationProcess "$PSHOME/powershell.exe" @('-NoProfile','-NonInteractive','-WindowStyle','Hidden','-Command','Start-Sleep -Seconds 20') -TimeoutSeconds 1 | Out-Null }
catch { if ($_.Exception.Message -notmatch '^Timeout de CLI propia') { throw }; $timedOut=$true }
if (!$timedOut) { throw 'Timeout propio no observado.' }
$script:checks++; 'OK own CLI timeout killed and waited; no retry'
function Get-Command { [pscustomobject]@{Source='docker-simulado.exe'} }
$script:nativeCalls=0
function Invoke-VerificationProcess($File,[string[]]$Arguments) {
    $script:nativeCalls++
    if ($Arguments -contains 'info') { [pscustomobject]@{ExitCode=0;Out='test-daemon-id|Docker Desktop|linux';Error=''} }
    else { [pscustomobject]@{ExitCode=37;Out='';Error='simulado'} }
}
Reset-Fakes; Reject 'nonzero nativo propagado' { Invoke-LocalDocker @('inspect','fake') -Engine $context.Engine }
if ($script:nativeCalls -ne 2) { throw 'El caso nonzero no alcanzó identity y proceso nativo.' }
"OK: $script:checks checks de guardas; Docker/SQL real NO ejecutado."
