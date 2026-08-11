$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$mavenCommand = 'D:\maven\apache-maven-3.9.7\bin\mvn.cmd'
$jdkDirectory = 'D:\java\jdk'

if (-not (Test-Path -LiteralPath $mavenCommand)) {
    throw "Maven was not found at $mavenCommand"
}
if (-not (Test-Path -LiteralPath (Join-Path $jdkDirectory 'bin\java.exe'))) {
    throw "JDK 17 was not found at $jdkDirectory"
}

$env:JAVA_HOME = $jdkDirectory
Set-Location (Join-Path $projectRoot 'backend')
& $mavenCommand spring-boot:run '-Dspring-boot.run.profiles=local'

