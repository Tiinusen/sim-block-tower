$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$run = Join-Path $root 'k3-work\run'
$paths = @(Get-ChildItem -LiteralPath $root -Filter 'k3-*.log' -File | ForEach-Object FullName)
foreach ($rel in @('SHA256-SOURCE.txt','gradle.properties','k3-work\run\sbt-k3-evidence','k3-work\run\logs\latest.log','k3-work\run\logs\debug.log','k3-work\run\crash-reports','k3-work\run\k3-session.token','k3-work\run\k3-session.claimed','k3-work\run\k3-auto-exit.ready','k3-work\run\k3-heartbeat.txt','k3-work\run\k3-heartbeat.tmp','k3-work\run\k3-watchdog.log')) {
    $p=Join-Path $root $rel; if (Test-Path -LiteralPath $p) { $paths += $p }
}
$worlds=@(); $savedComplete=$false; $savedError='No unique disposable save'; $journal=$null; $markers=@()
try {
    $saves=Join-Path $run 'saves'
    if (Test-Path -LiteralPath $saves) { $worlds=@(Get-ChildItem -LiteralPath $saves -Directory -Force | Where-Object { !($_.Attributes -band [IO.FileAttributes]::ReparsePoint) }) }
    if ($worlds.Count -eq 1) {
        $save=$worlds[0].FullName; $journal=Join-Path $save 'simblocktower\foundation-v1.journal'
        $ledger=Join-Path $save 'simblocktower'; if (Test-Path -LiteralPath $ledger) { $paths += $ledger }
        $copy=Join-Path $run 'sbt-k3-evidence\storage-transport'; New-Item -ItemType Directory -Path $copy -Force | Out-Null
        if ($paths -notcontains (Join-Path $run 'sbt-k3-evidence')) { $paths += (Join-Path $run 'sbt-k3-evidence') }
        $region=Join-Path $save 'dimensions\minecraft\overworld\region'; $entity=Join-Path $save 'dimensions\minecraft\overworld\entities'
        $files=@((Join-Path $save 'level.dat'),(Join-Path $region 'r.2.2.mca'),(Join-Path $entity 'r.2.2.mca'))
        # Preserve actual playerdata when the save format exposes it separately; level.dat is always retained.
        foreach($folder in @((Join-Path $save 'playerdata'),(Join-Path $save 'players\data'))){
            if(Test-Path -LiteralPath $folder){$files+=@(Get-ChildItem -LiteralPath $folder -File -Filter '*.dat' | ForEach-Object FullName)}
        }
        $files=@($files | Select-Object -Unique)
        $markers=@(Get-ChildItem -LiteralPath $save -Recurse -File -Filter '*world_identity*.dat' | Where-Object { !($_.Attributes -band [IO.FileAttributes]::ReparsePoint) })
        $files+=@($markers|ForEach-Object FullName)
        foreach($folder in @($region,$entity)){if(Test-Path -LiteralPath $folder){$files+=@(Get-ChildItem -LiteralPath $folder -File -Filter '*.mcc' | Where-Object { $_.Name -match '^c\.(64|65|66)\.(64|65)\.mcc$' } | ForEach-Object FullName)}}
        $hashes=@();$missing=@()
        foreach($file in $files){
            if(!(Test-Path -LiteralPath $file -PathType Leaf)){$missing+=$file;continue}
            $item=Get-Item -LiteralPath $file;if($item.Attributes -band [IO.FileAttributes]::ReparsePoint){throw 'Reparse-point save data refused'}
            $name=if($item.DirectoryName -eq $entity){'entities-'+$item.Name}elseif($item.DirectoryName -match '(playerdata|players[\\/]data)$'){'player-'+$item.Name}else{$item.Name}
            if(Test-Path -LiteralPath (Join-Path $copy $name)){throw ('Duplicate saved evidence filename: '+$name)}
            $target=Join-Path $copy $name;Copy-Item -LiteralPath $file -Destination $target -Force
            $hash=(Get-FileHash -LiteralPath $target -Algorithm SHA256).Hash.ToLowerInvariant()
            if((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLowerInvariant() -ne $hash){throw 'Saved file changed while copying'}
            $hashes+="$hash  $name"
        }
        Set-Content -LiteralPath (Join-Path $copy 'SHA256-SAVED.txt') -Value $hashes -Encoding ASCII
        if($missing.Count -gt 0){throw ('Missing saved files: '+($missing -join ', '))}
        if($markers.Count -ne 1){throw 'Expected one native world identity marker'}
        $savedComplete=$true;$savedError=''
    }
}catch{$savedError=$_.Exception.Message}
$status='INCOMPLETE_OR_FAIL';$reason='No terminal evidence'
try{
    if($env:K3_PROCESS_EXIT -ne '0'){throw 'Launcher setup/build/client returned an error'}
    if($env:K3_BUILD_ONLY -eq '1'){$status='BUILD_ONLY';$reason='No physical test requested'}
    else{
        $expected='PASS_M12_SHARED_CAPACITY_SCOPED'
        $token=[Guid]::Parse((Get-Content -LiteralPath (Join-Path $run 'k3-session.token') -Raw).Trim()).ToString()
        $watchdog=Join-Path $run 'k3-watchdog.log'
        if(Test-Path -LiteralPath $watchdog){throw ('Client watchdog: '+(Get-Content -LiteralPath $watchdog -Raw))}
        $claim=(Get-Content -LiteralPath (Join-Path $run 'k3-session.claimed') -Raw).Trim();$ready=@(Get-Content -LiteralPath (Join-Path $run 'k3-auto-exit.ready'))
        if($claim -ne $token -or $ready.Count -ne 2 -or $ready[0] -ne $token){throw 'Session mismatch'}
        if($ready[1] -ne $expected){throw ('Native terminal: '+$ready[1])}
        $trace=@(Get-Content -LiteralPath (Join-Path $run "sbt-k3-evidence\events-$token.tsv"));$saveRows=@();$playerId=$null;$bodies=@{};$readyPersons=@{};$ranks=@{};$orders=@{};$exited=@{};$landings=@{};$ops=@{};$stepPosts=@();$blockSteps=-1;$waitOp=$null;$waitPost=-1;$waitWrites=-1;$unblocked=$false;$resumed=$false;$phase=0;$complete=0;$stop=0
        foreach($line in $trace){$f=$line.Split("`t",4);if($f.Count -ne 4 -or $f[1] -ne $token){throw 'Malformed trace'};$detail=$f[3]
            switch($f[2]){
                'SAVE' {$saveRows+=$detail}
                'CAPACITY_PLAYER_INITIAL' {if($playerId -or $phase -ne 0 -or $detail -notmatch '^entity=([0-9a-f-]{36});') {throw 'Bad initial player'};$playerId=$Matches[1]}
                'CAPACITY_BODY' {if(!$playerId -or $phase -ne 0 -or $detail -notmatch '^person=([0-9a-f-]{36}); generation=1; entity=([0-9a-f-]{36});'){throw 'Bad original body'};$who=$Matches[1];$body=$Matches[2];if($who -eq $playerId -or $bodies.ContainsKey($who) -or $bodies.ContainsValue($body) -or $body -eq $playerId){throw 'Duplicate or foreign body'};$bodies[$who]=$body}
                'CAPACITY_READY' {if($phase -ne 0 -or $detail -notmatch '^person=([0-9a-f-]{36}); order=(\d+); rank=(\d+); entity=([0-9a-f-]{36});'){throw 'Bad queue evidence'};$who=$Matches[1];$order=[long]$Matches[2];$rank=[int]$Matches[3];$body=$Matches[4];if($readyPersons.ContainsKey($who) -or $orders.ContainsKey($order) -or $ranks.ContainsKey($rank) -or $rank -lt 0 -or $rank -gt 21 -or ($rank -eq 0 -and $who -ne $playerId) -or ($who -eq $playerId -and ($body -ne $playerId -or $rank -ne 0)) -or ($who -ne $playerId -and $bodies[$who] -ne $body)){throw 'Invalid queue identities'};$readyPersons[$who]=$order;$orders[$order]=$who;$ranks[$rank]=$who}
                'CAPACITY_BLOCK' {if($phase -ne 0 -or $blockSteps -ne -1 -or $detail -notmatch 'before=air; stimulus=stone; priorSteps=(\d+)$'){throw 'Bad external obstruction'};$blockSteps=[int]$Matches[1];if($blockSteps -lt 9 -or $blockSteps -ge 21){throw 'Obstruction not on later carrier step'}}
                'CAPACITY_QUEUE' {if($phase -ne 0 -or $bodies.Count -ne 21 -or $readyPersons.Count -ne 22 -or $blockSteps -lt 9){throw 'Missing full original queue'};$phase=1}
                'CAPACITY_DEPARTURE' {if($phase -ne 1){throw 'Bad first departure'};$phase=2}
                'CAPACITY_STEP' {if($phase -ne 2 -or $detail -notmatch '^op=([0-9a-f-]{36}); .*; post=(\d+)$'){throw 'Bad original carrier receipt'};$op=$Matches[1];$post=[long]$Matches[2];if($ops.ContainsKey($op) -or ($stepPosts.Count -gt 0 -and $post -le $stepPosts[-1])){throw 'Duplicate or unordered carrier receipt'};if($ops.Count -eq $blockSteps){if(!$unblocked -or $op -ne $waitOp){throw 'Wrong resumed original'};$resumed=$true};$ops[$op]=$post;$stepPosts+=$post}
                'CAPACITY_WAIT' {if($phase -ne 2 -or $waitOp -or $ops.Count -ne $blockSteps -or $detail -notmatch '^op=([0-9a-f-]{36}); post=(\d+); writes=(\d+); riders=21$'){throw 'Bad blocked preflight'};$waitOp=$Matches[1];$waitPost=[long]$Matches[2];$waitWrites=[long]$Matches[3];if($ops.ContainsKey($waitOp)){throw 'Blocked step already verified'}}
                'CAPACITY_UNBLOCK' {if($phase -ne 2 -or !$waitOp -or $unblocked -or $ops.Count -ne $blockSteps -or $detail -notmatch '^op=([0-9a-f-]{36}); post=(\d+); waitPosts=(\d+); writes=(\d+)$'){throw 'Bad baseline restore'};if($Matches[1] -ne $waitOp -or [long]$Matches[2]-$waitPost -ne [long]$Matches[3] -or [long]$Matches[3] -lt 20 -or [long]$Matches[4] -ne $waitWrites){throw 'Wait/resume mismatch'};$unblocked=$true}
                'CAPACITY_EXIT' {if($phase -ne 2 -or $ops.Count -ne 21 -or !$resumed -or $detail -notmatch '^person=([0-9a-f-]{36}); order=(\d+); cell=(CellKey\[[^\]]+\]); entity=([0-9a-f-]{36});'){throw 'Bad exit evidence'};$who=$Matches[1];$order=[long]$Matches[2];$landing=$Matches[3];$body=$Matches[4];if($exited.ContainsKey($who) -or $landings.ContainsKey($landing) -or $who -eq $ranks[21] -or $readyPersons[$who] -ne $order -or ($who -eq $playerId -and $body -ne $playerId) -or ($who -ne $playerId -and $bodies[$who] -ne $body)){throw 'Wrong exit identity or repeated landing'};$exited[$who]=$order;$landings[$landing]=$who}
                'CAPACITY_RESULT' {if($phase -ne 2 -or $ops.Count -ne 21 -or $exited.Count -ne 21 -or !$exited.ContainsKey($playerId) -or !$resumed -or !$detail.StartsWith('npc=20; player=1; overflow=1; steps=21;') -or !$detail.EndsWith("resumed=$waitOp")){throw 'Bad terminal capacity evidence'};$phase=3}
                'COMPLETE' {if($phase -ne 3 -or $complete -ne 0 -or !$detail.StartsWith($expected+';')){throw 'Bad completion'};$complete=1}
                'STOP' {if($complete -ne 1 -or $stop -ne 0 -or $detail -ne 'journal drained'){throw 'Bad STOP'};$stop=1}
                'STOP_FAILED' {throw 'Journal shutdown failed'}
            }
        }
        if($phase -ne 3 -or $complete -ne 1 -or $stop -ne 1 -or $ranks.Count -ne 22 -or $exited.Count -ne 21 -or $landings.Count -ne 21 -or $stepPosts.Count -ne 21){throw 'Missing native mixed-capacity evidence'}
        if($worlds.Count -ne 1 -or $saveRows.Count -ne 1 -or $saveRows[0] -ne $worlds[0].FullName -or !(Test-Path -LiteralPath $journal -PathType Leaf) -or (Get-Item -LiteralPath $journal).Length -le 0){throw 'Missing or mismatched journal/save'}
        if(!$savedComplete){throw "Saved evidence incomplete: $savedError"}
        $status=$expected;$reason='Scoped STANDARD mixed-capacity integration and preflight obstruction recovery. Independent journal and raw saved-data review required; no full M1.2 acceptance.'
    }
}catch{$reason=$_.Exception.Message}
$summary=Join-Path $root 'k3-export-result.log';Set-Content -LiteralPath $summary -Value @("STATUS=$status","REASON=$reason","SAVED_COMPLETE=$savedComplete","SAVED_ERROR=$savedError","PROCESS_EXIT=$env:K3_PROCESS_EXIT") -Encoding UTF8
$paths=@($paths+$summary|Select-Object -Unique);$dest=Join-Path $root 'K3-evidence.zip'
if(Test-Path -LiteralPath $dest){Move-Item -LiteralPath $dest -Destination (Join-Path $root ('previous-evidence-'+[Guid]::NewGuid().ToString()+'.zip'))}
Compress-Archive -LiteralPath $paths -DestinationPath $dest
Write-Host "Evidence collected: $dest";Write-Host "$status : $reason"
if($status -eq 'INCOMPLETE_OR_FAIL'){exit 1};exit 0
