from pathlib import Path
root=Path(__file__).resolve().parents[1]
java=root/'src/main/java/com/simblocktower/a3/A3ThreeLaneShaftSuite.java'
s=java.read_text(encoding='utf8')
assert 'other.entityTags().contains(entityTag)' in s
assert 'actor.entityTags().contains(entityTag)' in s
assert not any('getTags(' in p.read_text(encoding='utf8') for p in (root/'src/main/java').rglob('*.java'))
assert 'A3_G2_SOFT_OWNED_NPC_V64' in s and '!maySoftOverlapOwnedNpc(t,e)' in s
assert 'profile.gameplayCapacity' in s and 'v.move(MoverType.SELF,delta)' in s
print('PASS: v64.1 tag API, unchanged soft NPC policy, active src has no getTags()')
print('NOT_RUN: Minecraft/NeoForge compilation and physical suite')
