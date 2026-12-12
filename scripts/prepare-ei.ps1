param([switch]$SqlServerOnly)
. "$PSScriptRoot/common-ei.ps1"
$path=Join-Path $EiLocal 'secrets.clixml'
$secrets=if(Test-Path $path){Get-EiSecrets}else{@{}}
if(!$secrets.ContainsKey('sql')) {
 $secrets['sql']=New-Object PSCredential('ei4622_app',(ConvertTo-SecureString (New-EiPassword) -AsPlainText -Force))
 Save-EiSecrets $secrets
}
# Solo crea una cuenta nueva si no existe; nunca cambia contrasenas existentes.
$password=$secrets.sql.GetNetworkCredential().Password.Replace("'","''")
$sql="IF DB_ID(N'InventarioEI4622') IS NULL CREATE DATABASE InventarioEI4622;
IF NOT EXISTS(SELECT 1 FROM sys.server_principals WHERE name=N'ei4622_app')
 CREATE LOGIN ei4622_app WITH PASSWORD=N'$password', CHECK_POLICY=ON;"
Invoke-EiSql $sql | Out-Null
$source=[IO.File]::ReadAllText((Join-Path $EiRoot 'inventario-service\database\01_crear_inventario.sql'))
$start=$source.IndexOf("IF OBJECT_ID(N'dbo.producto_inventario'")
$schema=$source.Substring($start).Replace('TO inventario_app','TO ei4622_app')
Invoke-EiSql "IF USER_ID(N'ei4622_app') IS NULL CREATE USER ei4622_app FOR LOGIN ei4622_app;`n$schema" 'InventarioEI4622' | Out-Null
Invoke-EiSql "IF NOT EXISTS(SELECT 1 FROM dbo.producto_inventario WHERE codigo='EI-4622-TEST') INSERT INTO dbo.producto_inventario(codigo,nombre,precio,stock,version) VALUES('EI-4622-TEST','Producto prueba EI',25.00,100,0); SELECT codigo,stock,precio FROM dbo.producto_inventario WHERE codigo='EI-4622-TEST';" 'InventarioEI4622' | Format-Table codigo,stock,precio
$props=[IO.File]::ReadAllText((Join-Path $EiRoot 'inventario-service\config\database.example.properties'))
$props=$props.Replace('databaseName=InventarioDB','databaseName=InventarioEI4622')
$props=[regex]::Replace($props,'(?m)^(org.wildfly.datasources.mssqlserver.user-name)=.*$','$1=ei4622_app')
$props=[regex]::Replace($props,'(?m)^(org.wildfly.datasources.mssqlserver.password)=.*$',('$1='+$secrets.sql.GetNetworkCredential().Password))
[IO.File]::WriteAllText((Join-Path $EiRoot 'inventario-service\config\database.properties'),$props,(New-Object Text.UTF8Encoding($false)))
if($SqlServerOnly){return}
if(!$secrets.ContainsKey('mysqlPort')){throw 'Faltan credenciales MySQL: ejecute configure-ei.ps1.'}
$port=[int]$secrets.mysqlPort;$credential=$secrets["mysql$port"]
Invoke-EiMysql $credential $port 'SELECT 1;' | Out-Null
Invoke-EiMysql $credential $port 'CREATE DATABASE IF NOT EXISTS pedidos_ei_4622 CHARACTER SET utf8mb4;' | Out-Null
Invoke-EiMysql $credential $port ([IO.File]::ReadAllText((Join-Path $PSScriptRoot 'sql\pedidos-base-ei.sql'))) 'pedidos_ei_4622' | Out-Null
Invoke-EiMysql $credential $port ([IO.File]::ReadAllText((Join-Path $EiRoot 'pedidos-service\database\01_ei_revision_pedidos.sql'))) 'pedidos_ei_4622' | Set-Content (Join-Path $EiLogs 'mysql-esquema.txt')
Invoke-EiMysql $credential $port "SHOW COLUMNS FROM pedido; SHOW INDEX FROM pedido_revision; SELECT CONSTRAINT_NAME,CONSTRAINT_TYPE FROM information_schema.TABLE_CONSTRAINTS WHERE TABLE_SCHEMA=DATABASE();" 'pedidos_ei_4622' | Add-Content (Join-Path $EiLogs 'mysql-esquema.txt')
Write-Output "Bases EI listas: pedidos_ei_4622:$port e InventarioEI4622:1433. Stock existente preservado."

