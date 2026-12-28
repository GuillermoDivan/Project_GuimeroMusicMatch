<# Nivel MySQL destructivo, explícito y descartable; no administra recursos preexistentes. #>
param(
    [switch]$EnableMySql,
    [string]$Url = 'jdbc:mysql://127.0.0.1:13306/musicmatch_qa031?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true',
    [string]$User = 'root',
    [string]$WorkDirectory,
    [switch]$CheckSpringPreflight,
    [switch]$ValidateOnly,
    [string]$Manifest
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
. (Join-Path $PSScriptRoot 'local-mysql-guard.ps1')

if ($ValidateOnly) {
    # Usado por el initializer Java ANTES de Spring/JPA/DDL. Sin mutaciones.
    Assert-LocalMysqlUrl $env:MUSICMATCH_MYSQL031_URL
    if (!$Manifest -or !$env:MUSICMATCH_MYSQL036_RUN_ID) { throw 'Opt-in sólo mediante el preparador público.' }
    $context = Get-Content -LiteralPath $Manifest -Raw | ConvertFrom-Json
    if ($context.RunId -cne $env:MUSICMATCH_MYSQL036_RUN_ID -or $context.Change -cne 'MUMA-031' -or
        $context.Url -cne $env:MUSICMATCH_MYSQL031_URL) { throw 'Manifest y contexto de ejecución no coinciden.' }
    Assert-LocalMysqlOwned $context
    return
}
if (!$EnableMySql) { throw 'Nivel no seleccionado: indicar -EnableMySql explícitamente.' }
Assert-LocalMysqlUrl $Url $User
$backend = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$root = (Resolve-Path (Join-Path $backend '..')).Path
if (!$env:JAVA_HOME -or !(Test-Path (Join-Path $env:JAVA_HOME 'bin/java.exe'))) { throw 'Seleccionar JAVA_HOME con JDK26 antes del nivel MySQL.' }
$java = Invoke-VerificationProcess (Join-Path $env:JAVA_HOME 'bin/java.exe') @('-version')
if ($java.ExitCode -ne 0 -or ($java.Error + $java.Out) -notmatch 'version "26\.') { throw 'Este nivel requiere Java26 efectivo.' }
$run = [guid]::NewGuid().ToString('N')
$name = "musicmatch-036-$run"
$volume = "$name-data"
$image = 'sha256:a532724022429812ec797c285c1b540a644c15e248579c6bfdf12a8fbaab4964'
if (!$WorkDirectory) { $WorkDirectory = Join-Path ([IO.Path]::GetTempPath()) $name }
$WorkDirectory = [IO.Path]::GetFullPath($WorkDirectory)
if ($WorkDirectory.StartsWith($root + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase) -or
    $WorkDirectory -eq $root -or (Test-Path -LiteralPath $WorkDirectory)) { throw 'WorkDirectory debe ser NUEVO y externo al checkout.' }
$ancestor = Get-Item -LiteralPath (Split-Path $WorkDirectory -Parent) -ErrorAction Stop
while ($null -ne $ancestor) {
    if ($ancestor.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'WorkDirectory no admite ancestros enlazados/junctions.' }
    $ancestor = $ancestor.Parent
}
# Todo este preflight precede incluso la creación del directorio/volumen/contenedor.
Assert-LocalMysqlPorts
$engine = Resolve-LocalDockerEngine
Assert-LocalMysqlNewResources $name $volume -Engine $engine
$installed = @(ConvertFrom-Json (Invoke-LocalDocker @('image','inspect','mysql:8.0.36') -Engine $engine))
if ($installed.Count -ne 1 -or $installed[0].Id -cne $image) { throw 'Se requiere la imagen local MySQL8.0.36 con digest documentado; no se hará pull.' }
$context = [pscustomobject]@{ RunId=$run; Owner='MUMA-036'; Change='MUMA-031'; ContainerName=$name; Volume=$volume;
    VolumeCreated=''; Cid=('0' * 64); Image=$image; Url=$Url; User=$User;
    Bind='127.0.0.1'; HostPort=13306; ContainerPort=3306; Mount='/var/lib/mysql'; Engine=$engine;
    StartedUtc=[DateTime]::UtcNow.ToString('o'); UpdatedUtc=''; Stage='prepared'; Outcome='in-progress';
    VolumeStatus='not-attempted'; ContainerStatus='not-attempted'; CleanupStatus='not-started' }
$createdVolume = $false; $createdContainer = $false; $failure = $null; $cleanupFailure = $null
$saved = @{}
foreach ($key in @('MYSQL_PWD','MUSICMATCH_MYSQL031','MUSICMATCH_MYSQL031_URL','MUSICMATCH_MYSQL031_PASSWORD','MUSICMATCH_MYSQL036_MANIFEST','MUSICMATCH_MYSQL036_RUN_ID')) {
    $saved[$key] = [Environment]::GetEnvironmentVariable($key,'Process')
}
try {
    [IO.Directory]::CreateDirectory($WorkDirectory) | Out-Null
    $sid = [Security.Principal.WindowsIdentity]::GetCurrent().User
    $acl = New-Object Security.AccessControl.DirectorySecurity
    $acl.SetOwner($sid); $acl.SetAccessRuleProtection($true,$false)
    foreach ($identity in @($sid, (New-Object Security.Principal.SecurityIdentifier('S-1-5-18')))) {
        $acl.AddAccessRule((New-Object Security.AccessControl.FileSystemAccessRule($identity,'FullControl','ContainerInherit,ObjectInherit','None','Allow')))
    }
    Set-Acl -LiteralPath $WorkDirectory -AclObject $acl
    $manifestPath = Join-Path $WorkDirectory 'manifest.json'
    Write-LocalMysqlReceipt $context $manifestPath
    $password = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
    $envFile = Join-Path $WorkDirectory 'mysql.env'
    [IO.File]::WriteAllText($envFile,"MYSQL_ROOT_PASSWORD=$password`nMYSQL_DATABASE=musicmatch_qa031`nTZ=UTC`n",(New-Object Text.UTF8Encoding($false)))
    $env:MYSQL_PWD = $password
    # Reconsulta inmediatamente antes de crear: ninguna adopción por nombre/label.
    Assert-LocalMysqlPorts
    Assert-LocalMysqlNewResources $name $volume -Engine $engine
    Invoke-LocalMysqlCreation $context $manifestPath Volume @('volume','create','--driver','local','--label','project=musicmatch','--label','change=MUMA-031','--label','managed-by=MUMA-036','--label',"run-id=$run",$volume) | Out-Null
    $createdVolume = $true
    $v = @(ConvertFrom-Json (Invoke-LocalDocker @('volume','inspect',$volume) -Engine $engine))[0]
    $context.VolumeCreated = $v.CreatedAt
    Assert-LocalMysqlVolume $context
    $context.Cid = Invoke-LocalMysqlCreation $context $manifestPath Container @('container','create','--pull=never','--name',$name,'--network','bridge','--label','project=musicmatch','--label','change=MUMA-031','--label','managed-by=MUMA-036','--label',"run-id=$run",'--publish','127.0.0.1:13306:3306','--mount',"type=volume,source=$volume,target=/var/lib/mysql",'--env-file',$envFile,$image,'--default-time-zone=+00:00')
    $createdContainer = $true
    Assert-LocalMysqlOwned $context -AllowStopped
    Write-LocalMysqlReceipt $context $manifestPath
    Invoke-LocalDocker @('start',$context.Cid) -Engine $engine | Out-Null
    Assert-LocalMysqlOwned $context
    $deadline = [DateTime]::UtcNow.AddSeconds(90)
    do {
        Assert-LocalMysqlOwned $context
        $ready = Invoke-PinnedDockerProcess $engine @('exec','-e','MYSQL_PWD',$context.Cid,'mysql','-uroot','--batch','--skip-column-names','--execute=SELECT 1') -TimeoutSeconds 5
        if ($ready.ExitCode -eq 0 -and $ready.Out.Trim() -eq '1') { break }
        if ([DateTime]::UtcNow -ge $deadline) { throw 'Readiness autenticada vencida (90s); no hay SQL verificado.' }
        Start-Sleep -Milliseconds 500
    } while ($true)
    "Recurso nuevo: CID=$($context.Cid); runID=$run; manifest=$manifestPath"
    $context.Stage='SQL-fixtures'; Write-LocalMysqlReceipt $context $manifestPath
    & (Join-Path $PSScriptRoot 'verify-jaccard.ps1') -ContainerName $context.Cid -Context $context
    & (Join-Path $PSScriptRoot 'verify-geography.ps1') -ContainerName $context.Cid -Context $context
    $utc = Invoke-OwnedMysqlDocker $context @('exec','-e','MYSQL_PWD',$context.Cid,'mysql','-uroot','--batch','--skip-column-names','jaccard_qa','--execute=SELECT DATABASE(),@@session.time_zone;')
    if ($utc.Trim() -cne "jaccard_qa`t+00:00") { throw 'Base/sesión UTC del cliente SQL incorrecta.' }
    foreach ($routine in @('geo_radius_km','geo_distance_km','geo_eligible','generateAlgorithm')) {
        $kind = if ($routine -eq 'generateAlgorithm') { 'PROCEDURE' } else { 'FUNCTION' }
        $definition = Invoke-OwnedMysqlDocker $context @('exec','-e','MYSQL_PWD',$context.Cid,'mysql','-uroot','--batch','--raw','jaccard_qa',"--execute=SHOW CREATE $kind $routine;")
        if ($definition -notmatch "CREATE.*$kind" -or $definition -notmatch $routine) { throw 'Definición SQL no instalada.' }
        $sha = [Security.Cryptography.SHA256]::Create()
        try { $digest = [BitConverter]::ToString($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($definition))).Replace('-','').ToLowerInvariant() }
        finally { $sha.Dispose() }
        "SQL CLI: $routine SHA256=$digest"
    }
    # Antes de JVM/DDL; el initializer vuelve a comprobar identidad antes de refresh Spring.
    Assert-LocalMysqlOwned $context
    $env:MUSICMATCH_MYSQL031_URL=$Url; $env:MUSICMATCH_MYSQL031_PASSWORD=$password
    $env:MUSICMATCH_MYSQL036_MANIFEST=$manifestPath; $env:MUSICMATCH_MYSQL036_RUN_ID=$run
    $env:MUSICMATCH_MYSQL031='true'
    $context.Stage='Spring-preflight-and-tests'; Write-LocalMysqlReceipt $context $manifestPath
    if ($CheckSpringPreflight) {
        & (Join-Path $PSScriptRoot 'test-local-mysql-guard.ps1') -SpringPreflight -Manifest $manifestPath
    }
    $maven = Invoke-VerificationProcess (Join-Path $backend 'mvnw.cmd') @('test','-Dtest=GeographicMySqlIntegrationTest') $backend
    $maven.Out
    if ($maven.ExitCode -ne 0) { throw "Maven MySQL falló (exit=$($maven.ExitCode)); consultar target/surefire-reports; no es PASS." }
    'MySQL SQL y JPA/HTTP finalizados; Connector/J comprueba UTC por separado en el test.'
} catch { $failure = $_; if ($context.Outcome -ne 'uncertain') { $context.Outcome='failed' } }
finally {
    try {
        Remove-LocalMysqlResources $context $createdContainer $createdVolume
        if (!$failure) { $context.Outcome='complete'; $context.Stage='complete' }
    } catch { $cleanupFailure = $_; $context.CleanupStatus='failed'; Write-Warning "Limpieza rechazada/fallida; conservar recursos para diagnóstico: CID=$($context.Cid), volumen=$volume, runID=$run" }
    try {
        if (Test-Path -LiteralPath (Join-Path $WorkDirectory 'mysql.env')) { Remove-Item -LiteralPath (Join-Path $WorkDirectory 'mysql.env') -Force }
    } catch {
        if (!$cleanupFailure) { $cleanupFailure = $_ }
        Write-Warning 'No se pudo eliminar el archivo efímero propio; no compartir el directorio privado.'
    } finally {
        foreach ($key in $saved.Keys) { [Environment]::SetEnvironmentVariable($key,$saved[$key],'Process') }
        $password = $null
    }
    if (Test-Path -LiteralPath $WorkDirectory) {
        try { Write-LocalMysqlReceipt $context (Join-Path $WorkDirectory 'manifest.json') }
        catch { if (!$cleanupFailure) { $cleanupFailure=$_ }; Write-Warning 'Recibo final no actualizado; conservar intención previa y fallo original.' }
    }
}
if ($failure) { throw $failure }
if ($cleanupFailure) { throw $cleanupFailure }
'Limpieza propia completada; manifest sin secretos conservado.'
