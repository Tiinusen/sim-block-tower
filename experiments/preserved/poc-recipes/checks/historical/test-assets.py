#!/usr/bin/env python3
"""Fast standalone resources / registry contract audit; no Gradle required.
No image generation, no need to inspect historical alpha saves.
"""
from pathlib import Path
from collections import defaultdict
import json, sys
root=Path(__file__).resolve().parents[1]
a=root/'src/main/resources/assets/simblocktower'
data=root/'src/main/resources/data/simblocktower'
registered=('reception_bell','reception_phone','reception_monitor','reception_printer')
valid=set(); problems=[]
for p in root.joinpath('src/main/resources').rglob('*.json'):
 try: json.loads(p.read_text())
 except Exception as ex: problems.append(f'INVALID JSON {p}: {ex}')
 else: valid.add(p)
for name in registered:
 for x in (a/'models/block'/f'{name}.json',a/'models/item'/f'{name}.json',
           a/'items'/f'{name}.json',a/'blockstates'/f'{name}.json',
           data/'loot_table/blocks'/f'{name}.json'):
  if x not in valid:problems.append('Missing prop asset '+str(x))
 for key in ('sv_se','en_us'):
  f=a/'lang'/f'{key}.json'
  if f not in valid or f'block.simblocktower.{name}' not in json.loads(f.read_text()):
   problems.append(f'Untranslated {name}: {key}')
 model=json.loads((a/'models/block'/f'{name}.json').read_text());
 for ref in model.get('textures',{}).values():
  if ref.startswith('simblocktower:block/'):
   texture=a/'textures/block'/f'{ref.split("/")[-1]}.png'
   if not texture.is_file():problems.append(f'Missing texture {ref}')
 if not model.get('elements'):problems.append(f'Empty geometry for {name}')
 if not (1<=len(model['elements'])<=20):problems.append(f'Too many model elements {name}')
 for e in model['elements']:
  if not all(0<=x<=16 for x in e['from']+e['to']):
   problems.append(f'Model extends beyond one block cell: {name}')
for old in ('tower_coin','tower_coin_10','tower_coin_100','tower_coin_10000','tower_coin_1000000'):
 for where in ('items','models/item'):
  if (a/where/f'{old}.json').exists():problems.append(f'Obsolete denomination remains: {where}/{old}')
oldjava=root/'src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java'
src=oldjava.read_text()
for old in ('COIN','COIN_10','COIN_100','COIN_10000','COIN_1000000'):
 if f'public static final DeferredItem<Item> {old}=' in src:problems.append(f'Obsolete item registered: {old}')
for good in ('tower_coin_1000','tower_coin_100000'):
 for x in (a/'items'/f'{good}.json',a/'models/item'/f'{good}.json'):
  if x not in valid:problems.append('Missing approved denomination '+str(x))
for soundname, config in json.loads((a/'sounds.json').read_text()).items():
 for sound in config.get('sounds',[]):
  if isinstance(sound,str):sound={'name':sound}
  name=sound['name'].removeprefix('simblocktower:');f=a/'sounds'/f'{name}.ogg'
  if not f.exists():problems.append(f'Missing OGG {f}')
  elif f.read_bytes()[:4]!=b'OggS':problems.append(f'Invalid OGG magic: {f}')
if problems:
 print(*problems,sep='\n');sys.exit(1)
print('PASS resources: JSON, approved two denominations, 4 compact prop models, sound, translations, loot')
