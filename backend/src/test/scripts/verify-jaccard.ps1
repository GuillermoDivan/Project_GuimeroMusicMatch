<#
.SYNOPSIS
Verifies the real MySQL procedure against the disposable QA fixture.
.DESCRIPTION
Requires a running MySQL container labelled project=musicmatch, change=MUMA-033.
MYSQL_PWD is passed through the environment, not printed or embedded in arguments.
Resets ONLY the disposable jaccard_qa schema inside that container.
.EXAMPLE
$env:MYSQL_PWD = 'disposable-test-password'
.\src\test\scripts\verify-jaccard.ps1 -ContainerName musicmatch-test-mysql
#>
param(
    [Parameter(Mandatory = $true)]
    [string]$ContainerName,
    [ValidatePattern('^[A-Za-z0-9_]+$')]
    [string]$User = 'root'
)

$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
if ([string]::IsNullOrWhiteSpace($env:MYSQL_PWD)) {
    throw 'Set MYSQL_PWD to the disposable MySQL password for this process.'
}

$inspection = docker inspect $ContainerName
if ($LASTEXITCODE -ne 0) { throw 'Cannot inspect the target MySQL container.' }
$target = ($inspection | ConvertFrom-Json)[0]
if (!$target.State.Running -or $target.Config.Labels.project -ne 'musicmatch' -or
        $target.Config.Labels.change -notin @('MUMA-033','MUMA-031')) {
    throw 'Target must be a running MusicMatch MUMA-033/031 test container.'
}

$backend = (Resolve-Path (Join-Path $PSScriptRoot '../../..')).Path
$fixture = (Resolve-Path (Join-Path $backend 'src/test/resources/jaccard-regression.sql')).Path
$procedure = (Resolve-Path (Join-Path $backend 'stored_procedures/AlgorithmMatches.sql')).Path
"Target: $($target.Id); resetting disposable schema jaccard_qa only."
docker cp $fixture "${ContainerName}:/tmp/musicmatch-jaccard-fixture.sql"
if ($LASTEXITCODE -ne 0) { throw 'Fixture copy failed.' }
docker cp $procedure "${ContainerName}:/tmp/musicmatch-jaccard-procedure.sql"
if ($LASTEXITCODE -ne 0) { throw 'Procedure copy failed.' }
docker exec -e MYSQL_PWD $ContainerName mysql "--user=$User" '--execute=DROP DATABASE IF EXISTS jaccard_qa'
if ($LASTEXITCODE -ne 0) { throw 'Disposable schema reset failed.' }
docker exec -e MYSQL_PWD $ContainerName sh -c "mysql --user=$User < /tmp/musicmatch-jaccard-fixture.sql"
if ($LASTEXITCODE -ne 0) { throw 'Fixture installation failed.' }
docker exec -e MYSQL_PWD $ContainerName sh -c "mysql --user=$User jaccard_qa < /tmp/musicmatch-jaccard-procedure.sql"
if ($LASTEXITCODE -ne 0) { throw 'Real procedure installation failed.' }

$script:passed = 0
function Invoke-Sql([string]$Sql) {
    $result = docker exec -e MYSQL_PWD $ContainerName mysql "--user=$User" --batch --raw --skip-column-names jaccard_qa "--execute=$Sql"
    if ($LASTEXITCODE -ne 0) { throw "MySQL execution failed: $Sql" }
    return $result
}

function Assert-Pair([string]$Name, [long]$From, [long]$To, [decimal]$Expected) {
    $rows = @(Invoke-Sql "CALL generateAlgorithm($From);")
    if ($rows.Count -ne 1) { throw "${Name}: expected one candidate, received $($rows.Count): $rows" }
    $cells = $rows[0] -split "`t"
    if ($cells.Count -ne 3 -or [long]$cells[0] -ne $From -or [long]$cells[1] -ne $To) {
        throw "${Name}: unexpected identifiers/result: $rows"
    }
    $score = [decimal]::Parse($cells[2], [Globalization.CultureInfo]::InvariantCulture)
    if ([Math]::Abs($score - $Expected) -gt [decimal]0.00001) {
        throw "${Name}: expected score $Expected, received $score"
    }
    $script:passed++
    "PASS ${Name}: $From -> $To score=$($cells[2])"
}

function Assert-Empty([string]$Name, [long]$From) {
    $rows = @(Invoke-Sql "CALL generateAlgorithm($From);")
    if ($rows.Count -ne 0) { throw "${Name}: expected no candidates, received: $rows" }
    $script:passed++
    "PASS $Name"
}

$twoThirds = [decimal]200 / 3
Assert-Pair 'distinct artists, no self' 1 2 $twoThirds
Assert-Pair 'symmetric score' 2 1 $twoThirds
Invoke-Sql "INSERT INTO users_artists VALUES (2,'a'),(1,'b'),(2,'c'),(1,'a');"
Assert-Pair 'duplicates do not change score' 1 2 $twoThirds
Assert-Pair 'duplicates preserve symmetry' 2 1 $twoThirds

Invoke-Sql 'INSERT INTO matches VALUES (1,2);'
Assert-Empty 'existing forward pair excludes A' 1
Assert-Empty 'existing forward pair excludes B' 2
Invoke-Sql 'DELETE FROM matches; INSERT INTO matches VALUES (2,1);'
Assert-Empty 'existing reverse pair excludes A' 1
Assert-Empty 'existing reverse pair excludes B' 2
Invoke-Sql 'DELETE FROM matches;'

Invoke-Sql 'DELETE FROM users_artists WHERE user_user_id=1;'
Assert-Empty 'one empty artist set fails the threshold A' 1
Assert-Empty 'one empty artist set fails the threshold B' 2
Invoke-Sql 'DELETE FROM users_artists;'
Assert-Empty 'two empty sets fail the normal threshold A' 1
Assert-Empty 'two empty sets fail the normal threshold B' 2
Invoke-Sql 'UPDATE match_preferences SET compatibility_percentage=NULL;'
Assert-Pair 'empty union yields zero, not NULL' 1 2 0
Assert-Pair 'empty union is symmetric' 2 1 0
Invoke-Sql "UPDATE match_preferences SET compatibility_percentage='NO_DESAFINAN'; INSERT INTO users_artists VALUES (1,'a'),(1,'a'),(1,'b'),(2,'b'),(2,'c'),(2,'a');"

Invoke-Sql 'UPDATE match_preferences SET active=false WHERE user_id=2;'
Assert-Empty 'inactive candidate preferences' 1
Assert-Empty 'inactive caller preferences' 2
Invoke-Sql 'UPDATE match_preferences SET active=true; UPDATE users SET active=false WHERE user_id=2;'
Assert-Empty 'inactive candidate account' 1
Invoke-Sql "UPDATE users SET active=true; UPDATE users SET birthdate=CURDATE() WHERE user_id=2;"
Assert-Empty 'candidate below minimum age' 1
Invoke-Sql 'UPDATE users SET birthdate=DATE_SUB(CURDATE(), INTERVAL 110 YEAR) WHERE user_id=2;'
Assert-Empty 'candidate above maximum age' 1
Invoke-Sql 'UPDATE users SET birthdate=NULL WHERE user_id=2;'
Assert-Empty 'candidate without birthdate' 1
Invoke-Sql "UPDATE users SET birthdate='2000-01-01'; UPDATE match_preferences SET other=false WHERE user_id=1;"
Assert-Empty 'gender preference is preserved' 1
Invoke-Sql 'UPDATE match_preferences SET other=true; UPDATE match_preferences SET long_term_relationship=false,just_friends=false,right_now=false WHERE user_id=1;'
Assert-Empty 'shared relationship intention required A' 1
Assert-Empty 'shared relationship intention required B' 2
Invoke-Sql "UPDATE match_preferences SET long_term_relationship=true,just_friends=true,right_now=true; UPDATE match_preferences SET compatibility_percentage='BUENOS_ACORDES' WHERE user_id=1;"
Assert-Empty 'score below 71 percent threshold' 1
Invoke-Sql "UPDATE match_preferences SET compatibility_percentage='NOTAS_SIMILARES' WHERE user_id=1;"
Assert-Pair 'score above 55 percent threshold' 1 2 $twoThirds
Invoke-Sql "UPDATE match_preferences SET compatibility_percentage='NO_DESAFINAN'; DELETE FROM users_artists WHERE user_user_id=2; INSERT INTO users_artists VALUES (2,'z');"
Assert-Empty 'disjoint sets fail threshold A' 1
Assert-Empty 'disjoint sets fail threshold B' 2
Assert-Empty 'missing caller preferences' 999

"PASS: $script:passed real MySQL Jaccard assertions; no external Spotify/SMTP services used."
