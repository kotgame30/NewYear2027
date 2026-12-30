[CmdletBinding()]
param(
    [Parameter(Mandatory)][string]$JdkDirectory,
    [Parameter(Mandatory)][string]$NeoLibraries,
    [Parameter(Mandatory)][string]$OutputDirectory,
    [Parameter(Mandatory)][string]$ClientLibraries,
    [string]$PonderLibrary,
    [string]$CreateJar,
    [string]$JeiJar,
    [switch]$IncludeSmoke,
    [switch]$IncludeChecks,
    [switch]$IncludeField,
    [switch]$IncludeUpgrade
)
$ErrorActionPreference = 'Stop'
$jdk = (Resolve-Path -LiteralPath (Join-Path $JdkDirectory 'bin')).Path
$libraries = (Resolve-Path -LiteralPath $NeoLibraries).Path
$neo = Join-Path $libraries 'net/neoforged/neoforge/21.1.268'
$client = (Resolve-Path -LiteralPath $ClientLibraries).Path
$classpath = @(
    (Join-Path $client 'net/neoforged/neoforge/21.1.268/neoforge-21.1.268-client.jar'),
    (Join-Path $client 'net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar'),
    (Join-Path $neo 'neoforge-21.1.268-server.jar'),
    (Join-Path $neo 'neoforge-21.1.268-universal.jar'),
    (Join-Path $libraries 'net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-srg.jar')
)
foreach ($entry in $classpath) {
    if (!(Test-Path -LiteralPath $entry -PathType Leaf)) { throw "Missing server library: $entry" }
}
$classpath += @(Get-ChildItem -LiteralPath $libraries -Filter '*.jar' -Recurse -File |
    Where-Object FullName -NotMatch 'net[\\/]minecraft[\\/](server|client)[\\/]|net[\\/]neoforged[\\/]neoforge[\\/]' |
    ForEach-Object FullName)
if (Test-Path -LiteralPath $OutputDirectory) { throw 'Choose a new output directory.' }
$out = (New-Item -ItemType Directory -Path $OutputDirectory).FullName
$classes = (New-Item -ItemType Directory -Path (Join-Path $out 'classes')).FullName

function Quote-JavaArgument([string]$value) {
    '"' + $value.Replace('\', '/') + '"'
}
$sources = @(Get-ChildItem -LiteralPath "$PSScriptRoot/src" -Filter '*.java' -File -Recurse |
    Sort-Object FullName | ForEach-Object { Quote-JavaArgument $_.FullName })
if ($CreateJar -and $PonderLibrary) { throw 'Choose either -CreateJar or -PonderLibrary.' }
if ($CreateJar) {
    # Never install a second copy, mix in assets or alter the supplied Create archive.
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $create = [IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $CreateJar).Path)
    try {
        $entry = $create.GetEntry('META-INF/jarjar/ponder-neoforge-1.0.82+mc1.21.1.jar')
        if (!$entry -or $entry.Length -gt 32MB) { throw 'Expected the Ponder library included in Create 6.0.10 for 1.21.1.' }
        $PonderLibrary = Join-Path $out 'ponder-compile-only.jar'
        [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $PonderLibrary, $false)
        if ((Get-FileHash -LiteralPath $PonderLibrary -Algorithm SHA256).Hash -ne '0CF4611AD853042B689AC386184C5BBE02950EFCFFDDB49E5F604E82BADDB0DC') {
            throw 'Unexpected Ponder library. Use a verified Create 6.0.10 archive.'
        }
    } finally { $create.Dispose() }
}
if ($PonderLibrary) {
    $classpath += (Resolve-Path -LiteralPath $PonderLibrary -ErrorAction Stop).Path
    $sources += @(Get-ChildItem -LiteralPath "$PSScriptRoot/compat/ponder" -Filter '*.java' -File -Recurse |
        Sort-Object FullName | ForEach-Object { Quote-JavaArgument $_.FullName })
}
if ($JeiJar) {
    $classpath += (Resolve-Path -LiteralPath $JeiJar -ErrorAction Stop).Path
    $sources += @(Get-ChildItem -LiteralPath "$PSScriptRoot/compat/jei" -Filter '*.java' -File -Recurse |
        Sort-Object FullName | ForEach-Object { Quote-JavaArgument $_.FullName })
}
$argsFile = Join-Path $out 'javac.args'
[IO.File]::WriteAllLines($argsFile, @(
    '--release', '21', '-encoding', 'UTF-8', '-proc:none', '-cp',
    (Quote-JavaArgument ($classpath -join ';')), '-d', (Quote-JavaArgument $classes)
) + $sources, [Text.UTF8Encoding]::new($false))
& "$jdk/javac.exe" "@$argsFile"
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed.' }

$jar = Join-Path $out 'FrostBases-0.10.1.jar'
& "$jdk/jar.exe" "-J-Djava.io.tmpdir=$out" --create --date=2026-12-26T00:00:00Z --file $jar -C $classes . -C "$PSScriptRoot/resources" .
if ($LASTEXITCODE -ne 0) { throw 'Packaging failed.' }
Get-FileHash -LiteralPath $jar

function Build-TestFixture([string]$Name, [string]$Directory) {
    $smokeClasses = (New-Item -ItemType Directory -Path (Join-Path $out "$Name-classes")).FullName
    $smokeJar = Join-Path $out "FrostBases-$Name.jar"
    $smokeSources = @(Get-ChildItem -LiteralPath "$PSScriptRoot/$Directory/src" -Filter '*.java' -File -Recurse |
        Sort-Object FullName | ForEach-Object { Quote-JavaArgument $_.FullName })
    $smokeArgs = Join-Path $out "$Name.args"
    [IO.File]::WriteAllLines($smokeArgs, @(
        '--release', '21', '-encoding', 'UTF-8', '-proc:none', '-cp',
        (Quote-JavaArgument (($classpath + $jar) -join ';')), '-d', (Quote-JavaArgument $smokeClasses)
    ) + $smokeSources, [Text.UTF8Encoding]::new($false))
    & "$jdk/javac.exe" "@$smokeArgs"
    if ($LASTEXITCODE -ne 0) { throw 'Fixture compilation failed.' }
    & "$jdk/jar.exe" "-J-Djava.io.tmpdir=$out" --create --date=2026-12-26T00:00:00Z --file $smokeJar -C $smokeClasses . -C "$PSScriptRoot/$Directory/resources" .
    if ($LASTEXITCODE -ne 0) { throw 'Fixture packaging failed.' }
    Get-FileHash -LiteralPath $smokeJar
}
if ($IncludeSmoke) { Build-TestFixture 'smoke' 'smoke' }
if ($IncludeChecks) { Build-TestFixture 'checks' 'checks' }
if ($IncludeField) { Build-TestFixture 'field' 'checks/field14' }
if ($IncludeUpgrade) { Build-TestFixture 'upgrade' 'checks/upgrade' }
