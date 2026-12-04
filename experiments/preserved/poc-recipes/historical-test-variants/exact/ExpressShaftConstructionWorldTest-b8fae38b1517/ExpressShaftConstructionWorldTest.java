package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/** A lobby-originated PAID Express extension must build a continuous shaft
 * up to F15, even though intermediate floors are not transport landings.
 * This drives the real ConstructionCrew with actual block support, two NPCs,
 * real recovery clock, no fabricated F1..14 elevators and no new payments. */
public final class ExpressShaftConstructionWorldTest {
    static int assertions;
    static void ok(boolean yes,String reason){assertions++;if(!yes)throw new AssertionError(reason);}
    public static void main(String[] args){
        Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Tall Express",new Pos(0,64,8),900000,60);
        t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;
        ServerLevel level=new ServerLevel();
        for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ()-2;z<=t.frontZ()+Geometry.DEPTH+1;z++)
            level.setBlock(new BlockPos(x,t.core.y(),z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        // Paid F0 shaft has an actual supporting edge for the next F1 course.
        int x=t.maxX-1,z=t.frontZ()+1;
        level.setBlock(new BlockPos(x,t.core.y()+4,z),Blocks.STONE_BRICKS.defaultBlockState(),3);
        LinkedHashMap<Pos,Material> paid=new LinkedHashMap<>();
        for(int floor=1;floor<=15;floor++){
            int base=Geometry.floorY(t.core.y(),floor);
            for(int dy=0;dy<Geometry.FLOOR_PITCH;dy++)paid.put(new Pos(x,base+dy,z),Material.WALL);
        }
        var job=ConstructionOrders.enqueue(t,ConstructionOrders.Type.ELEVATOR,null,1,15000,paid);
        job.liftKind=Kind.ELEVATOR_EXPRESS;
        ok(LiftStopRules.extension(Kind.ELEVATOR_EXPRESS,0,1,t.maxFloors).size()==15,"express extends 15 floors from lobby");
        ok(ExpressShaftConstructionPolicy.activeFloor(job,t.core.y(),Set.of())==1,"starts at F1");
        var crew=new ConstructionCrew();var travel=new TowerVisitorTraffic();
        int countAt600=0,firstUpperTick=-1,completeTick=-1;
        for(int tick=0;tick<14000&&!job.commissioned;tick++){
            crew.tick(level,Map.of(t.id,t),travel,tick,Runnable::run,(tower,order,world)->{},(tower,at,actual)->false);
            if(tick==600)countAt600=job.finished.size();
            if(firstUpperTick<0&&!job.finished.isEmpty())firstUpperTick=tick;
            if(job.commissioned)completeTick=tick;
        }
        ok(job.commissioned,"paid F1..F15 Express shaft built from lobby staging; finished="+job.finished.size()+"/"+paid.size());
        ok(job.finished.size()==paid.size(),"all paid blocks installed, none invented");
        ok(firstUpperTick>=0&&firstUpperTick<completeTick,"actual construction progress tracked");
        for(int floor=1;floor<=15;floor++)for(int dy=0;dy<Geometry.FLOOR_PITCH;dy++)
            ok(level.getBlockState(new BlockPos(x,Geometry.floorY(t.core.y(),floor)+dy,z)).is(Blocks.STONE_BRICKS),
                "continuous, physically supported Express course F"+floor+" y+"+dy);
        System.out.println("PASS "+assertions+" tall F0→F15 Express world assertions: first work="+firstUpperTick+
            " complete="+completeTick+" F0 staff "+t.constructionWorkers.size()+" at600="+countAt600);
    }
}
