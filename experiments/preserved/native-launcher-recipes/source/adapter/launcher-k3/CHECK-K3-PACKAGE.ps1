$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$manifestPaths=@()
foreach ($line in Get-Content -LiteralPath (Join-Path $root 'SHA256-SOURCE.txt')) {
    if ($line -notmatch '^([0-9a-f]{64})  (.+)$') { throw 'Malformed source manifest' }
    $expected = $Matches[1]; $relative = $Matches[2]
    if ($manifestPaths -ccontains $relative) { throw "Duplicate manifest source: $relative" }
    $manifestPaths += $relative
    $file = Join-Path $root $relative
    if (!(Test-Path -LiteralPath $file -PathType Leaf)) { throw "Missing source: $relative" }
    if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLowerInvariant() -ne $expected) { throw "Source hash mismatch: $relative" }
}
foreach ($line in Get-Content -LiteralPath (Join-Path $root 'DOKUMENTATION\SHA256-DOKUMENTATION.txt')) {
    if ($line -notmatch '^([0-9a-f]{64})  (.+)$') { throw 'Malformed documentation manifest' }
    $expected = $Matches[1]; $file = Join-Path (Join-Path $root 'DOKUMENTATION') $Matches[2]
    if (!(Test-Path -LiteralPath $file -PathType Leaf)) { throw "Missing documentation: $file" }
    if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLowerInvariant() -ne $expected) { throw "Documentation hash mismatch: $file" }
}
foreach ($file in Get-ChildItem -LiteralPath (Join-Path $root 'src\main\java') -Recurse -File -Filter '*.java') {
    $relative = $file.FullName.Substring($root.Length).TrimStart('\').Replace('\','/')
    if ($manifestPaths -cnotcontains $relative) { throw "Unmanifested Java source: $relative" }
}
foreach ($required in @('src/main/java/com/simblocktower/foundation/OfficeProbeLayout.java','src/main/java/com/simblocktower/neoforge/StoredRoomReader.java','src/main/java/com/simblocktower/k3/K3StoredRoomBatch.java','src/main/java/com/simblocktower/k3/K3StoredProjectionBatch.java','src/main/java/com/simblocktower/neoforge/WorldSaveMarker.java','src/main/java/com/simblocktower/k3/K3OperationalAuthorityBatch.java','src/main/java/com/simblocktower/neoforge/RoomMaterializationBarrier.java','src/main/java/com/simblocktower/k3/NativeMaterializationHooks.java','src/main/java/com/simblocktower/k3/K3MaterializationChallenges.java','src/main/java/com/simblocktower/neoforge/RoomBoundaryWitness.java','src/main/java/com/simblocktower/k3/K3EntityRegionProbe.java')) {
    if ($manifestPaths -cnotcontains $required) { throw "Required standalone dependency missing: $required" }
}
# Mixin reserves the configured namespace and every subpackage at runtime.
# The ordinary @Mod entrypoint, bridge, access interface and data classes must live outside it.
$config = Get-Content -LiteralPath (Join-Path $root 'src\main\resources\sbt-k3-continuity.mixins.json') -Raw | ConvertFrom-Json
$prefix = [string]$config.package
if ([string]::IsNullOrWhiteSpace($prefix)) { throw 'Empty Mixin package' }
$declared = @((@($config.mixins) + @($config.client) + @($config.server)) | Where-Object { $_ } | ForEach-Object { "$prefix.$_" })
if ($declared.Count -eq 0 -or @($declared | Select-Object -Unique).Count -ne $declared.Count) { throw 'Invalid Mixin class list' }
$seen = @()
foreach ($file in Get-ChildItem -LiteralPath (Join-Path $root 'src\main\java') -Recurse -File -Filter '*.java') {
    $text = Get-Content -LiteralPath $file.FullName -Raw
    $pkg = [regex]::Match($text, '(?m)^\s*package\s+([\w.]+)\s*;')
    if (!$pkg.Success) { throw "Missing package declaration: $($file.FullName)" }
    $namespace = $pkg.Groups[1].Value
    $fqcn = "$namespace.$($file.BaseName)"
    $reserved = ($namespace -ceq $prefix -or $namespace.StartsWith($prefix + '.', [StringComparison]::Ordinal))
    $registered = $declared -ccontains $fqcn
    $annotated = [regex]::IsMatch($text, '(?m)^\s*@Mixin\s*\(')
    if ($reserved -ne $registered -or $registered -ne $annotated) { throw "Mixin namespace violation: $fqcn" }
    if ($registered) { $seen += $fqcn }
}
foreach ($name in $declared) {
    if (@($seen | Where-Object { $_ -ceq $name }).Count -ne 1) { throw "Missing/duplicate Mixin class: $name" }
}
Write-Host 'K3 source, documentation and Mixin package isolation verified; no claim about build or runtime.'  
