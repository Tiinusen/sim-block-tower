"""Local signature mocks only. These declarations are NOT extracted NeoForge API evidence."""
from pathlib import Path
import sys
r=Path(sys.argv[1])
p=r/'net/minecraft/server/level/ServerLevel.java';p.write_text(p.read_text().replace('public int getMinY()', 'public long getDayTime(){return 0;} public int getMinY()'))
p=r/'net/minecraft/world/level/block/Blocks.java';p.write_text(p.read_text().replace('OBSIDIAN=new Block();','OBSIDIAN=new Block(),OAK_DOOR=new Block(),SAND=new Block();'))
p=r/'net/minecraft/world/level/block/state/BlockState.java';p.write_text(p.read_text().replace('public boolean hasBlockEntity()', 'public <T> BlockState setValue(Object property,T value){return this;}public boolean hasBlockEntity()'))
for name,source in [('net.minecraft.core.Direction','public enum Direction { WEST }'),('net.minecraft.world.level.block.DoorBlock','public class DoorBlock {public static final Object FACING=null,HALF=null,OPEN=null;}'),('net.minecraft.world.level.block.state.properties.DoubleBlockHalf','public enum DoubleBlockHalf { LOWER,UPPER }')]:
 p=r/(name.replace('.','/')+'.java');p.parent.mkdir(parents=True,exist_ok=True);p.write_text('package '+name.rsplit('.',1)[0]+'; '+source+'\n')
