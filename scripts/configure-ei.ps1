param([ValidateSet(3306,3307)][int]$MySqlPort=3306)
. "$PSScriptRoot/common-ei.ps1"
$path=Join-Path $EiLocal 'secrets.clixml'
$secrets=if(Test-Path $path){Get-EiSecrets}else{@{}}
foreach($port in @($MySqlPort)) {
 $credential=Get-Credential -Message "Cuenta MySQL conocida en puerto $port (no se restablecen contrasenas)"
 if(!$credential){throw 'Configuracion cancelada.'}
 Invoke-EiMysql $credential $port 'SELECT 1;' | Out-Null
 $secrets["mysql$port"]=$credential
}
$secrets['mysqlPort']=$MySqlPort
if(!$secrets.ContainsKey('sql')) {
 $secrets['sql']=New-Object PSCredential('ei4622_app',(ConvertTo-SecureString (New-EiPassword) -AsPlainText -Force))
}
foreach($key in @('webOperador','webConsulta')) {
 if(!$secrets.ContainsKey($key)){$secrets[$key]=ConvertTo-SecureString (New-EiPassword) -AsPlainText -Force}
}
Save-EiSecrets $secrets
Write-Output 'Credenciales verificadas y guardadas con DPAPI, excluidas de Git. No se modificaron bases.'

