import com.simblocktower.core.*;
import java.util.*;
import java.nio.file.*;

/** 0.7.24: full REAL cabin model, 2x2 clear interior, 3 standing layers,
 * both fore/aft glass boundaries and per-cell one-block transitions.
 * Also exercises 2 villagers ahead of a player with a 2-seat cabin.
 * This does NOT claim NeoForge compilation or Minecraft entity physics.
 */
public final class R724MovingGlassAndBoardingTest {
    private static long checks;
    private static void ok(boolean b,String reason){checks++;if(!b)throw new AssertionError(reason);}
    record WorldCell(int x,int y,int z) {}
    static Map<WorldCell,PhysicalCabinEnvelope.Part> at(GridLiftCabin.Pose p){
        LinkedHashMap<WorldCell,PhysicalCabinEnvelope.Part> out=new LinkedHashMap<>();
        for(var e:PhysicalCabinEnvelope.shape(p.zOffset()).entrySet()){
            var c=e.getKey();
            out.put(new WorldCell(c.dx(),p.y()+c.dy(),GridLiftCabin.TRAVEL_Z+p.zOffset()+c.dz()),e.getValue());
        }
        return out;
    }
    static final class World implements GridLiftCabin.WorldPort {
        final Map<WorldCell,PhysicalCabinEnvelope.Part> blocks=new HashMap<>();
        final Map<WorldCell,String> immobile=new HashMap<>();
        boolean doorOpen;
        boolean holdDoor;
        int steps,converted,openings;
        World(){
            blocks.putAll(at(new GridLiftCabin.Pose(0,GridLiftCabin.DOCK_OFFSET)));
            for(int x=0;x<4;x++)for(int y=1;y<=3;y++)
                immobile.put(new WorldCell(x,y,0),"fixed rear glass");
            for(int x=1;x<=2;x++)for(int y=1;y<=2;y++)
                immobile.put(new WorldCell(x,y,GridLiftCabin.TRAVEL_Z+GridLiftCabin.DOCK_OFFSET+GridLiftCabin.DEPTH),"iron door");
        }
        @Override public boolean doorwayClear(int floor){return !holdDoor;}
        @Override public boolean doors(int floor,boolean open){doorOpen=open;if(open)openings++;return true;}
        @Override public boolean step(GridLiftCabin.Pose from,GridLiftCabin.Pose to,Set<UUID> riders){
            ok(Math.abs(from.y()-to.y())+Math.abs(from.zOffset()-to.zOffset())==1,"no teleport step");
            Map<WorldCell,PhysicalCabinEnvelope.Part> a=at(from),b=at(to);
            ok(blocks.equals(a),"previous actual block cabin must match motor state");
            for(var e:b.entrySet()){
                ok(!immobile.containsKey(e.getKey()),"never overwrite fixed door or rear glass");
                ok(!blocks.containsKey(e.getKey())||a.containsKey(e.getKey()),"no foreign blocks");
            }
            for(var e:b.entrySet())if(a.containsKey(e.getKey())&&a.get(e.getKey())!=e.getValue())converted++;
            blocks.clear();blocks.putAll(b);
            ok(blocks.equals(b),"all cabin parts moved atomically, no parts missing");
            steps++;return true;
        }
    }
    public static void main(String[] args)throws Exception{
        ok(GridLiftCabin.ROOF_DY==4&&Geometry.FLOOR_PITCH==5,"Y0 deck Y4 roof 3 free Y cells");
        ok(PhysicalCabinEnvelope.interior(1,1,0)&&PhysicalCabinEnvelope.interior(2,3,1),"usable 2x2 center");
        ok(!PhysicalCabinEnvelope.interior(0,1,0)&&!PhysicalCabinEnvelope.interior(3,2,1),"moving X side glass encloses cabin");
        for(int offset=0;offset<=GridLiftCabin.DOCK_OFFSET;offset++){
            Map<PhysicalCabinEnvelope.Cell,PhysicalCabinEnvelope.Part> shape=PhysicalCabinEnvelope.shape(offset);
            long floors=shape.values().stream().filter(p->p==PhysicalCabinEnvelope.Part.FLOOR).count();
            long roofs=shape.values().stream().filter(p->p==PhysicalCabinEnvelope.Part.ROOF).count();
            long glasses=shape.values().stream().filter(p->p==PhysicalCabinEnvelope.Part.GLASS).count();
            ok(floors==8&&roofs==8,"always 4x2 deck and roof");
            ok(glasses==(offset==0||offset==GridLiftCabin.DOCK_OFFSET?18:24),"side glass plus exactly appropriate fore/aft glass");
            for(int dy=1;dy<=3;dy++)for(int dx=1;dx<=2;dx++)for(int dz=0;dz<=1;dz++)
                ok(!shape.containsKey(new PhysicalCabinEnvelope.Cell(dx,dy,dz)),"three standing-air levels in cabin");
            for(int dy=1;dy<=3;dy++)for(int dx=1;dx<=2;dx++){
                ok(shape.containsKey(new PhysicalCabinEnvelope.Cell(dx,dy,-1))==(offset>0),"rear glass except fixed rear face");
                ok(shape.containsKey(new PhysicalCabinEnvelope.Cell(dx,dy,2))==(offset<GridLiftCabin.DOCK_OFFSET),"front glass must vanish at open iron-door dock");
            }
        }
        // Time-accurate 2-seat movement with two NPCs ahead of a third rider.
        LiftPassengerQueue q=new LiftPassengerQueue(0,1,2,8);
        UUID villagerA=UUID.randomUUID(),villagerB=UUID.randomUUID(),player=UUID.randomUUID();
        q.enqueue(villagerA,0,1);q.enqueue(villagerB,0,1);q.enqueue(player,0,1);
        GridLiftCabin motor=new GridLiftCabin(0,0,1,0,q);
        World world=new World();
        int rides=0;boolean secondBatchBoarded=false;
        for(int tick=0;tick<7000;tick++){
            motor.tick(world);
            if(motor.state()==GridLiftCabin.State.BLOCKED)
                throw new AssertionError("Motor blocked on complete, clear moving cabin: "+motor.error());
            if(motor.doorsOpen()&&motor.floor()==0){
                for(var ticket:List.copyOf(q.waitingAt(0))){
                    if(q.confirmBoarding(ticket.rider(),0,true,true)){
                        if(ticket.rider().equals(player))secondBatchBoarded=true;
                        motor.boardingActivity();
                    }
                }
            }
            if(motor.doorsOpen()&&motor.floor()==1){
                for(var ticket:List.copyOf(q.riding())){
                    ok(q.confirmExit(ticket.rider(),1,true,true),"verified physical exit");
                    rides++;motor.boardingActivity();
                }
            }
            if(rides==3&&motor.state()==GridLiftCabin.State.PARKED_CLOSED)break;
        }
        ok(rides==3&&secondBatchBoarded,"two visitors and player all got rides without indefinite queue");
        ok(world.steps>70,"motor physically undocked, travelled between floors and redocked multiple times");
        ok(world.converted>0,"vertical steps must exchange GLASS and FLOOR/ROOF at same coordinates");
        ok(world.blocks.equals(at(motor.pose())),"real glass/cabin surfaces remain intact after several trips");
        ok(world.openings>=3,"doors opened for both boarding batches and arrivals");
        // A stuck hallway entity is NEVER overwritten or left waiting forever.
        LiftPassengerQueue jammedQ=new LiftPassengerQueue(0,1,1,2);
        jammedQ.enqueue(UUID.randomUUID(),0,1);
        GridLiftCabin jammed=new GridLiftCabin(0,0,1,0,jammedQ);
        World stuck=new World();
        for(int i=0;i<150&&jammed.state()!=GridLiftCabin.State.BOARDING;i++)jammed.tick(stuck);
        ok(jammed.state()==GridLiftCabin.State.BOARDING,"jam precondition");
        // No rider enters, so after boarding limit queue head is cancelled.
        for(int i=0;i<1000&&jammed.state()==GridLiftCabin.State.BOARDING;i++)jammed.tick(stuck);
        ok(jammedQ.waitingCount()==0,"head with no successful boarding is removed");
        // A rider stuck at the threshold cannot hold the door open forever.
        LiftPassengerQueue obstructedQ=new LiftPassengerQueue(0,1,1,2);
        UUID held=UUID.randomUUID();obstructedQ.enqueue(held,0,1);
        GridLiftCabin obstructed=new GridLiftCabin(0,0,1,0,obstructedQ);
        World obstructedWorld=new World();
        for(int n=0;n<100&&obstructed.state()!=GridLiftCabin.State.BOARDING;n++)
            obstructed.tick(obstructedWorld);
        ok(obstructed.doorsOpen(),"precondition: door genuinely open for boarding");
        ok(obstructedQ.confirmBoarding(held,0,true,true),"one rider physically boards before doorway jams");
        obstructedWorld.holdDoor=true;
        for(int n=0;n<2500&&obstructed.state()!=GridLiftCabin.State.BLOCKED;n++)
            obstructed.tick(obstructedWorld);
        ok(obstructed.state()==GridLiftCabin.State.BLOCKED,
            "boarded, stuck door must eventually report a controlled motor fault");
        ok(obstructed.error().contains("Doorway at floor"),"doorway fault must have an actionable cause");
        ok(obstructedWorld.steps==0,"jammed doorway must never move cabin under a rider");
        ok(obstructedWorld.blocks.equals(at(obstructed.pose())),
            "stuck cabin remains physically intact after controlled halt");
        // Actual source integration checks are not an API compilation guarantee.
        String src=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java"));
        ok(src.contains("PhysicalCabinEnvelope.shape(pose.zOffset())"),"Minecraft source uses shared real-glass profile");
        ok(src.contains("!Objects.equals(old.get(e.getKey()),e.getValue())"),"overlapping material transitions are committed");
        ok(src.contains("addGlassToParkedLegacyCabin()"),"safe parked old cabins can receive glazing");
        ok(src.contains("clearStrayVillagersFromDoorway()"),"aborted demo villagers don't hold entrance forever");
        ok(src.contains("strandedCabin=found"),"midflight crash leaves exact complete glass as owned rather than debris");
        System.out.println("PASS "+checks+" R7.24 real glass, horizontal/vertical motion, two-NPC FIFO, finite boarding watchdog");
    }
}
