# Guardas compartidas de los runners locales. No es aislamiento del usuario del SO.
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function ConvertTo-NativeArgument([string]$Value) {
    # Quoting CommandLineToArgvW, también para rutas con espacios y barra final.
    '"' + ([regex]::Replace([regex]::Replace($Value, '(\\*)"', '$1$1\"'), '(\\+)$', '$1$1')) + '"'
}

function Invoke-VerificationProcess([string]$File, [string[]]$Arguments, [string]$WorkingDirectory = (Get-Location).Path, [int]$TimeoutSeconds = 0, [hashtable]$ChildEnvironment = @{}) {
    $start = New-Object System.Diagnostics.ProcessStartInfo
    $start.FileName = $File
    $start.Arguments = ($Arguments | ForEach-Object { ConvertTo-NativeArgument $_ }) -join ' '
    if ([IO.Path]::GetExtension($File) -eq '.cmd') {
        $start.FileName = $env:ComSpec
        $start.Arguments = '/d /s /c ""' + $File + '" ' + $start.Arguments + '"'
    }
    $start.WorkingDirectory = $WorkingDirectory
    $start.UseShellExecute = $false
    $start.CreateNoWindow = $true
    $start.RedirectStandardOutput = $true
    $start.RedirectStandardError = $true
    foreach ($key in $ChildEnvironment.Keys) {
        if ($null -eq $ChildEnvironment[$key]) { $start.EnvironmentVariables.Remove($key) }
        else { $start.EnvironmentVariables[$key] = $ChildEnvironment[$key] }
    }
    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $start
    try {
        if (!$process.Start()) { throw 'No se pudo iniciar la CLI.' }
        $out = $process.StandardOutput.ReadToEndAsync()
        $err = $process.StandardError.ReadToEndAsync()
        if ($TimeoutSeconds -gt 0 -and !$process.WaitForExit($TimeoutSeconds * 1000)) {
            $process.Kill(); $process.WaitForExit()
            throw 'Timeout de CLI propia; no se continuará ni se relanzará automáticamente.'
        }
        $process.WaitForExit()
        [pscustomobject]@{ ExitCode = $process.ExitCode; Out = $out.Result; Error = $err.Result }
    } finally { $process.Dispose() }
}

function Assert-LocalDockerEndpoint([string]$Endpoint) {
    if ($Endpoint -cnotin @('npipe:////./pipe/dockerDesktopLinuxEngine','npipe:////./pipe/docker_engine')) {
        throw 'Docker rechazado: sólo named pipes locales de Docker Desktop Linux; no SSH/TCP ni endpoints no acreditados.'
    }
}

function Invoke-DockerContextRead([string[]]$Arguments) {
    # context show/inspect sólo leen configuración local, nunca contactan el engine.
    $result = Invoke-VerificationProcess (Get-Command docker -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source $Arguments -TimeoutSeconds 15
    if ($result.ExitCode -ne 0) { throw 'No se pudo resolver la selección Docker local.' }
    $result.Out.TrimEnd()
}

function Invoke-PinnedDockerProcess($Engine, [string[]]$Arguments, [int]$TimeoutSeconds = 15) {
    Assert-LocalDockerEndpoint $Engine.Endpoint
    # Sólo después de rechazar la selección inicial: no cambiar contexto/env del padre.
    Invoke-VerificationProcess (Get-Command docker -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source (@('--host',$Engine.Endpoint) + $Arguments) -TimeoutSeconds $TimeoutSeconds -ChildEnvironment @{
        DOCKER_HOST=$null; DOCKER_CONTEXT=$null; DOCKER_TLS_VERIFY=$null; DOCKER_CERT_PATH=$null
    }
}

function Assert-LocalDockerIdentity($Engine) {
    Assert-LocalDockerEndpoint $Engine.Endpoint
    $info = Invoke-PinnedDockerProcess $Engine @('info','--format','{{.ID}}|{{.OperatingSystem}}|{{.OSType}}')
    if ($info.ExitCode -ne 0 -or $info.Out.Trim() -cne "$($Engine.DaemonId)|Docker Desktop|linux") {
        throw 'Daemon Docker local cambiado/no acreditado; no mutar ni usar otro endpoint.'
    }
}

function Resolve-LocalDockerEngine {
    # Política cerrada: incluso un DOCKER_HOST remoto eclipsado por DOCKER_CONTEXT
    # se rechaza, nunca se ignora silenciosamente ni se usa como fallback.
    if ($env:DOCKER_HOST) { Assert-LocalDockerEndpoint $env:DOCKER_HOST }
    if ($env:DOCKER_TLS_VERIFY -or $env:DOCKER_CERT_PATH) { throw 'TLS/configuración remota Docker no admitida en esta receta npipe.' }
    $source = 'context-current'
    if ($env:DOCKER_CONTEXT -or !$env:DOCKER_HOST) {
        $name = if ($env:DOCKER_CONTEXT) { $source='DOCKER_CONTEXT'; $env:DOCKER_CONTEXT } else { Invoke-DockerContextRead @('context','show') }
        if ($name -cnotmatch '^[A-Za-z0-9_.-]{1,128}$') { throw 'Nombre de contexto Docker no válido.' }
        $selection = @(ConvertFrom-Json (Invoke-DockerContextRead @('context','inspect',$name)))
        if ($selection.Count -ne 1) { throw 'Selección de contexto Docker ambigua.' }
        $endpoint = $selection[0].Endpoints.docker.Host
        Assert-LocalDockerEndpoint $endpoint
    } else { $source='DOCKER_HOST'; $endpoint=$env:DOCKER_HOST }
    $engine = [pscustomobject]@{Endpoint=$endpoint; DaemonId=''; SelectionSource=$source}
    $info = Invoke-PinnedDockerProcess $engine @('info','--format','{{.ID}}|{{.OperatingSystem}}|{{.OSType}}')
    $parts = $info.Out.Trim() -split '\|'
    if ($info.ExitCode -ne 0 -or $parts.Count -ne 3 -or $parts[0] -cnotmatch '^[A-Za-z0-9:-]{8,128}$' -or
        $parts[1] -cne 'Docker Desktop' -or $parts[2] -cne 'linux') { throw 'Named pipe no acredita Docker Desktop Linux local.' }
    $engine.DaemonId=$parts[0]
    $engine
}

function Invoke-LocalDocker([string[]]$Arguments, $Engine) {
    Assert-LocalDockerIdentity $Engine
    $result = Invoke-PinnedDockerProcess $Engine $Arguments
    if ($result.ExitCode -ne 0) { throw "Docker falló (exit=$($result.ExitCode)); no se continuará ni se usará otro destino." }
    $result.Out.TrimEnd()
}

function Write-LocalMysqlReceipt($Context, [string]$Path) {
    $Context.UpdatedUtc=[DateTime]::UtcNow.ToString('o')
    [IO.File]::WriteAllText($Path, ($Context | ConvertTo-Json -Depth 5), (New-Object Text.UTF8Encoding($false)))
}

function Invoke-LocalMysqlCreation($Context, [string]$Receipt, [ValidateSet('Volume','Container')][string]$Kind, [string[]]$Arguments) {
    $field="${Kind}Status"
    $Context.Stage="$Kind-create"; $Context.$field='attempting'
    Write-LocalMysqlReceipt $Context $Receipt # Debe persistir ANTES de enviar create.
    try {
        $result=Invoke-LocalDocker $Arguments -Engine $Context.Engine
        $Context.$field='acknowledged'
        Write-LocalMysqlReceipt $Context $Receipt
        $result
    } catch {
        $original=$_
        $Context.$field='uncertain'; $Context.Outcome='uncertain'
        try { Write-LocalMysqlReceipt $Context $Receipt } catch { Write-Warning 'No se pudo actualizar el recibo; conservar la intención previa.' }
        Write-Warning "Create incierto: etapa=$($Context.Stage), runID=$($Context.RunId), nombre=$($Context.ContainerName), volumen=$($Context.Volume). No relanzar ni limpiar por nombre; inspeccionar identidad en el endpoint del recibo."
        throw $original
    }
}

function Remove-LocalMysqlResources($Context, [bool]$CreatedContainer, [bool]$CreatedVolume) {
    if ($Context.Outcome -eq 'uncertain') {
        $Context.CleanupStatus='manual-identity-required'
        Write-Warning 'Create incierto: conservar recibo; no relanzar create ni limpiar recursos no acreditados.'
        return
    }
    if ($CreatedContainer) {
        Assert-LocalMysqlOwned $Context -AllowStopped
        Invoke-LocalDocker @('rm','--force',$Context.Cid) -Engine $Context.Engine | Out-Null
    }
    if ($CreatedVolume) {
        Assert-LocalMysqlVolume $Context
        Invoke-LocalDocker @('volume','rm',$Context.Volume) -Engine $Context.Engine | Out-Null
    }
    $Context.CleanupStatus='complete'
}

function Assert-LocalMysqlUrl([string]$Url, [string]$User = 'root') {
    # Lista cerrada; no URI normalizada, aliases, userinfo, hosts múltiples ni propiedades adicionales.
    $allowed = @(
        'jdbc:mysql://127.0.0.1:13306/musicmatch_qa031?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true',
        'jdbc:mysql://127.0.0.1:13306/musicmatch_qa031?forceConnectionTimeZoneToSession=true&connectionTimeZone=UTC'
    )
    if ($User -cne 'root' -or $Url -cnotin $allowed) { throw 'Destino MySQL rechazado: se exige root, loopback literal,13306, esquema exacto y únicamente ambas opciones UTC.' }
}

function Assert-LocalMysqlContext($Context) {
    if (!$Context -or $Context.RunId -cnotmatch '^[a-f0-9]{32}$' -or
        $Context.ContainerName -cne "musicmatch-036-$($Context.RunId)" -or
        $Context.Volume -cne "musicmatch-036-$($Context.RunId)-data" -or
        $Context.Cid -cnotmatch '^[a-f0-9]{64}$' -or
        $Context.Bind -cne '127.0.0.1' -or $Context.HostPort -ne 13306 -or $Context.ContainerPort -ne 3306 -or
        $Context.Mount -cne '/var/lib/mysql' -or
        $Context.Image -cne 'sha256:a532724022429812ec797c285c1b540a644c15e248579c6bfdf12a8fbaab4964' -or
        $Context.Owner -cne 'MUMA-036' -or $Context.Change -cnotin @('MUMA-031','MUMA-033')) {
        throw 'Metadata/ownership MySQL inválidos.'
    }
    Assert-LocalMysqlUrl $Context.Url $Context.User
    Assert-LocalDockerEndpoint $Context.Engine.Endpoint
    if ($Context.Engine.DaemonId -cnotmatch '^[A-Za-z0-9:-]{8,128}$') { throw 'Identidad de daemon ausente.' }
}

function Assert-LocalMysqlVolume($Context) {
    Assert-LocalMysqlContext $Context
    $volumes = @(ConvertFrom-Json (Invoke-LocalDocker @('volume','inspect',$Context.Volume) -Engine $Context.Engine))
    if ($volumes.Count -ne 1) { throw 'Volumen ambiguo.' }
    $volume = $volumes[0]
    if ($volume.Name -cne $Context.Volume -or $volume.Driver -cne 'local' -or
        $volume.CreatedAt -cne $Context.VolumeCreated -or
        $volume.Labels.project -cne 'musicmatch' -or $volume.Labels.'managed-by' -cne $Context.Owner -or
        $volume.Labels.'run-id' -cne $Context.RunId -or $volume.Labels.change -cne $Context.Change -or
        ($null -ne $volume.Options -and @($volume.Options.PSObject.Properties).Count -ne 0)) { throw 'Volumen ajeno o cambiado; no mutar.' }
}

function Assert-LocalMysqlOwned($Context, [switch]$AllowStopped) {
    Assert-LocalMysqlContext $Context
    $targets = @(ConvertFrom-Json (Invoke-LocalDocker @('inspect',$Context.Cid) -Engine $Context.Engine))
    if ($targets.Count -ne 1) { throw 'CID ambiguo.' }
    $target = $targets[0]
    $bindings = @($target.HostConfig.PortBindings.PSObject.Properties)
    $ports = @($target.HostConfig.PortBindings.'3306/tcp')
    $mounts = @($target.Mounts)
    if ($target.Id -cne $Context.Cid -or $target.Name -cne "/$($Context.ContainerName)" -or
        (!$AllowStopped -and !$target.State.Running) -or $target.Image -cne $Context.Image -or
        $target.Config.Labels.project -cne 'musicmatch' -or $target.Config.Labels.change -cne $Context.Change -or
        $target.Config.Labels.'managed-by' -cne $Context.Owner -or $target.Config.Labels.'run-id' -cne $Context.RunId -or
        $target.HostConfig.NetworkMode -cne 'bridge' -or $target.HostConfig.Privileged -or
        $bindings.Count -ne 1 -or $bindings[0].Name -cne '3306/tcp' -or $ports.Count -ne 1 -or
        $ports[0].HostIp -cne '127.0.0.1' -or $ports[0].HostPort -cne '13306' -or
        $mounts.Count -ne 1 -or $mounts[0].Type -cne 'volume' -or $mounts[0].Name -cne $Context.Volume -or
        $mounts[0].Destination -cne '/var/lib/mysql' -or !$mounts[0].RW) { throw 'CID/labels/bind/mount/ownership cambiados; no mutar ni limpiar.' }
    if ($target.State.Running) {
        $actual = @($target.NetworkSettings.Ports.'3306/tcp')
        if ($actual.Count -ne 1 -or $actual[0].HostIp -cne '127.0.0.1' -or $actual[0].HostPort -cne '13306') {
            throw 'Publicación efectiva no coincide con loopback13306.'
        }
    }
    Assert-LocalMysqlVolume $Context
}

function Invoke-OwnedMysqlDocker($Context, [string[]]$Arguments) {
    Assert-LocalMysqlOwned $Context
    Invoke-LocalDocker $Arguments -Engine $Context.Engine
}

function Assert-LocalMysqlPorts {
    $listening = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    if (@($listening | Where-Object { $_.Port -in @(13306,18081) }).Count -ne 0) {
        throw '13306/18081 ocupado (IPv4 o IPv6); no se detendrá ningún proceso.'
    }
    foreach ($port in @(13306,18081)) {
        $listener = New-Object System.Net.Sockets.TcpListener([System.Net.IPAddress]::Any, $port)
        try { $listener.Server.ExclusiveAddressUse = $true; $listener.Start() }
        catch { throw "Puerto $port ocupado/no disponible; no se detendrá ningún proceso." }
        finally { $listener.Stop() }
    }
}

function Assert-LocalMysqlNewResources([string]$Name, [string]$Volume, $Engine) {
    $names = (Invoke-LocalDocker @('container','ls','-a','--format','{{.Names}}') -Engine $Engine) -split '\r?\n'
    $volumes = (Invoke-LocalDocker @('volume','ls','--format','{{.Name}}') -Engine $Engine) -split '\r?\n'
    if ($Name -cin $names -or $Volume -cin $volumes) { throw 'Nombre/volumen preexistente: no se adoptará ni borrará.' }
}
