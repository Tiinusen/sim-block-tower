param([Parameter(Mandatory=$true)][string]$RunDirectory)
$ErrorActionPreference = 'Stop'
$folder = [System.IO.Path]::GetFullPath($RunDirectory)
New-Item -ItemType Directory -Path $folder -Force | Out-Null
# Refuse any previous test session or existing save; never delete a save.
$saves = Join-Path $folder 'saves'
if ((Test-Path -LiteralPath $saves) -and @(Get-ChildItem -LiteralPath $saves -Force).Count -ne 0) {
  throw 'Existing saves detected. Extract the test ZIP into a NEW empty folder. No save has been deleted.'
}
foreach ($name in @('k3-session.token','k3-session.claimed','k3-auto-exit.ready','k3-auto-exit.tmp','k3-resume.authorized','sbt-k3-evidence')) {
  if (Test-Path -LiteralPath (Join-Path $folder $name)) { throw "Previous test session ($name). Use a new empty extraction." }
}
$options = Join-Path $folder 'options.txt'
$defaults = Join-Path $PSScriptRoot 'TEST-CLIENT-OPTIONS.defaults.txt'
if (!(Test-Path -LiteralPath $defaults)) { throw 'Missing bundled TEST-CLIENT-OPTIONS.defaults.txt' }
$values = [ordered]@{}
foreach ($line in [System.IO.File]::ReadAllLines($defaults)) {
  $trim = $line.Trim()
  if ($trim.Length -eq 0 -or $trim.StartsWith('#')) { continue }
  $pair = $trim.Split(':',2)
  if ($pair.Count -ne 2 -or $pair[0].Length -eq 0) { throw "Invalid default option $line" }
  $values[$pair[0]] = $pair[1]
}
$existing = @()
if (Test-Path -LiteralPath $options) {
  $backup = "$options.sbt-original-backup"
  if (!(Test-Path -LiteralPath $backup)) { Copy-Item -LiteralPath $options -Destination $backup }
  $existing = @([System.IO.File]::ReadAllLines($options))
}
$seen = @{}
$updated = New-Object System.Collections.Generic.List[string]
foreach ($line in $existing) {
  $key = $line.Split(':',2)[0].Trim()
  if ($values.Contains($key)) {
    if (!($seen.ContainsKey($key))) { $updated.Add("${key}:$($values[$key])"); $seen[$key]=$true }
  } else { $updated.Add($line) }
}
foreach ($key in $values.Keys) { if (!$seen.ContainsKey($key)) { $updated.Add("${key}:$($values[$key])") } }
[System.IO.File]::WriteAllLines($options,$updated.ToArray(),(New-Object System.Text.UTF8Encoding($false)))
Write-Host "TEST OPTIONS APPLIED ONLY TO: $options"
foreach ($key in $values.Keys) { Write-Host "  ${key}:$($values[$key])" }

# Session is created only after all guards and option updates pass. One world per invocation.
$token = [Guid]::NewGuid().ToString()
[System.IO.File]::WriteAllText((Join-Path $folder 'k3-session.token'),$token,(New-Object System.Text.UTF8Encoding($false)))
Write-Host "K3 fresh session: $token"
