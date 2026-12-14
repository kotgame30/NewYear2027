param(
    [switch]$Probe,
    [string]$JdkDirectory = "$PSScriptRoot/../../../jdk-21.0.13.1+2",
    [string]$LibrariesDirectory = "$PSScriptRoot/runtime/libraries",
    [string]$OutputDirectory = $PSScriptRoot
)
$ErrorActionPreference = 'Stop'

$jdk = (Resolve-Path -LiteralPath "$JdkDirectory/bin").Path
$libraries = (Resolve-Path -LiteralPath $LibrariesDirectory).Path
$neo = "$libraries/net/neoforged/neoforge/21.1.268"
$requiredJars = @(
    "$neo/neoforge-21.1.268-server.jar"
    "$neo/neoforge-21.1.268-universal.jar"
    "$libraries/net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-srg.jar"
)
$outputPath = (New-Item -ItemType Directory -Path $OutputDirectory -Force).FullName
$modJar = "$outputPath/LuckyGroundwork.jar"
if ($Probe) {
    $source = "$PSScriptRoot/probe"
    $requiredJars += $modJar
} else {
    $source = "$PSScriptRoot/groundwork"

}
$classPath = @(Resolve-Path -LiteralPath $requiredJars | ForEach-Object Path)
$classPath += @(Get-ChildItem -LiteralPath $libraries -Filter '*.jar' -Recurse -File |
    Where-Object { $_.FullName -notlike '*net\minecraft\server\*' -and $_.FullName -notlike '*neoforged\neoforge\21.1.268*' } |
    Sort-Object FullName | ForEach-Object FullName)

$work = (New-Item -ItemType Directory "$PSScriptRoot/runs/build-$([guid]::NewGuid().ToString('N'))").FullName
$classes = (New-Item -ItemType Directory "$work/classes").FullName
$sources = (Get-ChildItem -LiteralPath $source -Filter '*.java' -File).FullName
# A full NeoForge class path can exceed the Windows command line length limit.
$arguments = '-cp "' + ($classPath -join ';').Replace('\','/') + '"'
[IO.File]::WriteAllText("$work/javac.args", $arguments)
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -Xmaxerrs 250 -proc:none "@$work/javac.args" -d $classes $sources
if ($LASTEXITCODE) { throw 'Compile failed' }

New-Item -ItemType Directory "$classes/META-INF" | Out-Null
Copy-Item -LiteralPath "$source/neoforge.mods.toml" -Destination "$classes/META-INF"
if (!$Probe) {
    Copy-Item -LiteralPath "$source/luckygroundwork.mixins.json","$source/lucky-integrated.properties" -Destination $classes
    Copy-Item -LiteralPath "$source/assets" -Destination $classes -Recurse
    if (Test-Path -LiteralPath "$source/data") {
        Copy-Item -LiteralPath "$source/data" -Destination $classes -Recurse
    }
}
# Normalize checkout line endings and ZIP timestamps for repeatable builds with the same JDK.
Get-ChildItem -LiteralPath $classes -Recurse -File | Where-Object Extension -In '.toml','.json','.properties' | ForEach-Object {
    $text = [IO.File]::ReadAllText($_.FullName)
    [IO.File]::WriteAllText($_.FullName, $text.Replace("`r`n", "`n"))
}
& "$jdk/jar.exe" --create --date=2000-01-01T00:00:00Z --file "$work/build.jar" -C $classes .
if ($LASTEXITCODE) { throw 'Packaging failed' }

if ($Probe) {
    $probePath = if ($outputPath -eq $PSScriptRoot) { "$PSScriptRoot/runs" } else { $outputPath }
    Copy-Item -LiteralPath "$work/build.jar" -Destination "$probePath/lucky-probe.jar" -Force
    return
}

Copy-Item -LiteralPath "$work/build.jar" -Destination $modJar -Force
Get-FileHash -LiteralPath $modJar | ForEach-Object { $_.Hash + '  LuckyGroundwork.jar' } |
    Set-Content -LiteralPath "$outputPath/SHA256SUMS.txt" -Encoding Ascii
