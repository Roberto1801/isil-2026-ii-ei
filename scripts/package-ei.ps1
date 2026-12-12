. "$PSScriptRoot/common-ei.ps1"
foreach($service in $EiServices) {
 $project=Join-Path $EiRoot $service.Name
 & $EiMaven -B -ntp -DskipTests -f "$project\pom.xml" -l "$EiLogs\package-$($service.Name).log" package
 if($LASTEXITCODE){throw "Empaquetado fallido: $($service.Name); consulte log local."}
 Write-Output "Empaquetado: $($service.Name)"
}
