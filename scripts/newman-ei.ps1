param(
    [Parameter(Mandatory=$true)]
    [ValidateSet('D1','01','02','03','04','05','06','07','08','09','10','11','D2','D3','Consultas','Principal')]
    [string]$Paso,
    [Parameter(Mandatory=$true)][string]$Entorno,
    [switch]$Preparar
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$envPath = (Resolve-Path -LiteralPath $Entorno).Path
$environment = Get-Content -LiteralPath $envPath -Raw | ConvertFrom-Json
$vars = @{}
foreach ($v in $environment.values) { if ($v.enabled -ne $false) { $vars[$v.key] = [string]$v.value } }
$required = @('baseGateway','productoCodigo')
if ($Paso -eq '02') { $required += @('pedidoA','eiRun') }
if ($Paso -in @('03','04')) { $required += 'pedidoA' }
if ($Paso -in @('05','08')) { $required += 'pedidoB' }
if ($Paso -eq '06') { $required += 'pedidoInexistente' }
if ($Paso -in @('09','Consultas')) { $required += @('pedidoA','pedidoB','fechaRevisionA') }
if ($Paso -eq '10') { $required += @('pedidoA','pedidoB') }
if ($Paso -eq '11') { $required += @('totalConsulta','revisadosConsulta') }
if ($Paso -in @('01','D2','Principal')) { $required += 'stockInicial' }
if ($Paso -eq 'Principal') { $required += 'pedidoInexistente' }
foreach ($key in $required) { if ([string]::IsNullOrWhiteSpace($vars[$key])) { throw "Falta variable: $key" } }
if ($Paso -in @('01','Principal') -and ($vars['pedidoA'] -or $vars['pedidoB'] -or $vars['eiRun'])) { throw 'Ya existe una corrida. Recuperar IDs; no repetir 01.' }
if ($Paso -eq '02' -and $vars['pedidoB']) { throw 'Pedido B ya existe.' }
if ($Paso -eq '03' -and $vars['fechaRevisionA']) { throw 'A ya fue revisado.' }
$collection = Get-Content "$root/postman/EI-4622.postman_collection.json" -Raw | ConvertFrom-Json
$prefixes = if ($Paso -eq 'Principal') { 1..11 | ForEach-Object { '{0:D2}' -f $_ } } elseif ($Paso -eq 'Consultas') { @('07','08','09','10','11') } else { @($Paso) }
$selected = @()
$requests = @($collection.item | ForEach-Object { $_.item })
foreach ($prefix in $prefixes) {
    $matches = @($requests | Where-Object { $_.name.StartsWith("$prefix ") })
    if ($matches.Count -ne 1) { throw "Paso ambiguo o inexistente: $prefix" }
    $selected += $matches[0]
}
$collection.item = $selected
if ($Paso -eq 'D1') {
    $collection.item[0].event[0].script.exec += 'pm.test("Stock inicial EI = 100",()=>pm.expect(pm.response.json().stock).to.eql(100));'
}
$output = Join-Path $root ('evidencias/newman/' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff') + '-' + $Paso)
New-Item -ItemType Directory -Path $output -Force | Out-Null
$inputCollection = Join-Path $output 'coleccion.json'
$collection | ConvertTo-Json -Depth 100 | Set-Content -LiteralPath $inputCollection -Encoding UTF8
Copy-Item -LiteralPath $envPath -Destination (Join-Path $output 'entorno-antes.json')
if ($Preparar) { Write-Host "Preparado sin solicitudes HTTP: $output"; exit 0 }
$newman = Join-Path $root '.local-tools/node_modules/.bin/newman.cmd'
if (-not (Test-Path -LiteralPath $newman)) { throw 'Instalar Newman: npm.cmd install --prefix .local-tools --no-audit --no-fund newman@6' }
# Un marcador exclusivo evita repetir creaciones incluso si se pierde la respuesta.
if ($Paso -in @('01','02','Principal')) {
    $marker = "$envPath.$Paso.started"
    $handle = [System.IO.File]::Open($marker, 'CreateNew', 'Write', 'None')
    $handle.Dispose()
}
& $newman run $inputCollection -e $envPath --iteration-count 1 --bail --timeout-request 15000 --timeout-script 10000 --reporters cli,json,junit --reporter-json-export "$output/reporte.json" --reporter-junit-export "$output/junit.xml" --export-environment "$output/entorno-despues.json"
$result = $LASTEXITCODE
Write-Host "Reportes y entorno actualizado: $output"
if ($result -ne 0) { Write-Warning 'Detenido. Si fallo 01/02, recuperar IDs por eiRun en MySQL antes de continuar; no reenviar.' }
exit $result
