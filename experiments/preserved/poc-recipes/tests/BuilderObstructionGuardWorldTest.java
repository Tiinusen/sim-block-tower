package com.simblocktower.minecraft;

import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.ConstructionOrders.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;

/** Actual no-AI villager, actual physical collision and same paid cell ledger. */
public final class BuilderObstructionGuardWorldTest {
    private static int checks;
    private static void ok(boolean x,String what){checks++;if(!x)throw new AssertionError(what);}
    private static Tower tower(){
        Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Builder guard",new Pos(0,64,8),1000,40);
        t.centeredCore=true;t.receptionBuilt=true;t.receptionStyle=1;return t;
    }
    private static ServerLevel level(Tower tower){
        ServerLevel level=new ServerLevel();
        for(int x=tower.minX;x<=tower.maxX;x++)for(int z=tower.frontZ();z<tower.frontZ()+Geometry.DEPTH;z++)
            level.setBlock(new BlockPos(x,64,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
        return level;
    }
    private static Job job(Tower t,int x,int z){
        return ConstructionOrders.enqueue(t,Type.SHELL,null,0,50,
            Map.of(new Pos(x,65,z),Material.WALL,new Pos(x,66,z),Material.WALL));
    }
    private static Villager actor(ServerLevel l,double x,double z){
        Villager v=new Villager(EntityTypes.VILLAGER,l);
        v.setPos(x,65,z);v.setNoAi(true);l.addFreshEntity(v);return v;
    }
    static void stalledInsideFutureBlock(){
        Tower t=tower();ServerLevel l=level(t);Job job=job(t,0,t.frontZ()+8);
        Villager v=actor(l,.54,t.frontZ()+8.48);
        BuilderWorksiteGuard guard=new BuilderWorksiteGuard();TowerVisitorTraffic traffic=new TowerVisitorTraffic();
        int[] releases={0};
        for(int tick=0;tick<60;tick++){
            l.gameTime=tick;
            ok(!guard.update(l,t,job,v,tick,traffic,()->releases[0]++),"do not displace during initial three seconds");
        }
        l.gameTime=60;
        ok(guard.update(l,t,job,v,60,traffic,()->releases[0]++),"proactive obstruction rescue at three seconds");
        // Real floor is clear. The worker must be allowed to WALK through
        // nearby unfinished blueprint tiles, not be teleported immediately.
        ok(v.teleports==0,"walkable escape begins as actual movement, not teleport");
        for(int tick=61;tick<=160;tick++){
            l.gameTime=tick;
            guard.update(l,t,job,v,tick,traffic,()->releases[0]++);
            if(WorksiteObstructionPolicy.escapeDisplacement(0,t.frontZ()+8,
                v.blockPosition().getX(),v.blockPosition().getZ()))break;
        }
        ok(WorksiteObstructionPolicy.escapeDisplacement(0,t.frontZ()+8,
            v.blockPosition().getX(),v.blockPosition().getZ()),"full two-to-five block cardinal escape");
        ok(v.teleports==0,"clear, walkable worksite escape finishes without forced teleport");
        ok(!WorksiteObstructionPolicy.near(WorksiteObstructionPolicy.unfinishedSolidCells(job),
            v.getX(),v.getY(),v.getZ()),"escaping builder is clear of ALL remaining solid cells");
        ok(job.finished.isEmpty(),"guard never marks a paid block finished");
        ok(l.getBlockState(new BlockPos(0,65,t.frontZ()+8)).isAir(),"guard never places a solid");
        ok(releases[0]>=1,"old work target must be released on escape");
    }
    static void movingWorkerNeverNudged(){
        Tower t=tower();ServerLevel l=level(t);Job job=job(t,0,t.frontZ()+8);
        Villager v=actor(l,.5,t.frontZ()+8.5);BuilderWorksiteGuard guard=new BuilderWorksiteGuard();
        for(int tick=0;tick<100;tick++){
            // Genuine locomotion: 0.56 m every three ticks, not shaking.
            v.setPos(.5+(tick%3)*.30,65,t.frontZ()+8.5);
            ok(!guard.update(l,t,job,v,tick,new TowerVisitorTraffic(),()->{}),
                "active Builder movement never triggers stationary-actor rescue");
        }
        ok(v.teleports==0,"real movement must not teleport Builders");
    }
    static void standingOnFutureShaftHatch(){
        Tower t=tower();ServerLevel l=level(t);
        int z=t.frontZ()+8;
        Job job=new Job(UUID.randomUUID(),Type.ELEVATOR,null,0,75,List.of(
            new Cell(new Pos(0,64,z),Material.AIR,Phase.ROOM_FINISH)));
        Villager v=actor(l,.5,z+.5);
        BuilderWorksiteGuard guard=new BuilderWorksiteGuard();TowerVisitorTraffic traffic=new TowerVisitorTraffic();
        for(int tick=0;tick<60;tick++)
            ok(!guard.update(l,t,job,v,tick,traffic,()->{}),"cap remains during 3s observation");
        ok(guard.update(l,t,job,v,60,traffic,()->{}),"builder standing on PAID hatch removal must evacuate");
        for(int tick=61;tick<=160;tick++){
            l.gameTime=tick;
            guard.update(l,t,job,v,tick,traffic,()->{});
            if(!WorksiteObstructionPolicy.overFutureHole(WorksiteObstructionPolicy.unfinishedRemovals(job),
                v.getX(),v.getY(),v.getZ()))break;
        }
        ok(!WorksiteObstructionPolicy.overFutureHole(WorksiteObstructionPolicy.unfinishedRemovals(job),
            v.getX(),v.getY(),v.getZ()),"worker no longer stands on future shaft hole");
        ok(l.getBlockState(new BlockPos(0,64,z)).is(Blocks.SMOOTH_STONE),
            "safety pass does not prematurely excavate load-bearing floor");
        ok(job.finished.isEmpty(),"hatch still belongs to same paid order");
    }
    static void trappedActorTeleportsWhenCorridorRouteCannotLeave(){
        Tower t=tower();ServerLevel l=level(t);int z=t.frontZ()+8;
        Job job=job(t,0,z);
        // A head-high physical ring blocks ALL one-block first steps.
        // The two-block-away destinations themselves remain safe and clear.
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})
            for(int y=65;y<=66;y++)
                l.setBlock(new BlockPos(d[0],y,z+d[1]),Blocks.STONE_BRICKS.defaultBlockState(),3);
        Villager v=actor(l,.5,z+.5);
        BuilderWorksiteGuard guard=new BuilderWorksiteGuard();TowerVisitorTraffic traffic=new TowerVisitorTraffic();
        for(int tick=0;tick<60;tick++)
            ok(!guard.update(l,t,job,v,tick,traffic,()->{}),"do not prematurely teleport trapped actor");
        ok(guard.update(l,t,job,v,60,traffic,()->{}),"physically isolated paid worksite is recovered");
        ok(v.teleports==1,"unwalkable route gives immediate safe teleport, no 60s wait");
        ok(WorksiteObstructionPolicy.escapeDisplacement(0,z,
            v.blockPosition().getX(),v.blockPosition().getZ()),"teleport reaches a valid full-block escape");
        ok(job.finished.isEmpty(),"the paid construction still has unfinished work");
    }
    /** Another team's paid wall must evict even a Builder with a different
     * own job, or a returning Builder whose own order has completed. */
    static void crossCrewAndFinishedCrew(){
        for(boolean returning:new boolean[]{false,true}){
            Tower t=tower();ServerLevel l=level(t);int z=t.frontZ()+8;
            Job wall=job(t,0,z);
            Job own=returning?null:job(t,4,z);
            Villager v=actor(l,.5,z+.5);
            BuilderWorksiteGuard guard=new BuilderWorksiteGuard();
            TowerVisitorTraffic traffic=new TowerVisitorTraffic();
            List<Job> hazards=List.of(wall);
            for(int tick=0;tick<60;tick++){
                l.gameTime=tick;
                ok(!guard.update(l,t,own,hazards,v,tick,traffic,()->{}),
                    "foreign crew is observed before moving");
            }
            ok(guard.update(l,t,own,hazards,v,60,traffic,()->{}),
                returning?"returning Builder must clear other crew's wall":"active Builder must clear foreign crew's wall");
            for(int tick=61;tick<=180;tick++){
                l.gameTime=tick;
                guard.update(l,t,own,hazards,v,tick,traffic,()->{});
                if(!WorksiteObstructionPolicy.near(WorksiteObstructionPolicy.unfinishedSolidCells(wall),
                    v.getX(),v.getY(),v.getZ()))break;
            }
            ok(!WorksiteObstructionPolicy.near(WorksiteObstructionPolicy.unfinishedSolidCells(wall),
                v.getX(),v.getY(),v.getZ()),"foreign paid worksite becomes physically clear");
            ok(wall.finished.isEmpty(),"rescue cannot fake another crew's progress");
        }
    }
    static void noSafeLandingFailsClosed(){
        Tower t=tower();ServerLevel l=level(t);Job job=job(t,0,t.frontZ()+8);
        for(int x=t.minX;x<=t.maxX;x++)for(int z=t.frontZ();z<t.frontZ()+Geometry.DEPTH;z++)
            if(x!=0||z!=t.frontZ()+8)for(int y=65;y<=69;y++)
                l.setBlock(new BlockPos(x,y,z),Blocks.STONE_BRICKS.defaultBlockState(),3);
        Villager v=actor(l,.5,t.frontZ()+8.5);BuilderWorksiteGuard guard=new BuilderWorksiteGuard();
        for(int tick=0;tick<72;tick++)guard.update(l,t,job,v,tick,new TowerVisitorTraffic(),()->{});
        ok(v.teleports==0,"never teleport a Builder into stone or unsupported air");
        ok(job.finished.isEmpty(),"paid block waits safely, never faked complete");
    }
    public static void main(String[] args){
        stalledInsideFutureBlock();standingOnFutureShaftHatch();movingWorkerNeverNudged();
        trappedActorTeleportsWhenCorridorRouteCannotLeave();crossCrewAndFinishedCrew();
        noSafeLandingFailsClosed();
        System.out.println("PASS "+checks+" proactive Builder obstruction / NPC collision world checks");
    }
}
