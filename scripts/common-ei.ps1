$ErrorActionPreference = 'Stop'
$EiRoot = Split-Path $PSScriptRoot -Parent
$EiLocal = Join-Path $EiRoot '.local-tools\ei'
$EiLogs = Join-Path $EiRoot 'evidencias\ejecucion'
[void](New-Item -ItemType Directory -Force $EiLocal,$EiLogs)
function Resolve-EiTool($Override, $Command, $Fallback) {
 if($Override){return $Override}
 $found=Get-Command $Command -ErrorAction SilentlyContinue
 if($found){return $found.Source}
 if($Fallback -and (Test-Path $Fallback)){return $Fallback}
 return $Command
}
$EiMaven = Resolve-EiTool $env:EI_MAVEN 'mvn.cmd' $null
$javaFallback=if($env:JAVA_HOME){Join-Path $env:JAVA_HOME 'bin/java.exe'}else{$null}
$EiJava = Resolve-EiTool $env:EI_JAVA 'java.exe' $javaFallback
$EiMysql = Resolve-EiTool $env:EI_MYSQL 'mysql.exe' $null
$EiServices = @(
 @{Name='discovery-server';Port=8761}, @{Name='inventario-service';Port=8082},
 @{Name='pedidos-service';Port=8085}, @{Name='pedidos-reportes-service';Port=8083},
 @{Name='api-gateway';Port=18080}, @{Name='pedidos-web-client';Port=8081}
)
function Get-EiSecrets {
 $path=Join-Path $EiLocal 'secrets.clixml'
 if (!(Test-Path $path)) { throw 'Ejecute primero scripts/configure-ei.ps1 con su cuenta Windows.' }
 Import-Clixml -LiteralPath $path
}
function Save-EiSecrets($secrets) { $secrets | Export-Clixml -LiteralPath (Join-Path $EiLocal 'secrets.clixml') }
function New-EiPassword {
 $bytes=New-Object byte[] 32; $rng=[Security.Cryptography.RandomNumberGenerator]::Create()
 try {$rng.GetBytes($bytes)} finally {$rng.Dispose()}
 'Ei9!'+[Convert]::ToBase64String($bytes)
}
function Invoke-EiMysql($Credential,[int]$Port,[string]$Sql,[string]$Database='') {
 $old=$env:MYSQL_PWD
 try {
  $env:MYSQL_PWD=$Credential.GetNetworkCredential().Password
  $arguments=@('--protocol=TCP','--host=127.0.0.1',"--port=$Port",'--connect-timeout=5',"--user=$($Credential.UserName)",'--batch','--skip-column-names','--default-character-set=utf8mb4')
  if($Database){$arguments+="--database=$Database"}
  $result=$Sql | & $EiMysql @arguments 2>&1
  if($LASTEXITCODE){throw "MySQL $Port fallo; verifique conectividad, credenciales y permisos. Valores privados omitidos."}
  $result
 } finally {$env:MYSQL_PWD=$old}
}
function Invoke-EiSql([string]$Sql,[string]$Database='master') {
 Add-Type -AssemblyName System.Data
 $builder=New-Object System.Data.SqlClient.SqlConnectionStringBuilder
 $builder['Data Source']='localhost,1433';$builder['Initial Catalog']=$Database
 $builder['Integrated Security']=$true;$builder['TrustServerCertificate']=$true;$builder['Connect Timeout']=5
 $connection=New-Object System.Data.SqlClient.SqlConnection($builder.ConnectionString)
 try {$connection.Open();foreach($batch in [regex]::Split($Sql,'(?im)^\s*GO\s*$')){if($batch.Trim()){
  $cmd=$connection.CreateCommand();$cmd.CommandText=$batch;$cmd.CommandTimeout=30
  $table=New-Object System.Data.DataTable;$adapter=New-Object System.Data.SqlClient.SqlDataAdapter($cmd)
  [void]$adapter.Fill($table); foreach($row in $table.Rows){$row}
 }}} finally {$connection.Dispose()}
}
function Get-EiListener([int]$Port) {
 @(Get-NetTCPConnection -State Listen -LocalPort $Port -ErrorAction SilentlyContinue)
}
