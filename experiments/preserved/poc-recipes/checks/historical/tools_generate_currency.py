#!/usr/bin/env python3
"""Deterministic 16x16 Minecraft-style pixel art. Safe to rerun; does not
modify any block textures, legacy money registry IDs or generated audio.
"""
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
import json
root=Path(__file__).parent/'src/main/resources/assets/simblocktower'
(root/'textures/item').mkdir(parents=True,exist_ok=True)
(root/'models/item').mkdir(parents=True,exist_ok=True)
(root/'items').mkdir(parents=True,exist_ok=True)
# GUI icon: bright faceted coin, gold rim, central embossed T.
i=Image.new('RGBA',(32,32),(0,0,0,0)); d=ImageDraw.Draw(i)
d.ellipse([3,3,28,28],fill='#98600d',outline='#ffe387',width=2)
d.ellipse([6,6,25,25],fill='#e9a92b',outline='#c17a16',width=1)
d.ellipse([8,8,22,21],fill='#facc56')
d.line([(9,11),(22,11)],fill='#875313',width=3)
d.line([(15,11),(15,24)],fill='#875313',width=3)
d.line([(10,10),(21,10)],fill='#fff1a9',width=1)
i.save(root/'textures/item/tower_gold_coin_1000.png')
# Denomination 100,000 rendered as a pale green/cream paper banknote.
i=Image.new('RGBA',(64,32),(0,0,0,0));d=ImageDraw.Draw(i)
d.rounded_rectangle([2,4,61,27],radius=3,fill='#d1e3b4',outline='#294d32',width=2)
d.rectangle([5,7,58,24],outline='#69935f',width=1)
d.ellipse([23,7,41,24],fill='#6f9b6b',outline='#285633',width=2)
d.text((27,12),'T',fill='#f0f5d8')
d.text((7,12),'100',fill='#1e4f2d')
d.text((43,12),'K',fill='#1e4f2d')
i.save(root/'textures/item/tower_note_100000.png')
for name,tex in [('tower_coin_1000','tower_gold_coin_1000'),('tower_coin_100000','tower_note_100000')]:
 model=root/'models/item'/f'{name}.json'; model.write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':f'simblocktower:item/{tex}'}},indent=2)+'\n')
 (root/'items'/f'{name}.json').write_text(json.dumps({'model':{'type':'minecraft:model','model':f'simblocktower:item/{name}'}},indent=2)+'\n')
print('Generated two pixel-art money items')
