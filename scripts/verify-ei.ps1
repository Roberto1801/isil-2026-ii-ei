. "$PSScriptRoot/common-ei.ps1"
$checks=@()
foreach($service in $EiServices | Where-Object {$_.Name -notin @('inventario-service','pedidos-web-client')}) {
 $url="http://localhost:$($service.Port)/actuator/health"
 if($service.Name -eq 'pedidos-reportes-service'){$url='http://localhost:8083/pedidos-reportes-service/actuator/health'}
 try{$data=Invoke-RestMethod -Uri $url -TimeoutSec 8;$checks+=[pscustomobject]@{Servicio=$service.Name;Puerto=$service.Port;Estado=$data.status;URL=$url}}catch{$checks+=[pscustomobject]@{Servicio=$service.Name;Puerto=$service.Port;Estado='ERROR';URL=$url}}
}
$secrets=Get-EiSecrets
try {
 $base='http://localhost:8081/sistema-pedidos'
 $page=Invoke-WebRequest -UseBasicParsing -Uri "$base/login" -SessionVariable loginSession
 $match=[regex]::Match($page.Content,'name="_csrf"[^>]*value="([^"]+)"')
 if(!$match.Success){throw 'No se encontro CSRF en formulario de login.'}
 $password=(New-Object PSCredential('operador',$secrets.webOperador)).GetNetworkCredential().Password
 Invoke-WebRequest -UseBasicParsing -Uri "$base/login" -Method Post -WebSession $loginSession -Body @{username='operador';password=$password;_csrf=$match.Groups[1].Value} | Out-Null
 $data=Invoke-RestMethod -Uri "$base/actuator/health" -WebSession $loginSession
 $checks+=[pscustomobject]@{Servicio='pedidos-web-client';Puerto=8081;Estado=$data.status;URL="$base/actuator/health"}
}catch{$checks+=[pscustomobject]@{Servicio='pedidos-web-client';Puerto=8081;Estado='ERROR';URL='http://localhost:8081/sistema-pedidos/actuator/health'}}
try {
 $stock=Invoke-RestMethod -Uri 'http://localhost:8082/inventario-service/api/inventario/productos/codigo/EI-4622-TEST/stock'
 $checks+=[pscustomobject]@{Servicio='inventario-service';Puerto=8082;Estado='UP';URL='http://localhost:8082/inventario-service/api/inventario/productos'}
 $stock | ConvertTo-Json | Set-Content -Encoding UTF8 (Join-Path $EiLogs 'stock-observado.json')
}catch{$checks+=[pscustomobject]@{Servicio='inventario-service';Puerto=8082;Estado='ERROR';URL='http://localhost:8082'}}
$registry=Invoke-RestMethod 'http://localhost:8761/eureka/apps' -Headers @{Accept='application/json'}
$registrations=@($registry.applications.application | ForEach-Object {foreach($instance in $_.instance){[pscustomobject]@{Aplicacion=$_.name;Estado=$instance.status}}})
$checks | ConvertTo-Json | Set-Content -Encoding UTF8 (Join-Path $EiLogs 'servicios.json')
$registrations | ConvertTo-Json | Set-Content -Encoding UTF8 (Join-Path $EiLogs 'eureka.json')
$checks | Format-Table -AutoSize
$registrations | Format-Table -AutoSize
foreach($name in @('API-GATEWAY','PEDIDOS-SERVICE','PEDIDOS-REPORTES-SERVICE')){if(!($registrations | Where-Object {$_.Aplicacion -eq $name -and $_.Estado -eq 'UP'})){throw "Eureka pendiente: $name"}}
if($checks.Count -ne 6 -or ($checks | Where-Object {$_.Estado -ne 'UP'})){throw 'Hay servicios no operativos.'}
Write-Output "Producto EI-4622-TEST; stock observado=$($stock.stock). Consulta de estado actual, sin ejecutar coleccion."
