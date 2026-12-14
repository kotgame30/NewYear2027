param(
    [switch]$Probe,
    [string]$JdkDirectory = "$PSScriptRoot/../../../jdk-21.0.13.1+2",
    [string]$VendorDirectory = "$PSScriptRoot/../11-lucky-survival/vendor-local",
    [string]$LibrariesDirectory = "$PSScriptRoot/../11-lucky-survival/neoforge-preview/libraries",
    [string]$OutputDirectory = $PSScriptRoot
)
$ErrorActionPreference = 'Stop'

$jdk = (Resolve-Path -LiteralPath "$JdkDirectory/bin").Path
$libraries = (Resolve-Path -LiteralPath $LibrariesDirectory).Path
$neo = "$libraries/net/neoforged/neoforge/21.8.57"
$requiredJars = @(
    "$neo/neoforge-21.8.57-server.jar"
    "$neo/neoforge-21.8.57-universal.jar"
    "$VendorDirectory/lucky-block-neoforge-1.21.6-13.0.jar"
)
$outputPath = (New-Item -ItemType Directory -Path $OutputDirectory -Force).FullName
$modJar = "$outputPath/LuckyGroundwork.jar"
if ($Probe) {
    $source = "$PSScriptRoot/probe"
    $requiredJars += $modJar
} else {
    $source = "$PSScriptRoot/groundwork"
    $map = "$PSScriptRoot/WinterSurvival.zip"
    if (!(Test-Path -LiteralPath $map -PathType Leaf)) {
        $map = "$PSScriptRoot/../11-lucky-survival/WinterSurvival.zip"
    }
    $map = (Resolve-Path -LiteralPath $map).Path
}
$classPath = @(Resolve-Path -LiteralPath $requiredJars | ForEach-Object Path)
$classPath += @(Get-ChildItem -LiteralPath $libraries -Filter '*.jar' -Recurse -File |
    Where-Object { $_.FullName -notlike '*net\minecraft\server\*' -and $_.FullName -notlike '*neoforged\neoforge\21.8.57*' } |
    Sort-Object FullName | ForEach-Object FullName)

$work = (New-Item -ItemType Directory "$PSScriptRoot/runs/build-$([guid]::NewGuid().ToString('N'))").FullName
$classes = (New-Item -ItemType Directory "$work/classes").FullName
$sources = (Get-ChildItem -LiteralPath $source -Filter '*.java' -File).FullName
# A full NeoForge class path can exceed the Windows command line length limit.
$arguments = '-cp "' + ($classPath -join ';').Replace('\','/') + '"'
[IO.File]::WriteAllText("$work/javac.args", $arguments)
& "$jdk/javac.exe" --release 21 -encoding UTF-8 -proc:none "@$work/javac.args" -d $classes $sources
if ($LASTEXITCODE) { throw 'Compile failed' }

New-Item -ItemType Directory "$classes/META-INF" | Out-Null
Copy-Item -LiteralPath "$source/neoforge.mods.toml" -Destination "$classes/META-INF"
if (!$Probe) {
    Copy-Item -LiteralPath "$source/luckygroundwork.mixins.json","$source/lucky-integrated.properties" -Destination $classes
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
if ($outputPath -ne $PSScriptRoot) {
    foreach ($name in 'lucky-sites.tsv','preview-neoforge.ps1','gunsmod.ps1','install-guest-plus.ps1','README.md','ACCEPTANCE.md') {
        Copy-Item -LiteralPath "$PSScriptRoot/$name" -Destination $outputPath -Force
    }
}
if ($map -ne (Join-Path $outputPath 'WinterSurvival.zip')) {
    Copy-Item -LiteralPath $map -Destination $outputPath -Force
}
Copy-Item -LiteralPath "$work/build.jar" -Destination $modJar -Force
Get-FileHash -LiteralPath $modJar,"$outputPath/WinterSurvival.zip","$outputPath/lucky-sites.tsv" |
    ForEach-Object { $_.Hash + '  ' + (Split-Path $_.Path -Leaf) } |
    Set-Content -LiteralPath "$outputPath/SHA256SUMS.txt" -Encoding Ascii
