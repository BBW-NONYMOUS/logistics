param(
    [string]$JdbcJar = "",
    [string]$JavaHome = ""
)

$ErrorActionPreference = 'Stop'
$project = $PSScriptRoot
$javaBin = if ($JavaHome) { Join-Path $JavaHome 'bin' } elseif (Get-Command javac -ErrorAction SilentlyContinue) {
    Split-Path (Get-Command javac).Source
} else {
    'C:\Program Files\Apache NetBeans\jdk\bin'
}
$javac = Join-Path $javaBin 'javac.exe'
$java = Join-Path $javaBin 'java.exe'
if (!(Test-Path $javac) -or !(Test-Path $java)) {
    throw 'Java 17 or newer is required. Set -JavaHome to the JDK directory.'
}
if (!$JdbcJar) {
    $JdbcJar = Get-ChildItem (Join-Path $env:USERPROFILE '.m2\repository\com\mysql\mysql-connector-j') `
        -Recurse -Filter 'mysql-connector-j-*.jar' -ErrorAction SilentlyContinue |
        Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
}
if (!$JdbcJar -or !(Test-Path $JdbcJar)) {
    throw 'MySQL Connector/J is required. Pass its jar path with -JdbcJar.'
}
$classes = Join-Path $project 'build\classes'
New-Item -ItemType Directory -Path $classes -Force | Out-Null
$sources = Get-ChildItem (Join-Path $project 'src') -Recurse -Filter '*.java' |
    Select-Object -ExpandProperty FullName
& $javac --release 17 -d $classes $sources
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
Copy-Item (Join-Path $project 'src\*.jpg') $classes -ErrorAction SilentlyContinue
& $java -cp "$classes;$JdbcJar" Login
if ($LASTEXITCODE -ne 0) { throw 'Application exited with an error.' }
