from pathlib import Path
import sys
root=Path(sys.argv[1])
D={
'net.minecraft.core.BlockPos':'public record BlockPos(int x,int y,int z){public int getX(){return x;}public int getY(){return y;}public int getZ(){return z;}}',
'net.minecraft.network.chat.Component':'public class Component {public static Component literal(String s){return null;}}',
'net.minecraft.server.MinecraftServer':'''public class MinecraftServer {public boolean isSingleplayer(){return true;}public net.minecraft.server.level.ServerLevel overworld(){return null;}public java.nio.file.Path getWorldPath(net.minecraft.world.level.storage.LevelResource r){return null;} public PlayerList getPlayerList(){return null;}public static class PlayerList{public java.util.List<net.minecraft.server.level.ServerPlayer> getPlayers(){return null;}}}''',
'net.minecraft.server.level.ServerLevel':'''public class ServerLevel {public Cache getChunkSource(){return null;}public int getMinY(){return 0;}public boolean isPositionEntityTicking(net.minecraft.core.BlockPos p){return true;}public boolean hasChunkAt(net.minecraft.core.BlockPos p){return true;}public boolean isInWorldBounds(net.minecraft.core.BlockPos p){return true;}public <T extends net.minecraft.world.entity.LivingEntity> java.util.List<T> getEntitiesOfClass(Class<T> c,net.minecraft.world.phys.AABB a,java.util.function.Predicate<? super T> p){return null;}public boolean setBlock(net.minecraft.core.BlockPos p,net.minecraft.world.level.block.state.BlockState b,int flags){return true;}public net.minecraft.world.level.block.state.BlockState getBlockState(net.minecraft.core.BlockPos p){return null;} public int getHeight(net.minecraft.world.level.levelgen.Heightmap.Types t,int x,int z){return 0;}public boolean addFreshEntity(net.minecraft.world.entity.LivingEntity e){return true;}public static class Cache {public Object getGenerator(){return null;}public net.minecraft.world.level.chunk.LevelChunk getChunkNow(int x,int z){return null;}}}''',
'net.minecraft.server.level.ServerPlayer':'''public class ServerPlayer extends net.minecraft.world.entity.LivingEntity {public boolean isCreative(){return true;}public ServerLevel level(){return null;}public void teleportTo(double x,double y,double z){} public void sendSystemMessage(net.minecraft.network.chat.Component c){} }''',
'net.minecraft.world.entity.LivingEntity':'public class LivingEntity {public double getY(){return 0;}}',
'net.minecraft.world.entity.EntityTypes':'public class EntityTypes {public static final Object VILLAGER=null;}',
'net.minecraft.world.entity.npc.villager.Villager':'''public class Villager extends net.minecraft.world.entity.LivingEntity {public Villager(Object t,net.minecraft.server.level.ServerLevel l){}public void setNoAi(boolean b){}public void setPersistenceRequired(){}public void setPos(double x,double y,double z){} }''',
'net.minecraft.world.level.block.Blocks':'''public class Blocks {public static final Block AIR=new Block(),STONE_BRICKS=new Block(),IRON_BLOCK=new Block(),GLASS=new Block(),OBSIDIAN=new Block();public static class Block {public net.minecraft.world.level.block.state.BlockState defaultBlockState(){return null;}}}''',
'net.minecraft.world.level.block.state.BlockState':'public class BlockState {public boolean hasBlockEntity(){return false;} public boolean is(net.minecraft.world.level.block.Blocks.Block b){return true;}}',
'net.minecraft.world.level.chunk.LevelChunk':'''public class LevelChunk {public net.minecraft.world.level.block.state.BlockState getBlockState(net.minecraft.core.BlockPos p){return null;}public net.minecraft.world.level.ChunkPos getPos(){return null;}}''',
'net.minecraft.world.level.ChunkPos':'public record ChunkPos(int x,int z){}',
'net.minecraft.world.level.storage.LevelResource':'public class LevelResource {public static final LevelResource ROOT=new LevelResource();}',
'net.minecraft.world.level.levelgen.Heightmap':'public class Heightmap {public enum Types {MOTION_BLOCKING_NO_LEAVES}}',
'net.minecraft.world.phys.AABB':'public class AABB {public AABB(double a,double b,double c,double d,double e,double f){}}',
'net.neoforged.bus.api.IEventBus':'public interface IEventBus {}',
'net.neoforged.bus.api.SubscribeEvent':'public @interface SubscribeEvent {}',
'net.neoforged.fml.ModContainer':'public class ModContainer {}',
'net.neoforged.fml.common.Mod':'public @interface Mod {String value();}',
'net.neoforged.neoforge.common.NeoForge':'public class NeoForge {public static final Bus EVENT_BUS=new Bus();public static class Bus {public void register(Object o){}}}',
'net.neoforged.neoforge.event.level.ChunkEvent':'public class ChunkEvent {public Object getLevel(){return null;}public net.minecraft.world.level.chunk.LevelChunk getChunk(){return null;}public static class Load extends ChunkEvent{}public static class Unload extends ChunkEvent{}}',
'net.neoforged.neoforge.event.server.ServerStartedEvent':'public class ServerStartedEvent {public net.minecraft.server.MinecraftServer getServer(){return null;}}',
'net.neoforged.neoforge.event.server.ServerStoppingEvent':'public class ServerStoppingEvent {public net.minecraft.server.MinecraftServer getServer(){return null;}}',
'net.neoforged.neoforge.event.tick.ServerTickEvent':'public class ServerTickEvent {public static class Post {public net.minecraft.server.MinecraftServer getServer(){return null;}}}',
}
for k,v in D.items():
 p=root/(k.replace('.','/')+'.java');p.parent.mkdir(parents=True,exist_ok=True);p.write_text('package '+k.rsplit('.',1)[0]+';\n'+v+'\n')
