$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$work = Join-Path $root 'k3-work'
if (Test-Path -LiteralPath $work) { throw 'Refusing existing non-package work directory' }
if ($env:SBT_K3_MDK) {
    $source = (Resolve-Path -LiteralPath $env:SBT_K3_MDK).Path
    if (!(Test-Path -LiteralPath (Join-Path $source 'gradlew.bat'))) { throw 'SBT_K3_MDK must be a clean matching MDK template' }
    if (Test-Path -LiteralPath (Join-Path $source 'run')) { throw 'Refusing MDK source with a run directory; use clean template' }
    Copy-Item -LiteralPath $source -Destination $work -Recurse
    Write-Host "Used explicitly supplied clean template $source"
} else {
    $archive = Join-Path $root 'k3-mdk-download.zip'
    $extract = Join-Path $root 'k3-mdk-extract'
    if (Test-Path -LiteralPath $extract) { throw 'Use fresh extraction after an incomplete template setup' }
    Invoke-WebRequest -Uri $env:MDK_URL -OutFile $archive
    Get-FileHash -LiteralPath $archive -Algorithm SHA256 | Format-List
    Expand-Archive -LiteralPath $archive -DestinationPath $extract
    $template = Join-Path $extract 'MDK-26.3-ModDevGradle-main'
    if (!(Test-Path -LiteralPath (Join-Path $template 'gradlew.bat'))) { throw 'Expected MDK wrapper missing' }
    Move-Item -LiteralPath $template -Destination $work
}
Set-Content -LiteralPath (Join-Path $work '.sbt-k3-work') -Value 'I0.17x K3r8 native storage development source probe'
