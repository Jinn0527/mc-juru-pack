param([Parameter(Mandatory)][string]$Classpath)
# JDK 25. Classpath = Minecraft 26.3, Fabric API and loader, Iris, Sodium, UI and their dependencies.
$ErrorActionPreference='Stop'
$out=Join-Path $PSScriptRoot "build/$([guid]::NewGuid())"
$null=New-Item -ItemType Directory -Path $out -Force
foreach ($name in @('hull','glass')) {
    $root=Join-Path $PSScriptRoot $name
    $classes=Join-Path $out $name
    $files=(Get-ChildItem -LiteralPath "$root/src" -Recurse -Filter '*.java').FullName
    $meta=Get-Content "$root/resources/fabric.mod.json" -Raw | ConvertFrom-Json
    & javac -encoding UTF-8 -proc:none -d $classes -cp $Classpath $files
    if ($LASTEXITCODE) { throw "javac $name" }
    & jar --create --file "$out/$($meta.id)-$($meta.version).jar" -C $classes . -C "$root/resources" .
    if ($LASTEXITCODE) { throw "jar $name" }
    $Classpath="$classes;$Classpath"
}
Write-Output $out
