. "$PSScriptRoot/common-ei.ps1"
$secrets=Get-EiSecrets
if(!$secrets.ContainsKey('mysqlPort')){throw 'Falta configurar MySQL.'}
$statePath=Join-Path $EiLocal 'processes.json'
$state=if(Test-Path $statePath){Get-Content $statePath -Raw | ConvertFrom-Json}else{@()}
$port=[int]$secrets.mysqlPort
$env:DB_URL="jdbc:mysql://localhost:${port}/pedidos_ei_4622?serverTimezone=America/Lima"
$env:DB_USERNAME=$secrets["mysql$port"].UserName
$env:DB_PASSWORD=$secrets["mysql$port"].GetNetworkCredential().Password
$env:PEDIDOS_URL='http://localhost:8085'
$env:GATEWAY_URL='http://localhost:18080'
$env:EUREKA_URL='http://localhost:8761/eureka/'
$env:INVENTARIO_URL='http://localhost:8082/inventario-service/api/inventario'
$env:INVENTARIO_ORIGIN='http://localhost:8082'
foreach($pair in @(@('webOperador','PEDIDOS_OPERADOR_PASSWORD'),@('webConsulta','PEDIDOS_CONSULTA_PASSWORD'))) {
 if(!$secrets.ContainsKey($pair[0])){$secrets[$pair[0]]=ConvertTo-SecureString (New-EiPassword) -AsPlainText -Force}
 $value=(New-Object PSCredential('unused',$secrets[$pair[0]])).GetNetworkCredential().Password
 [Environment]::SetEnvironmentVariable($pair[1],$value,'Process')
}
Save-EiSecrets $secrets
try {
 foreach($service in $EiServices) {
  $name=$service.Name;$project=Join-Path $EiRoot $name
  $existing=$state | Where-Object {$_.Name -eq $name} | Select-Object -Last 1
  $running=if($existing){Get-Process -Id $existing.Pid -ErrorAction SilentlyContinue}else{$null}
  if($running -and $running.StartTime.ToUniversalTime().ToString('o') -eq $existing.Started){Write-Output "Ya iniciado EI: $name";continue}
  if(Get-EiListener $service.Port){throw "Puerto $($service.Port) ocupado; no se detiene ningun proceso ajeno."}
  if($name -eq 'inventario-service') {
   $wildflyHome=Join-Path $project 'target\server'
   if(!(Test-Path "$wildflyHome\jboss-modules.jar")){throw 'Falta provisionar WildFly mediante package-ei.ps1.'}
   $props=Join-Path $project 'config\database.properties'
   $args=@('-Djava.net.preferIPv4Stack=true',"-Djboss.home.dir=$wildflyHome","-Djboss.server.base.dir=$wildflyHome\standalone",'-Djboss.socket.binding.port-offset=2',"-Dorg.jboss.boot.log.file=$wildflyHome\standalone\log\server.log",("-Dlogging.configuration="+([uri]"$wildflyHome\standalone\configuration\logging.properties").AbsoluteUri),'-jar',"$wildflyHome\jboss-modules.jar",'-mp',"$wildflyHome\modules",'org.jboss.as.standalone',('-P='+([uri]$props).AbsoluteUri))
   $ready='http://localhost:8082/inventario-service/api/inventario/productos'
  } else {
   $artifact=Get-ChildItem "$project\target" -File | Where-Object {$_.Extension -in '.jar','.war'} | Select-Object -First 1
   if(!$artifact){throw "Falta empaquetar $name"}
   $args=@('-jar',$artifact.FullName)
   $ready="http://localhost:$($service.Port)/actuator/health"
   if($name -eq 'pedidos-reportes-service'){$ready="http://localhost:8083/pedidos-reportes-service/actuator/health"}
   if($name -eq 'pedidos-web-client'){$ready='http://localhost:8081/sistema-pedidos/login'}
  }
  $args=$args | ForEach-Object {'"'+$_+'"'}
  $stamp=Get-Date -Format 'yyyyMMdd-HHmmss'
  $process=Start-Process -FilePath $EiJava -ArgumentList $args -WorkingDirectory $project -WindowStyle Hidden -PassThru -RedirectStandardOutput "$EiLogs\$name-$stamp.out.log" -RedirectStandardError "$EiLogs\$name-$stamp.err.log"
  $state=@($state | Where-Object {$_.Name -ne $name})+@([pscustomobject]@{Name=$name;Port=$service.Port;Pid=$process.Id;Started=$process.StartTime.ToUniversalTime().ToString('o')})
  $state | ConvertTo-Json | Set-Content -Encoding UTF8 $statePath
  $ok=$false
  for($i=0;$i -lt 90;$i++) {
   if(!(Get-Process -Id $process.Id -ErrorAction SilentlyContinue)){throw "$name termino. Consulte logs locales."}
   try{$response=Invoke-WebRequest -UseBasicParsing -Uri $ready -TimeoutSec 3;if($response.StatusCode -eq 200){$ok=$true;break}}catch{}
   if($i % 10 -eq 0){Write-Output "Esperando $name..."}
   Start-Sleep -Seconds 2
  }
  if(!$ok){throw "$name no listo; proceso conservado para diagnostico."}
  Write-Output "$name operativo en $($service.Port)"
 }
} finally {foreach($key in @('DB_PASSWORD','PEDIDOS_OPERADOR_PASSWORD','PEDIDOS_CONSULTA_PASSWORD')){[Environment]::SetEnvironmentVariable($key,$null,'Process')}}


