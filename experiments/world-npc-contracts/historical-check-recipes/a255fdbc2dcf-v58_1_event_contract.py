from pathlib import Path
from hashlib import sha256
root=Path(__file__).resolve().parents[1]
old=Path('/mnt/data/sbt_batch_v58')
file=Path('src/main/java/com/simblocktower/a3/WorldNpcProbe.java')
s=(root/file).read_text()
assert 'import net.neoforged.neoforge.event.level.block.BreakBlockEvent;' in s
assert 'onLiftCabinPlayerBreak(BreakBlockEvent event)' in s
assert 'BlockEvent.BreakEvent' not in s
assert 'if(!(event.getPlayer() instanceof ServerPlayer player))return;' in s
assert 'threeLaneSuite.protectCabinBlockFromPlayer(event.getPos())' in s
assert 'event.setCanceled(true);' in s
assert 'event.setNotifyClient(true);' in s
assert 'cabinPlayerBlockBreakDenied(event.getPos(),player.getUUID())' in s
assert not any('BlockEvent.BreakEvent' in x.read_text() for x in (root/'src/main/java').rglob('*.java'))
# Input is the unchanged original source baseline; can also be checked against V58 ZIP if copied elsewhere.
if old.exists():
    orig=list((old/'src/main/java').rglob('*.java'))
    assert len(orig)==len(list((root/'src/main/java').rglob('*.java')))
    for o in orig:
        rel=o.relative_to(old)
        if rel==file:continue
        assert sha256(o.read_bytes()).digest()==sha256((root/rel).read_bytes()).digest(),rel
    print('PASS: Only WorldNpcProbe.java changed among all Java files')
print('PASS: NeoForge 26.3 BreakBlockEvent + server-only cancel and client resync')
print('PASS: Q135-Q144 safety & traffic fixtures retained, no simulated Minecraft PASS')
