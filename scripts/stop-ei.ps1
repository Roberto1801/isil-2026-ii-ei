. "$PSScriptRoot/common-ei.ps1"
$statePath=Join-Path $EiLocal 'processes.json'
if(!(Test-Path $statePath)){Write-Output 'No hay procesos registrados por EI.';return}
$state=Get-Content $statePath -Raw | ConvertFrom-Json
for($i=$state.Count-1;$i -ge 0;$i--) {
 $record=$state[$i];$process=Get-Process -Id $record.Pid -ErrorAction SilentlyContinue
 if(!$process){continue}
 $info=Get-CimInstance Win32_Process -Filter "ProcessId=$($record.Pid)"
 if($process.StartTime.ToUniversalTime().ToString('o') -ne $record.Started -or !$info.CommandLine.Contains($EiRoot) -or $process.ProcessName -ne 'java') {
  throw "Identidad no coincide para $($record.Name); no se detuvo el proceso."
 }
 Stop-Process -Id $record.Pid
 Write-Output "Detenido exclusivamente EI: $($record.Name)"
}
