import com.simblocktower.core.*;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.TransitSystem.*;
import com.simblocktower.minecraft.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.network.chat.Component;
import java.nio.file.*;
import java.util.*;

/** R7.44: crossing a server restart must preserve a visitor's UUID, destination,
 * NoAI ownership and eventual physical route without teleporting on reload. */
public class VisitorReloadTest {
    static int checks;
    static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    static void moveToExit(Tower t,ServerLevel l,TowerVisitorTraffic traffic,int ticks){
        for(int k=1;k<=ticks&&traffic.size()>0;k++){
            traffic.reconcileLoaded(l,Map.of(t.id,t),k);
            traffic.tick(l,Map.of(t.id,t),Map.of(),k);
        }
    }
    static void journalAndLegacy()throws Exception{
        Tower t=TowerVisitorTrafficTest.t();ServerLevel l=new ServerLevel();
        TowerVisitorTrafficTest.fill(l,t,0);TowerVisitorTrafficTest.fill(l,t,1);TowerVisitorTrafficTest.lobby(l,t);
        TowerVisitorTrafficTest.stair(l,t,0,-6,Type.STAIR,Direction.BOTH);
        TowerVisitorTraffic original=new TowerVisitorTraffic();original.setEvacuation(t,true);
        Villager existing=TowerVisitorTrafficTest.spawn(l,t,1,-4);
        // The new flight occupies glass-side z15. Test starts on the
        // through-lane z14, not in the middle of its top stair block.
        existing.setPos(existing.getX(),existing.getY(),t.frontZ()+14.5);
        original.add(t,existing,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,t.core.x()));
        var snapshot=original.snapshot();ok(snapshot.travellers().size()==1,"exact visitor snapshot");
        Path path=Files.createTempDirectory("visitor-saved-world").resolve("visitors.dat");
        VisitorJournal.save(path,snapshot);original.shutdownForReload();
        ok(existing.isNoAi()&&existing.entityTags().contains("sbt.visitor.v1"),"shutdown must not release AI or identity");
        TowerVisitorTraffic restored=new TowerVisitorTraffic();restored.setEvacuation(t,true);
        restored.loadSnapshot(VisitorJournal.load(path),Map.of(t.id,t));
        ok(restored.size()==1&&restored.managedIds().contains(existing.getUUID()),"same UUID after load");
        moveToExit(t,l,restored,3000);
        ok(restored.size()==0&&!existing.isAlive()&&restored.status(t).contains("exited=1"),"saved visitor walks to exit");
        ok(existing.teleports==1&&existing.moves>10,"reload did not teleport visitor");
        Villager zombie=TowerVisitorTrafficTest.spawn(l,t,1,5);
        zombie.setCustomName(Component.literal("Visitor → Exit"));zombie.setNoAi(false);
        TowerVisitorTraffic old=new TowerVisitorTraffic();old.setEvacuation(t,true);
        old.reconcileLoaded(l,Map.of(t.id,t),1);
        ok(old.managedIds().contains(zombie.getUUID())&&zombie.isNoAi(),"R7.43 orphan recovered without journal");
        moveToExit(t,l,old,3000);
        ok(!zombie.isAlive()&&old.status(t).contains("exited=1"),"legacy orphan evacuated");
    }
    static void unloadedAndUnreachable(){
        Tower t=TowerVisitorTrafficTest.t();ServerLevel l=new ServerLevel();
        TowerVisitorTrafficTest.fill(l,t,0);TowerVisitorTrafficTest.fill(l,t,1);TowerVisitorTrafficTest.lobby(l,t);
        Villager npc=TowerVisitorTrafficTest.spawn(l,t,1,2);
        TowerVisitorTraffic tr=new TowerVisitorTraffic();tr.setEvacuation(t,true);
        tr.add(t,npc,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,t.core.x()));
        var snap=tr.snapshot();tr.shutdownForReload();
        TowerVisitorTraffic again=new TowerVisitorTraffic();again.loadSnapshot(snap,Map.of(t.id,t));again.setEvacuation(t,true);
        l.entities.remove(npc.getUUID());
        for(int i=1;i<15;i++){again.reconcileLoaded(l,Map.of(t.id,t),i);again.tick(l,Map.of(t.id,t),Map.of(),i);}
        ok(again.size()==1,"unloaded visitor journal remains registered");
        l.entities.put(npc.getUUID(),npc);
        for(int i=15;i<500;i++){again.reconcileLoaded(l,Map.of(t.id,t),i);again.tick(l,Map.of(t.id,t),Map.of(),i);}
        ok(npc.isAlive()&&npc.isNoAi()&&again.size()==1,"no reachable route: controlled waiting, not zombie AI");
        TowerVisitorTrafficTest.stair(l,t,0,-6,Type.STAIR,Direction.BOTH);
        for(int i=500;i<4000&&npc.isAlive();i++){again.reconcileLoaded(l,Map.of(t.id,t),i);again.tick(l,Map.of(t.id,t),Map.of(),i);}
        ok(!npc.isAlive()&&again.size()==0,"new transport makes saved traveller exit");
    }
    static void cabinRiderResume(){
        Tower t=TowerVisitorTrafficTest.t();ServerLevel l=new ServerLevel();
        for(int f=0;f<=1;f++)TowerVisitorTrafficTest.fill(l,t,f);TowerVisitorTrafficTest.lobby(l,t);
        var fleet=TowerVisitorTrafficTest.shaft(l,t,com.simblocktower.core.RoomTemplate.Kind.ELEVATOR_STANDARD,10,List.of(0,1),1);
        var fleets=Map.of(fleet.shaftId,fleet);
        TowerVisitorTraffic controller=new TowerVisitorTraffic();controller.setEvacuation(t,true);fleet.setEvacuationMode(true);
        Villager rider=TowerVisitorTrafficTest.spawn(l,t,1,12);
        controller.add(t,rider,TowerVisitorTraffic.Role.PUBLIC,true,new Node(0,0));
        long now=0;boolean engaged=false;
        for(;now<2000&&!engaged;now++){
            fleet.tick(l.getServer());controller.tick(l,Map.of(t.id,t),fleets,now);
            engaged=fleet.controls(rider.getUUID());
        }
        ok(engaged,"rider boarded or reserved at physical fleet");
        var checkpoint=controller.snapshot();controller.shutdownForReload();
        TowerVisitorTraffic resumed=new TowerVisitorTraffic();resumed.setEvacuation(t,true);resumed.loadSnapshot(checkpoint,Map.of(t.id,t));
        boolean heldWhileFleetOwned=false;
        for(int i=0;i<6000&&resumed.size()>0;i++){
            fleet.tick(l.getServer());resumed.reconcileLoaded(l,Map.of(t.id,t),now+i);
            if(fleet.controls(rider.getUUID())||fleet.savedPassenger(rider.getUUID()))heldWhileFleetOwned=true;
            resumed.tick(l,Map.of(t.id,t),fleets,now+i);
        }
        ok(heldWhileFleetOwned,"restored traveller held while fleet retains ownership");
        ok(!rider.isAlive()&&resumed.status(t).contains("exited=1"),"fleet rider completes after controller restart");
    }
    static void stairMidResume(){
        Tower t=TowerVisitorTrafficTest.t();ServerLevel l=new ServerLevel();
        TowerVisitorTrafficTest.fill(l,t,0);TowerVisitorTrafficTest.fill(l,t,1);
        TowerVisitorTrafficTest.lobby(l,t);
        TowerVisitorTrafficTest.stair(l,t,0,-6,Type.STAIR,Direction.BOTH);
        Villager actor=TowerVisitorTrafficTest.spawn(l,t,0,-6);
        TowerVisitorTraffic before=new TowerVisitorTraffic();before.add(t,actor,TowerVisitorTraffic.Role.PUBLIC,false,new Node(1,-6));
        boolean onStair=false;long tick=0;
        for(;tick<1200;tick++){
            before.tick(l,Map.of(t.id,t),Map.of(),tick);
            if(actor.getY()>66&&actor.getY()<69.8&&actor.isNoGravity()){onStair=true;break;}
        }
        ok(onStair,"visitor reached real stair treads before save");
        var snap=before.snapshot();ok(snap.travellers().getFirst().stair()!=null,"active stair checkpointed");
        before.shutdownForReload();
        TowerVisitorTraffic after=new TowerVisitorTraffic();after.loadSnapshot(snap,Map.of(t.id,t));
        ok(after.snapshot().travellers().getFirst().stair()!=null,"repeated save before chunk loading retains stair ownership");
        double previousY=actor.getY();boolean moved=false;
        for(int i=0;i<2500&&actor.isAlive();i++){
            after.reconcileLoaded(l,Map.of(t.id,t),tick+i);
            after.tick(l,Map.of(t.id,t),Map.of(),tick+i);
            if(actor.isAlive()){ok(Math.abs(actor.getY()-previousY)<.6,"no teleport while resuming stair");
                moved|=Math.abs(actor.getY()-previousY)>0;previousY=actor.getY();}
        }
        ok(moved&&!actor.isAlive(),"stair traveller resumed actual steps and completed route");
        ok(actor.teleports==1,"stair reload never teleports");
    }
    public static void main(String[] args)throws Exception{
        journalAndLegacy();unloadedAndUnreachable();cabinRiderResume();stairMidResume();
        System.out.println("PASS "+checks+" visitor reload assertions: old and new saves, unloaded entities, reroute, cabin ownership");
    }
}
