$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$run = Join-Path $root 'k3-work\run'
# The launcher runs this only after stage one returned success, exported its complete evidence,
# and the actual client process exited. Never authorize a different or pre-existing save.
if (!(Test-Path -LiteralPath (Join-Path $root 'K3-stage1-evidence.zip') -PathType Leaf)) { throw 'No completed first-session export' }
$summary = @(Get-Content -LiteralPath (Join-Path $root 'k3-export-result.log'))
if (!($summary -contains 'STATUS=PASS_K3_AUTHORITY_REFERENCE_SCOPED') -or !($summary -contains 'PHASE=1')) { throw 'First session not validated' }
$tokenFile=Join-Path $run 'k3-session.token'; $claimFile=Join-Path $run 'k3-session.claimed'; $readyFile=Join-Path $run 'k3-auto-exit.ready'
$token=[Guid]::Parse((Get-Content -LiteralPath $tokenFile -Raw).Trim()).ToString()
$ready=@(Get-Content -LiteralPath $readyFile)
if ((Get-Content -LiteralPath $claimFile -Raw).Trim() -ne $token -or $ready.Count -ne 2 -or $ready[0] -ne $token -or $ready[1] -ne 'PASS_K3_AUTHORITY_REFERENCE_SCOPED') { throw 'First session boundary mismatch' }
$worlds=@(Get-ChildItem -LiteralPath (Join-Path $run 'saves') -Directory -Force | Where-Object { -not ($_.Attributes -band [IO.FileAttributes]::ReparsePoint) })
if ($worlds.Count -ne 1) { throw 'Exactly one disposable save required' }
$save=$worlds[0].FullName
if (!(Test-Path -LiteralPath (Join-Path $save 'simblocktower\foundation-v1.journal') -PathType Leaf)) { throw 'First session journal missing' }
$trace=@(Get-Content -LiteralPath (Join-Path $run "sbt-k3-evidence\events-$token.tsv"))
$saveRows=@($trace | Where-Object { $_.Split("`t",4).Count -eq 4 -and $_.Split("`t",4)[2] -eq 'SAVE' })
if ($saveRows.Count -ne 1 -or $saveRows[0].Split("`t",4)[3] -ne $save) { throw 'First session save identity mismatch' }
$boundary=Join-Path $run 'sbt-k3-evidence\stage1-boundary'
$resume=Join-Path $run 'k3-resume.authorized'
if ((Test-Path -LiteralPath $boundary) -or (Test-Path -LiteralPath $resume)) { throw 'Restart already authorized; use fresh test package' }
New-Item -ItemType Directory -Path $boundary | Out-Null
foreach ($p in @($tokenFile,$claimFile,$readyFile)) { Move-Item -LiteralPath $p -Destination $boundary }
$next=[Guid]::NewGuid().ToString()
[IO.File]::WriteAllText($tokenFile,$next,(New-Object System.Text.UTF8Encoding($false)))
[IO.File]::WriteAllLines($resume,@($next,$save),(New-Object System.Text.UTF8Encoding($false)))
Write-Host "Resume only the same disposable world: $($worlds[0].Name)"
