<# Comprueba MySQL real en el esquema aislado jaccard_qa ya preparado por verify-jaccard.ps1.
Todos los puntos son ficticios; nunca usa sensor, Spotify o SMTP. #>
param([Parameter(Mandatory=$true)][string]$ContainerName, [Parameter(Mandatory=$true)][object]$Context)
$ErrorActionPreference='Stop'
Set-StrictMode -Version Latest
. (Join-Path $PSScriptRoot 'local-mysql-guard.ps1')
if ($ContainerName -cne $Context.Cid) { throw 'Se exige el CID exacto del contexto propietario.' }
Assert-LocalMysqlOwned $Context
$target=(ConvertFrom-Json (Invoke-LocalDocker @('inspect',$ContainerName) -Engine $Context.Engine))[0]
if(!$target.State.Running -or $target.Config.Labels.project -ne 'musicmatch' -or $target.Config.Labels.change -ne 'MUMA-031') { throw 'Destino no es MySQL MusicMatch031 propio.' }
if(!$env:MYSQL_PWD) { throw 'MYSQL_PWD requerido sólo en proceso.' }
$script:checks=0
function Sql([string]$statement) {
  $rows=Invoke-OwnedMysqlDocker $Context @('exec','-e','MYSQL_PWD',$ContainerName,'mysql','-uroot','--batch','--raw','--skip-column-names','jaccard_qa',"--execute=$statement")
  if ($rows) { return $rows -split '\r?\n' }
}
function Check([string]$name,[string]$statement,[string]$expected) {
  $actual=(Sql $statement) -join "`n"
  if($actual -ne $expected) { throw "${name}: esperado=$expected observado=$actual" }
  $script:checks++; "OK ${name}: $actual"
}
Sql "DELETE FROM matches; UPDATE users SET active=true,birthdate='2000-01-01',gender='OTRX'; UPDATE match_preferences SET active=true,min_age=18,max_age=99,other=true,long_term_relationship=true,compatibility_percentage=NULL,distance='MUY_LEJOS'; DELETE FROM users_artists; UPDATE user_locations SET latitude=0,longitude=0,received_at=UTC_TIMESTAMP(6),expires_at=DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 720 HOUR);"
foreach($item in @(@('MUY_CERCA',5),@('CERCA',25),@('LEJOS',100),@('MUY_LEJOS',500))) {
  $name=$item[0]; $radius=[double]$item[1]
  Check "radio $name e inclusión exacta del predicado" "SELECT geo_radius_km('$name'), ($radius <= geo_radius_km('$name')), (($radius+0.000001) <= geo_radius_km('$name'));" "$radius`t1`t0"
  # Cuantización HALF_UP positiva; puntos representables inmediatamente a ambos lados del borde.
  $degrees=$radius / 6371.0088 * 180 / [Math]::PI
  $inside=[Math]::Floor($degrees*10000)/10000; $outside=$inside+0.0001
  $i=$inside.ToString('F4',[Globalization.CultureInfo]::InvariantCulture); $o=$outside.ToString('F4',[Globalization.CultureInfo]::InvariantCulture)
  Sql "UPDATE match_preferences SET distance='$name'; UPDATE user_locations SET longitude=$i WHERE user_id=2;"
  Check "${name} cuatro decimales dentro ambos sentidos" 'SELECT geo_eligible(1,2,UTC_TIMESTAMP(6)),geo_eligible(2,1,UTC_TIMESTAMP(6));' "1`t1"
  "NUMERIC $name inside: $(Sql 'SELECT geo_distance_km(0,0,latitude,longitude) FROM user_locations WHERE user_id=2;')"
  Sql "UPDATE user_locations SET longitude=$o WHERE user_id=2;"
  Check "${name} cuatro decimales fuera ambos sentidos" 'SELECT geo_eligible(1,2,UTC_TIMESTAMP(6)),geo_eligible(2,1,UTC_TIMESTAMP(6));' "0`t0"
  "NUMERIC $name outside: $(Sql 'SELECT geo_distance_km(0,0,latitude,longitude) FROM user_locations WHERE user_id=2;')"
}
Sql "UPDATE match_preferences SET distance='MUY_LEJOS'; UPDATE match_preferences SET distance='MUY_CERCA' WHERE user_id=1; UPDATE user_locations SET longitude=0.1 WHERE user_id=2;"
Check 'radios asimétricos recíprocos' 'SELECT geo_eligible(1,2,UTC_TIMESTAMP(6)),geo_eligible(2,1,UTC_TIMESTAMP(6));' "0`t0"
foreach($invalid in @('NULL',"'UNKNOWN'")) {
  Sql "UPDATE match_preferences SET distance=$invalid WHERE user_id=1;"
  Check 'radio nulo/desconocido no ilimitado' 'SELECT geo_eligible(1,2,UTC_TIMESTAMP(6)),geo_eligible(2,1,UTC_TIMESTAMP(6));' "0`t0"
}
Sql "UPDATE match_preferences SET distance='MUY_LEJOS'; UPDATE user_locations SET latitude=0,longitude=0;"
Check '(0,0) coincidente válido' 'SELECT geo_distance_km(0,0,0,0),geo_eligible(1,2,UTC_TIMESTAMP(6));' "0`t1"
Sql 'UPDATE user_locations SET longitude=179.9999 WHERE user_id=1; UPDATE user_locations SET longitude=-179.9999 WHERE user_id=2;'
Check 'antimeridiano' 'SELECT geo_distance_km(0,179.9999,0,-179.9999)<0.03,geo_eligible(1,2,UTC_TIMESTAMP(6));' "1`t1"
Sql 'UPDATE user_locations SET latitude=90,longitude=180 WHERE user_id=1; UPDATE user_locations SET latitude=90,longitude=-180 WHERE user_id=2;'
Check 'polos y extremos válidos' 'SELECT geo_eligible(1,2,UTC_TIMESTAMP(6)),geo_distance_km(90,180,90,-180)<0.000001;' "1`t1"
Check 'antípodas finitas con clamp' 'SELECT geo_distance_km(-90,-180,90,180)>20015,geo_distance_km(0,0,0,180)<20016;' "1`t1"
Check 'invalid/nulos no sentinel' 'SELECT geo_distance_km(NULL,0,0,0) IS NULL,geo_distance_km(90.0001,0,0,0) IS NULL,geo_distance_km(0,180.0001,0,0) IS NULL;' "1`t1`t1"
Sql 'UPDATE user_locations SET latitude=91 WHERE user_id=1;'
Check 'fila inválida' 'SELECT geo_eligible(1,2,UTC_TIMESTAMP(6));' '0'
Sql 'UPDATE user_locations SET latitude=0,longitude=0; SET @t=UTC_TIMESTAMP(6); UPDATE user_locations SET received_at=DATE_SUB(@t,INTERVAL 720 HOUR),expires_at=@t WHERE user_id=1;'
Check 'caducado exacto/inclusión temporal estricta' 'SELECT geo_eligible(1,2,(SELECT expires_at FROM user_locations WHERE user_id=1));' '0'
Sql 'DELETE FROM user_locations WHERE user_id=1;'
Check 'sin ubicación ambos sentidos' 'SELECT geo_eligible(1,2,UTC_TIMESTAMP(6)),geo_eligible(2,1,UTC_TIMESTAMP(6));' "0`t0"
"OK: $script:checks comprobaciones MySQL geográficas reales."
