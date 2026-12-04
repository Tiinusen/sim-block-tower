$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$run = Join-Path $root 'k3-work\run'
$phase = 1
$paths = @()
$paths += @(Get-ChildItem -LiteralPath $root -Filter 'k3-*.log' -File | ForEach-Object FullName)
foreach ($rel in @('SHA256-SOURCE.txt','gradle.properties','k3-work\run\sbt-k3-evidence','k3-work\run\logs\latest.log','k3-work\run\logs\debug.log','k3-work\run\crash-reports','k3-work\run\k3-session.token','k3-work\run\k3-session.claimed','k3-work\run\k3-auto-exit.ready','k3-work\run\k3-resume.authorized')) {
    $p = Join-Path $root $rel
    if (Test-Path -LiteralPath $p) { $paths += $p }
}
$worlds = @()
$saves = Join-Path $run 'saves'
if (Test-Path -LiteralPath $saves) { $worlds = @(Get-ChildItem -LiteralPath $saves -Directory -Force | Where-Object { -not ($_.Attributes -band [IO.FileAttributes]::ReparsePoint) }) }
$journal = $null
if ($worlds.Count -eq 1) {
    $journal = Join-Path $worlds[0].FullName 'simblocktower\foundation-v1.journal'
    if (Test-Path -LiteralPath $journal -PathType Leaf) { $paths += $journal }
}
# Best effort raw evidence even on failed diagnostics; launcher calls us only after exit.
$savedComplete=$false; $savedError='No unique disposable save'
if ($worlds.Count -eq 1 -and $env:K3_BUILD_ONLY -ne '1') {
    try {
        # Export actual saved region after the normal client/server process has stopped.
        # MC 26.1+ stores overworld data beneath dimensions/minecraft/overworld.
        # Only the disposable fixture's region and level.dat; no external user save.
        $save=$worlds[0].FullName
        $region=Join-Path $save 'dimensions\minecraft\overworld\region'
        $copy=Join-Path $run "sbt-k3-evidence\storage-phase$phase"
        if (Test-Path -LiteralPath $copy) { throw 'Duplicate storage export' }
        New-Item -ItemType Directory -Path $copy -Force | Out-Null
        if ($paths -notcontains (Join-Path $run 'sbt-k3-evidence')) { $paths += (Join-Path $run 'sbt-k3-evidence') }
        $entityRegion=Join-Path $save 'dimensions\minecraft\overworld\entities'
        $files=@((Join-Path $save 'level.dat'),(Join-Path $region 'r.2.2.mca'),(Join-Path $region 'r.6.2.mca'),(Join-Path $entityRegion 'r.6.2.mca'))
        $markers=@(Get-ChildItem -LiteralPath $save -Recurse -File -Filter '*world_identity*.dat' | Where-Object { !($_.Attributes -band [IO.FileAttributes]::ReparsePoint) })
        foreach ($marker in $markers) { $files += $marker.FullName }
        foreach ($name in @('c.64.64.mcc','c.65.64.mcc','c.192.64.mcc','c.193.64.mcc')) { $file=Join-Path $region $name; if (Test-Path -LiteralPath $file -PathType Leaf) { $files += $file } }
        foreach ($name in @('c.192.64.mcc','c.193.64.mcc')) { $file=Join-Path $entityRegion $name; if (Test-Path -LiteralPath $file -PathType Leaf) { $files += $file } }
        $hashes=@(); $missing=@()
        foreach ($file in $files) {
            if (!(Test-Path -LiteralPath $file -PathType Leaf)) { $missing += $file; continue }
            $item=Get-Item -LiteralPath $file
            if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Reparse-point save data refused' }
            $exportName=if ($item.DirectoryName -eq $entityRegion) { 'entities-'+$item.Name } else { $item.Name }
            $destFile=Join-Path $copy $exportName
            Copy-Item -LiteralPath $file -Destination $destFile
            $hash=(Get-FileHash -LiteralPath $destFile -Algorithm SHA256).Hash.ToLowerInvariant()
            if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLowerInvariant() -ne $hash) { throw 'Saved file changed while copying' }
            $hashes += "$hash  $exportName"
        }
        Set-Content -LiteralPath (Join-Path $copy 'SHA256-SAVED.txt') -Value $hashes -Encoding ASCII
        if ($missing.Count -gt 0) { throw ("Missing saved files: " + ($missing -join ", ")) }
        $savedComplete=$true; $savedError=''
    } catch { $savedError=$_.Exception.Message }
}
$status = 'INCOMPLETE_OR_FAIL'; $reason = 'Missing or non-passing terminal evidence'
try {
    if ($env:K3_PROCESS_EXIT -ne '0') { throw 'Launcher setup/build/client returned an error' }
    if ($env:K3_BUILD_ONLY -eq '1') { $status='BUILD_ONLY'; $reason='No physical test requested' }
    else {
        $expected = 'PASS_K3_BOUNDARY_ENTITY_STORAGE_SCOPED'
        $token = [Guid]::Parse((Get-Content -LiteralPath (Join-Path $run 'k3-session.token') -Raw).Trim()).ToString()
        $claim = (Get-Content -LiteralPath (Join-Path $run 'k3-session.claimed') -Raw).Trim()
        $ready = @(Get-Content -LiteralPath (Join-Path $run 'k3-auto-exit.ready'))
        if ($claim -ne $token -or $ready.Count -ne 2 -or $ready[0] -ne $token -or $ready[1] -ne $expected) { throw 'Session identity or terminal result mismatch' }
        $trace = @(Get-Content -LiteralPath (Join-Path $run "sbt-k3-evidence\events-$token.tsv"))
        $ordered=@(); $saveRows=@(); $dueCount=0; $entityId=$null
        $expectedDues=@('1; A=1000; B=1000; writes=0','2; A=2000; B=1000; writes=2')
        foreach ($line in $trace) {
            $f=$line.Split("`t",4)
            if ($f.Count -ne 4 -or $f[1] -ne $token) { throw 'Malformed/mixed run trace' }
            $kind=$f[2]; $detail=$f[3]
            switch ($kind) {
                'SAVE' { $saveRows += $detail }
                'TEST_RULE' { if ($detail -ne 'spawn_mobs=false in new disposable world only; no unrelated entity removals') { throw 'Unexpected test rule' }; $ordered += $kind }
                'AUTH_BODY_REFUSAL' { if ($detail -ne 'real loaded armor stand refused; no scope or writes') { throw 'Wrong body refusal' }; $ordered += $kind }
                'AUTH_ENTITY_MARKER' { if ($detail -notmatch '^uuid=([0-9a-f-]{36}); chunk=193,64; outside room, inside watched chunk$') { throw 'Wrong persistent entity marker' }; $entityId=[Guid]::Parse($Matches[1]).ToString(); $ordered += $kind }
                'AUTH_PRE_UNLOAD' { if ($detail -ne 'loaded boundary armed before departure') { throw 'Wrong pre-unload witness' }; $ordered += $kind }
                'AUTH_ENTITY_STORAGE' { if (!$entityId -or $detail -ne "uuid=$entityId; chunks=2; markerOccurrences=1; absent=true; no entity instantiation; other dependencies unknown") { throw 'Missing actual native entity storage identity' }; $ordered += $kind }
                'AUTH_ENTITY_REJOIN' { if (!$entityId -or $detail -ne "uuid=$entityId; same persistent entity identity; not NPC authority") { throw 'Wrong rejoin entity identity' }; $ordered += $kind }
                'AUTH_BODY_WAIT' { if ($detail -notmatch '^actual WAIT_BODY; preflight waits=([2-9][0-9]|1[6-9]|[1-9][0-9]{2,}); actual refusals=0; original writes=0; fixture blocker=[0-9a-f-]{36}; blockers=\[[0-9a-f, -]+\]$') { throw 'Missing actual body refusal' }; $ordered += $kind }
                'AUTH_BODY_CLEARED' { if ($detail -ne 'only identified fixture items relocated; no body exclusion; no writes') { throw 'Missing explicit fixture relocation' }; $ordered += $kind }
                'AUTH_EXPOSURE_FENCE' { if ($detail -ne 'complete physical receipts; no current room qualification or actual input') { throw 'Wrong post-receipt exposure fence' }; $ordered += $kind }
                'FINAL_LOGICAL' { if ($detail -ne 'two original receipts; 78/80 verified; absent=true; no commission; writes=0') { throw 'Wrong logical receipts' }; $ordered += $kind }
                'AUTH_CERT' { if ($detail -ne 'two original receipts; 78/80 physical; actual stored sample; guarded candidate; residual synthetic closure') { throw 'Wrong certificate' }; $ordered += $kind }
                'AUTH_COMMISSION' { if ($detail -ne 'operational receipt; physical 78/80; writes=0') { throw 'Wrong commission' }; $ordered += $kind }
                'AUTH_FIRST_ACTUAL_INPUT' { if ($detail -notmatch '^condition=(FUNCTIONAL|BLOCKED); after committed physical release$') { throw 'Wrong fresh input' }; $ordered += $kind }
                'AUTH_MATERIALIZED' { if ($detail -ne '80/80; writes=2; original commission retained; actual fact') { throw 'Wrong materialization' }; $ordered += $kind }
                'AUTH_NATIVE_GUARD' { if ($detail -notmatch '^break=[1-9][0-9]*; use=[1-9][0-9]*; explosion=[1-9][0-9]*; falling=[1-9][0-9]*; fluid=[1-9][0-9]*; piston=[1-9][0-9]*; send=[1-9][0-9]*; occupiedExplosion=[1-9][0-9]*; resolvedPiston=[1-9][0-9]*; baseline=exact; outsideExplosion=applied$') { throw 'Missing actual native channel witness' }; $ordered += $kind }
                'AUTH_BARRIER_RELEASE' { if ($detail -ne 'two admitted native writes; full committed readback; scope released') { throw 'Wrong release' }; $ordered += $kind }
                'AUTH_NATIVE_RELEASE' { if ($detail -ne 'chunksSent=2; break=applied; use=applied; sand=applied; fluid=applied; piston=applied') { throw 'Wrong post-release effects' }; $ordered += $kind }
                'AUTH_DUE' {
                    if ($dueCount -ge $expectedDues.Count -or !($detail -match '^period=([0-9]+; A=[0-9]+; B=[0-9]+; writes=[0-9]+); absentA=([0-9]+); absentB=([0-9]+)$')) { throw 'Malformed due' }
                    $due=$Matches[1]; $absentA=[long]$Matches[2]; $absentB=[long]$Matches[3]
                    if ($due -ne $expectedDues[$dueCount]) { throw 'Wrong original rent' }
                    if (($due.StartsWith('1;') -and $absentB -lt 80) -or (!$due.StartsWith('1;') -and $absentA -lt 80)) { throw 'Absent precondition not met' }
                    $ordered += ('DUE:'+$due.Substring(0,1)); $dueCount++
                }
                'COMPLETE' { if (!$detail.StartsWith($expected+';') -or !$detail.Contains('G-U0=NOT_PASSED')) { throw 'Invalid COMPLETE' }; $ordered += $kind }
                'STOP' { if ($detail -ne 'journal drained') { throw 'Unexpected STOP receipt' }; $ordered += $kind }
                'STOP_FAILED' { throw 'Journal shutdown failed' }
            }
        }
        $required='TEST_RULE,AUTH_BODY_REFUSAL,AUTH_ENTITY_MARKER,AUTH_PRE_UNLOAD,FINAL_LOGICAL,AUTH_ENTITY_STORAGE,AUTH_CERT,AUTH_COMMISSION,DUE:1,AUTH_ENTITY_REJOIN,AUTH_NATIVE_GUARD,AUTH_BODY_WAIT,AUTH_BODY_CLEARED,AUTH_EXPOSURE_FENCE,AUTH_BARRIER_RELEASE,AUTH_FIRST_ACTUAL_INPUT,AUTH_MATERIALIZED,AUTH_NATIVE_RELEASE,DUE:2,COMPLETE,STOP'
        if (($ordered -join ',') -ne $required) { throw 'Missing, duplicate or unordered scoped evidence' }
        if ($worlds.Count -ne 1 -or $saveRows.Count -ne 1 -or $saveRows[0] -ne $worlds[0].FullName -or !(Test-Path -LiteralPath $journal -PathType Leaf) -or (Get-Item -LiteralPath $journal).Length -le 0) { throw 'Missing or mismatched journal/save' }
        if (!$savedComplete) { throw "Raw saved-file export incomplete: $savedError" }
        if ($markers.Count -ne 1) { throw 'Expected exactly one native world identity marker in disposable save' }
        $status=$expected; $reason='Scoped pre-unload/rejoin and separate entity storage; residual synthetic closure; independent review required; G-U0=NOT_PASSED' 
    }
} catch { $reason = $_.Exception.Message }
$summary = Join-Path $root 'k3-export-result.log'
Set-Content -LiteralPath $summary -Value @("STATUS=$status", "PHASE=$phase", "REASON=$reason", "SAVED_COMPLETE=$savedComplete", "SAVED_ERROR=$savedError") -Encoding UTF8
$paths = @($paths + $summary | Select-Object -Unique)
$dest = Join-Path $root 'K3-evidence.zip'
if (Test-Path -LiteralPath $dest) { $dest = Join-Path $root ('K3-evidence-diagnostic-' + [Guid]::NewGuid().ToString() + '.zip') }
Compress-Archive -LiteralPath $paths -DestinationPath $dest
Write-Host "Evidence collected: $dest"
Write-Host "$status : $reason"
if ($status -eq 'INCOMPLETE_OR_FAIL') { exit 1 }
exit 0
