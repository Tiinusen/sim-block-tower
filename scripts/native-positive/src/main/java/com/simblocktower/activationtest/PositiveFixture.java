package com.simblocktower.activationtest;

import com.simblocktower.foundation.InitialMobilityPlan;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.core.Ids.TowerId;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import java.nio.file.*;
import java.util.*;

/** Test-only, disposable save stimulus. No product runtime, authority grant, ticket,
 * body spawn, or post-commission block write. Exact current declaration only. */
final class PositiveFixture {
    static final UUID TOWER=new UUID(2031,1), SERVICE=new UUID(2031,4), NPC=new UUID(2031,5000);
    static final String ARGS=SERVICE+" 40 0 Z_POS 65 70 75 2 1 400";
    static final InitialMobilityPlan PLAN=InitialMobilityPlan.parse(new TowerId(TOWER),ARGS);
    static final Path INPUT=Path.of("sbt-positive-fixture");
    final UUID player,save;
    private PositiveFixture(UUID player,UUID save){this.player=player;this.save=save;}
    static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
    static PositiveFixture read() throws Exception {
        var p=new Properties();try(var in=Files.newBufferedReader(INPUT.resolve("seed.properties"))){p.load(in);}
        var keys=Set.of("scope","player","npc","service","car","from","to","corridor","commission","boundary","button");
        require(p.stringPropertyNames().equals(keys),"fixture property schema");
        require(p.getProperty("scope").equals("TEST_ONLY_SYNTHETIC_CONSTRUCTION")&&p.getProperty("commission").equals(ARGS),"fixture scope");
        require(p.getProperty("npc").equals(NPC.toString())&&p.getProperty("service").equals(SERVICE.toString())&&p.getProperty("car").equals(PLAN.shaft().car().toString()),"fixture entity identity");
        require(p.getProperty("from").equals(PLAN.rooms().getFirst().station().id().toString())&&p.getProperty("to").equals(PLAN.rooms().getLast().station().id().toString())&&p.getProperty("corridor").equals(PLAN.rooms().getLast().corridor().id().toString())&&p.getProperty("button").equals("43,66,12"),"fixture destination identity");
        var boundary=p.getProperty("boundary").split(";",-1);require(boundary.length==4,"fixture boundary");
        return new PositiveFixture(UUID.fromString(p.getProperty("player")),UUID.fromString(boundary[0]));
    }
    private static BlockState state(String value){
        return switch(value){
            case "air"->Blocks.AIR.defaultBlockState();case "stone"->Blocks.STONE_BRICKS.defaultBlockState();
            case "iron"->Blocks.IRON_BLOCK.defaultBlockState();case "glass"->Blocks.GLASS.defaultBlockState();
            default->special(value);
        };
    }
    private static BlockState special(String value){
        if(value.startsWith("lift-call-"))return BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("simblocktower","lift_call_"+value.substring(10))).orElseThrow().defaultBlockState();
        var f=value.split(":",-1);require(f.length==5&&f[0].equals("lift-door")&&f[4].equals("closed"),"unexpected seed palette: "+value);
        require(Set.of("left","right").contains(f[2])&&Set.of("lower","upper").contains(f[3]),"door fixture shape");
        return Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.valueOf(f[1].toUpperCase(Locale.ROOT))).setValue(DoorBlock.HALF,f[3].equals("upper")?DoubleBlockHalf.UPPER:DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE,f[2].equals("left")?DoorHingeSide.LEFT:DoorHingeSide.RIGHT).setValue(DoorBlock.OPEN,false).setValue(DoorBlock.POWERED,false);
    }
    static void install(ServerLevel level) throws Exception {
        var expected=new HashMap<CellKey,String>();for(var section:PLAN.sections())for(var spec:section.specs())require(expected.putIfAbsent(spec.cell(),spec.target())==null,"duplicate expected cell");
        expected.put(new CellKey("minecraft:overworld",50,64,1),"stone");
        var actual=new LinkedHashMap<CellKey,String>();for(String row:Files.readAllLines(INPUT.resolve("cells.tsv"))){var f=row.split("\t",-1);require(f.length==5,"fixture cell row");var key=new CellKey(f[0],Integer.parseInt(f[1]),Integer.parseInt(f[2]),Integer.parseInt(f[3]));require(actual.putIfAbsent(key,f[4])==null,"duplicate fixture cell");}
        require(actual.equals(expected)&&actual.size()==1159,"fixture exact footprint");
        var states=new LinkedHashMap<BlockPos,BlockState>();
        for(var e:actual.entrySet()){var k=e.getKey();var pos=new BlockPos(k.x(),k.y(),k.z());level.getChunk(k.x()>>4,k.z()>>4);require(level.getBlockState(pos).isAir()&&level.getBlockEntity(pos)==null,"fixture site not pristine "+pos);states.put(pos,state(e.getValue()));}
        int flags=Block.UPDATE_CLIENTS|Block.UPDATE_SUPPRESS_DROPS|Block.UPDATE_KNOWN_SHAPE;
        for(var e:states.entrySet())if(!e.getValue().isAir())require(level.setBlock(e.getKey(),e.getValue(),flags),"fixture write refused "+e.getKey());
        for(var e:states.entrySet())require(level.getBlockState(e.getKey()).equals(e.getValue())&&level.getBlockEntity(e.getKey())==null,"fixture readback mismatch "+e.getKey());
    }
}
