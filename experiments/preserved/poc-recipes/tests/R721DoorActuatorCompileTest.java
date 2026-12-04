import javax.tools.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

/** Compiles the REAL Minecraft door actuator against strict, minimal Java
 * test doubles and exercises atomic 2x2 writes and rollback. This does not
 * prove compilation against the actual NeoForge classpath on Windows.
 */
public final class R721DoorActuatorCompileTest {
    static int checks;
    static void yes(boolean test,String why){checks++;if(!test)throw new AssertionError(why);}
    static Path write(Path root,String name,String source)throws Exception{
        Path file=root.resolve(name.replace('.','/')+".java");
        Files.createDirectories(file.getParent());Files.writeString(file,source);return file;
    }
    public static void main(String[] args)throws Exception{
        Map<String,String> sources=new LinkedHashMap<>();
        sources.put("net.minecraft.core.BlockPos", """
            package net.minecraft.core;
            public record BlockPos(int x,int y,int z) {
              public int getX(){return x;} public int getY(){return y;} public int getZ(){return z;}
            }
            """);
        sources.put("net.minecraft.core.Direction", "package net.minecraft.core; public enum Direction{SOUTH;}\n");
        sources.put("net.minecraft.world.level.block.state.properties.DoorHingeSide", "package net.minecraft.world.level.block.state.properties; public enum DoorHingeSide{LEFT,RIGHT;}\n");
        sources.put("net.minecraft.world.level.block.state.properties.DoubleBlockHalf", "package net.minecraft.world.level.block.state.properties; public enum DoubleBlockHalf{LOWER,UPPER;}\n");
        sources.put("net.minecraft.world.level.block.state.properties.Property", "package net.minecraft.world.level.block.state.properties; public class Property<T>{}\n");
        sources.put("net.minecraft.world.level.block.state.BlockState", """
            package net.minecraft.world.level.block.state;
            import net.minecraft.world.level.block.Block;
            import net.minecraft.world.level.block.state.properties.Property;
            import java.util.*;
            public class BlockState {
              public final Block block;
              public final Map<Property<?>,Object> props;
              public BlockState(Block b){this(b,Map.of());}
              private BlockState(Block b,Map<Property<?>,Object> p){block=b;props=p;}
              public <T> BlockState setValue(Property<T> key,T value){
                Map<Property<?>,Object> n=new HashMap<>(props);n.put(key,value);
                return new BlockState(block,Map.copyOf(n));
              }
              @SuppressWarnings("unchecked") public <T> T getValue(Property<T> key){return (T)props.get(key);}
              public boolean is(Block type){return block==type;}
              public boolean isAir(){return block.name.equals("air");}
              @Override public boolean equals(Object x){return x instanceof BlockState s&&s.block==block&&s.props.equals(props);}
              @Override public int hashCode(){return Objects.hash(block,props);}
            }
            """);
        sources.put("net.minecraft.world.level.block.Block", """
            package net.minecraft.world.level.block;
            import net.minecraft.world.level.block.state.BlockState;
            public class Block {
              public final String name;
              public Block(String n){name=n;}
              public BlockState defaultBlockState(){return new BlockState(this);}
            }
            """);
        sources.put("net.minecraft.world.level.block.DoorBlock", """
            package net.minecraft.world.level.block;
            import net.minecraft.core.Direction;
            import net.minecraft.world.level.block.state.properties.*;
            public class DoorBlock extends Block {
              public DoorBlock(String name){super(name);}
              public static final Property<Direction> FACING=new Property<>();
              public static final Property<DoorHingeSide> HINGE=new Property<>();
              public static final Property<DoubleBlockHalf> HALF=new Property<>();
              public static final Property<Boolean> OPEN=new Property<>();
            }
            """);
        sources.put("net.minecraft.world.level.block.Blocks", """
            package net.minecraft.world.level.block;
            public class Blocks {
              public static final Block AIR=new Block("air");
              public static final Block IRON_DOOR=new DoorBlock("iron_door");
              public static final Block OAK_DOOR=new DoorBlock("oak_door");
              public static final Block STONE=new Block("stone");
            }
            """);
        sources.put("net.minecraft.world.phys.AABB", "package net.minecraft.world.phys; public record AABB(double x0,double y0,double z0,double x1,double y1,double z1){}\n");
        sources.put("net.minecraft.world.entity.Entity", "package net.minecraft.world.entity; public class Entity{public boolean isAlive(){return true;}}\n");
        sources.put("net.minecraft.server.level.ServerLevel", """
            package net.minecraft.server.level;
            import net.minecraft.core.BlockPos;
            import net.minecraft.world.level.block.Blocks;
            import net.minecraft.world.level.block.state.BlockState;
            import java.util.*;
            public class ServerLevel {
              public Map<BlockPos,BlockState> cells=new HashMap<>();
              public <T> List<T> getEntitiesOfClass(Class<T> type,net.minecraft.world.phys.AABB box,java.util.function.Predicate<? super T> filter){return List.of();}
              public BlockPos failAt;
              public boolean isInWorldBounds(BlockPos p){return true;}
              public boolean hasChunkAt(BlockPos p){return true;}
              public Object getBlockEntity(BlockPos p){return null;}
              public BlockState getBlockState(BlockPos p){return cells.getOrDefault(p,Blocks.AIR.defaultBlockState());}
              public boolean setBlock(BlockPos p,BlockState state,int flags){
                if(p.equals(failAt)||state.equals(getBlockState(p)))return false;
                if(state.isAir())cells.remove(p);else cells.put(p,state);
                // This strict fake models the original bug: immediate vanilla
                // neighbor updates delete the first unpaired half-door.
                if(flags==3&&state.is(Blocks.IRON_DOOR))cells.remove(p);
                return true;
              }
            }
            """);
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        yes(compiler!=null,"JDK needed");
        Path temp=Files.createTempDirectory("r721-real-door-compile-");
        List<Path> input=new ArrayList<>();
        try{
            for(var source:sources.entrySet())input.add(write(temp,source.getKey(),source.getValue()));
            input.add(Path.of("src/main/java/com/simblocktower/minecraft/LiftIronDoorActuator.java"));
            DiagnosticCollector<JavaFileObject> diagnostics=new DiagnosticCollector<>();
            try(StandardJavaFileManager fm=compiler.getStandardFileManager(diagnostics,null,null)){
                var units=fm.getJavaFileObjectsFromPaths(input);
                yes(Boolean.TRUE.equals(compiler.getTask(null,fm,diagnostics,
                    List.of("-proc:none","-d",temp.toString()),null,units).call()),
                    "ACTUAL actuator Java must compile against strict block-state test API: "+diagnostics.getDiagnostics());
            }
            try(URLClassLoader loader=new URLClassLoader(new URL[]{temp.toUri().toURL()},
                                                          R721DoorActuatorCompileTest.class.getClassLoader())){
                Class<?> server=loader.loadClass("net.minecraft.server.level.ServerLevel");
                Object world=server.getConstructor().newInstance();
                Class<?> actuator=loader.loadClass("com.simblocktower.minecraft.LiftIronDoorActuator");
                Method apply=actuator.getMethod("apply",server,int.class,int.class,int.class,boolean.class);
                Method mode=actuator.getMethod("mode",server,int.class,int.class,int.class);
                yes(mode.invoke(null,world,4,60,0).toString().equals("OPEN"),"empty air doorway is open");
                yes(Boolean.TRUE.equals(apply.invoke(null,world,4,60,0,false)),"full iron door pair closes atomically");
                yes(mode.invoke(null,world,4,60,0).toString().equals("CLOSED"),"both iron doors survive the full update");
                yes(Boolean.TRUE.equals(apply.invoke(null,world,4,60,0,false)),"already closed pair must not fail due to unchanged states");
                yes(Boolean.TRUE.equals(apply.invoke(null,world,4,60,0,true)),"paired doors vanish without hinge rotation");
                yes(mode.invoke(null,world,4,60,0).toString().equals("OPEN"),"all four blocks air after opening");
                Class<?> pos=loader.loadClass("net.minecraft.core.BlockPos");
                Object upper=pos.getConstructor(int.class,int.class,int.class).newInstance(7,62,13);
                server.getField("failAt").set(world,upper);
                yes(Boolean.FALSE.equals(apply.invoke(null,world,4,60,0,false)),"one refused upper half fails whole transaction");
                yes(mode.invoke(null,world,4,60,0).toString().equals("OPEN"),"failed door transaction rolls back four blocks");
                server.getField("failAt").set(world,null);
            }
        }finally{
            try(var walk=Files.walk(temp)){
                for(Path f:walk.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(f);
            }
        }
        System.out.println("PASS "+checks+" R7.21 exact iron-door actuator Java compile, paired writes, idempotence and rollback");
    }
}
