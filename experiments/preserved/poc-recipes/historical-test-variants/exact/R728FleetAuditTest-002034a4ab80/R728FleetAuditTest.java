import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.Kind;
import java.util.*;

/** Adversarial regression checks that were not in the original happy-path trio. */
public final class R728FleetAuditTest {
    static long checks;
    static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    static ThreeLaneLiftTraffic.Pose p(int y,int z){return new ThreeLaneLiftTraffic.Pose(y,z);}
    static final int U=ThreeLaneLiftTraffic.UP_Z,D=ThreeLaneLiftTraffic.DOWN_Z,K=ThreeLaneLiftTraffic.DOCK_Z;
    static void crossing(ThreeLaneLiftTraffic.Registry r,UUID id,int z){
        int y=r.active().get(id).deckY();
        while(r.active().get(id).zOffset()!=z){
            int at=r.active().get(id).zOffset();
            ok(r.step(id,p(y,at+Integer.signum(z-at))),"reserved step must advance");
        }
        ok(r.finishCrossing(id),"reservation released only at endpoint");
    }
    static void rules(Kind kind){
        var r=new ThreeLaneLiftTraffic.Registry(kind,List.of(-63,-58,-53,-48,-43));
        UUID dock=UUID.randomUUID(),up=UUID.randomUUID(),down=UUID.randomUUID(),extra=UUID.randomUUID();
        ok(r.limit()==5,"one owned car per built deck");
        ok(r.registerExisting(dock,p(-53,K)),"nonzero world floor grid");
        ok(r.registerExisting(up,p(-58,U))&&r.registerExisting(down,p(-48,D)),"two separate approaches");
        ok(r.purchaseDormant(extra),"idle car registered");
        ok(!r.materialize(extra,p(-52,K)),"no spawn between floors");
        ok(!r.registerExisting(UUID.randomUUID(),p(-63,2)),"no unowned intermediate crossing position");
        ok(r.checkStep(dock,p(-53,K-1))==ThreeLaneLiftTraffic.Result.INVALID,"horizontal step needs reservation");
        ok(!r.beginCrossing(dock,D),"departure request required");
        ok(r.checkStep(up,p(-57,U))==ThreeLaneLiftTraffic.Result.WAIT,"active dock gets row exclusion even before doors close");
        ok(r.checkStep(down,p(-49,D))==ThreeLaneLiftTraffic.Result.WAIT,"opposite direction yields too");
        ok(r.departing(dock,true)&&r.beginCrossing(dock,D),"exit claim");
        ok(!r.beginCrossing(dock,U),"cannot replace an in-progress reservation");
        ok(!r.unregister(dock),"cannot forget a physically active car");
        ok(!r.finishCrossing(dock),"cannot release lock early");
        ok(!r.departing(dock,false),"cannot cancel physical crossing");
        ok(r.step(dock,p(-53,K-1)),"first reserved step");
        ok(!r.step(dock,p(-53,K)),"cannot reverse in a horizontal crossing");
        while(r.active().get(dock).zOffset()>D){int z=r.active().get(dock).zOffset();ok(r.step(dock,p(-53,z-1)),"one block outbound");}
        ok(!r.step(dock,p(-54,D)),"must release crossing at endpoint before vertical travel");
        ok(!r.step(dock,p(-53,D-1)),"cannot overrun reserved endpoint");
        ok(r.finishCrossing(dock),"release endpoint lock");
        ok(!r.beginCrossing(dock,U),"never switch from UP to DOWN without dock");
        for(int y=-53;y>-58;y--)ok(r.step(dock,p(y-1,D)),"vertical departure clears row");
        ok(!r.step(down,p(-47,D)),"cannot move opposing lane direction");
        // A fresh pair aims for the same stop; one is admitted BEFORE entering.
        r=new ThreeLaneLiftTraffic.Registry(kind,List.of(0,5,10,15));
        ok(r.registerExisting(up,p(0,U))&&r.registerExisting(down,p(10,D)),"opposing calls");
        ok(r.reserveArrival(up,5),"claim on approach");
        ok(!r.reserveArrival(down,5),"second claimant waits");
        ok(r.checkStep(down,p(9,D))==ThreeLaneLiftTraffic.Result.WAIT,"no competing cabin enters reserved row");
        for(int y=0;y<5;y++)ok(r.step(up,p(y+1,U)),"admitted approach");
        ok(!r.step(up,p(6,U)),"cannot silently pass stop with outstanding claim");
        ok(r.beginCrossing(up,K),"arrival crossover");crossing(r,up,K);
        ok(r.departing(up,true)&&r.beginCrossing(up,D),"reverse at completed landing only");crossing(r,up,D);
        for(int y=5;y>0;y--)ok(r.step(up,p(y-1,D)),"first car clears common landing");
        ok(r.reserveArrival(down,5),"second gets same landing now");
        for(int y=10;y>5;y--)ok(r.step(down,p(y-1,D)),"second approach");
        ok(r.beginCrossing(down,K),"second docks safely");crossing(r,down,K);
        ok(r.retire(down,true,true)&&r.unregister(down),"only closed empty dock may be removed");
        ok(!r.step(up,p(-1,D)),"cannot exceed real shaft bounds");
        var large=new ThreeLaneLiftTraffic.Registry(kind,List.of(0,5,10,15,20,25,30,35,40,45));
        for(int i=0;i<8;i++)ok(large.purchaseDormant(UUID.randomUUID()),"eight owned cars allowed");
        ok(!large.purchaseDormant(UUID.randomUUID()),"ninth refused");
        LiftCabinProfile profile=LiftCabinProfile.of(kind);
        ok(profile.movingStart(7)+profile.movingFloorWidth()-1<=7+profile.roomWidth()-1,"profile fits registered X bounds");
    }
    static final class World implements FleetBlockTransaction.World {
        Map<FleetBlockTransaction.Pos,FleetBlockTransaction.Material> blocks=new HashMap<>();
        Map<UUID,FleetBlockTransaction.Point> people=new HashMap<>();
        FleetBlockTransaction.Pos protectedPos;
        int writes,ignoreWrite=-1,failAfter=-1;boolean ignorePerson;
        public FleetBlockTransaction.Material read(FleetBlockTransaction.Pos p){return blocks.getOrDefault(p,FleetBlockTransaction.Material.AIR);}
        public boolean safe(FleetBlockTransaction.Pos p){return !p.equals(protectedPos);}
        public void write(FleetBlockTransaction.Pos p,FleetBlockTransaction.Material m){
            writes++;if(writes==ignoreWrite)return;
            if(failAfter>=0&&writes>=failAfter)throw new IllegalStateException("persistent write failure");
            if(m==FleetBlockTransaction.Material.AIR)blocks.remove(p);else blocks.put(p,m);
        }
        public FleetBlockTransaction.Point person(UUID id){return people.get(id);}
        public boolean sweepClear(ThreeLaneLiftTraffic.Pose a,ThreeLaneLiftTraffic.Pose b,Set<UUID> riders){return true;}
        public void position(UUID id,FleetBlockTransaction.Point pt){if(!ignorePerson)people.put(id,pt);}
    }
    static void transactions(Kind kind){
        var profile=LiftCabinProfile.of(kind);var r=new ThreeLaneLiftTraffic.Registry(kind,List.of(0,5,10));
        var start=p(5,D);var next=p(4,D);UUID car=UUID.randomUUID(),person=UUID.randomUUID();
        ok(r.registerExisting(car,start),"register physical starting pose");
        World w=new World();w.blocks.putAll(FleetBlockTransaction.envelope(profile,10,100,start));
        var initial=new FleetBlockTransaction.Point(10.5,6,105.5);w.people.put(person,initial);
        var inside=new FleetBlockTransaction.Pos(10,7,105);
        w.blocks.put(inside,FleetBlockTransaction.Material.FOREIGN);
        ok(!r.movePhysical(w,10,100,car,next,Set.of(person)).moved()&&w.writes==0,"foreign block in unlisted AIR cell blocks motion");
        w.blocks.remove(inside);w.protectedPos=inside;
        ok(!r.movePhysical(w,10,100,car,next,Set.of(person)).moved()&&w.writes==0,"protected interior blocks motion too");
        w.protectedPos=null;
        w.people.put(person,new FleetBlockTransaction.Point(Double.NaN,6,105.5));
        ok(!r.movePhysical(w,10,100,car,next,Set.of(person)).moved(),"invalid rider coordinate rejected");
        w.people.put(person,initial);var snapshot=new HashMap<>(w.blocks);
        w.ignoreWrite=w.writes+1;
        var result=r.movePhysical(w,10,100,car,next,Set.of(person));
        ok(!result.moved()&&!result.critical()&&w.blocks.equals(snapshot),"silent write failure detected and rolled back");
        ok(r.active().get(car).equals(start)&&w.people.get(person).equals(initial),"registry and rider unchanged on rollback");
        w.ignorePerson=true;
        result=r.movePhysical(w,10,100,car,next,Set.of(person));
        ok(!result.moved()&&!result.critical()&&w.blocks.equals(snapshot),"silent passenger move failure detected");
        w.ignorePerson=false;
        ok(r.movePhysical(w,10,100,car,next,Set.of(person)).moved(),"real commit after successful readback");
        ok(r.active().get(car).equals(next),"world and registry advance together");
        w.failAfter=w.writes+2;
        result=r.movePhysical(w,10,100,car,p(3,D),Set.of(person));
        ok(result.critical()&&r.halted(),"incomplete rollback latches entire shaft");
        ok(!r.step(car,p(3,D))&&!r.purchaseDormant(UUID.randomUUID()),"halt prevents all subsequent operations");
    }
    static void blueprint(Kind kind){
        LiftCabinProfile prof=LiftCabinProfile.of(kind);
        int left=10,front=100,base=-63;
        var stop=FleetShaftBlueprint.slice(kind,left,front,base,true);
        var pass=FleetShaftBlueprint.slice(kind,left,front,base+5,false);
        long doors=stop.values().stream().filter(m->m==com.simblocktower.core.RoomTemplate.Material.ELEVATOR_DOOR).count();
        ok(doors==2L*prof.doorColumns(),"door width matches cabin and two height cells");
        ok(!pass.containsValue(com.simblocktower.core.RoomTemplate.Material.ELEVATOR_DOOR),"pass-through has no station doors");
        for(int offset=0;offset<=ThreeLaneLiftTraffic.DOCK_Z;offset++){
            var shape=PhysicalCabinEnvelope.shape(prof,offset);
            for(var c:shape.keySet()){
                ok(c.dx()>=0&&c.dx()<prof.standingWidth()&&c.dz()>=0&&c.dz()<4,"no external glass ring");
                var at=new Geometry.Pos(prof.movingStart(left)+c.dx(),base+c.dy(),front+1+offset+c.dz());
                ok(stop.get(at)==com.simblocktower.core.RoomTemplate.Material.FREE,"every moving cell fits future shaft slice");
            }
            for(int x=0;x<prof.standingWidth();x++)for(int y=1;y<=3;y++){
                ok(shape.get(new PhysicalCabinEnvelope.Cell(x,y,0))==PhysicalCabinEnvelope.Part.GLASS,"rear glass within deck");
                ok(!shape.containsKey(new PhysicalCabinEnvelope.Cell(x,y,1))&&!shape.containsKey(new PhysicalCabinEnvelope.Cell(x,y,2)),"two free Z rows");
                ok(shape.containsKey(new PhysicalCabinEnvelope.Cell(x,y,3))==(offset!=ThreeLaneLiftTraffic.DOCK_Z),"front opens only when docked");
            }
        }
        // Real world-material simulator executes horizontal outbound, vertical
        // travel, inbound docking without overwriting the static shaft wall.
        var reg=ThreeLaneLiftTraffic.Registry.forShaft(kind,base,List.of(0,kind==Kind.ELEVATOR_EXPRESS?15:1));
        int destination=base+(kind==Kind.ELEVATOR_EXPRESS?75:5);
        UUID car=UUID.randomUUID(),rider=UUID.randomUUID();
        ok(reg.purchaseDormant(car),"owned physical car");
        var admission=new FleetTripAdmission(reg);ok(admission.request(car,base,destination),"valid real stop path");
        admission.admitNext().orElseThrow();ok(admission.materialize(car),"grant dock modeled");
        World w=new World();int x=prof.movingStart(left),z=front+1;
        var initial=p(base,K);w.blocks.putAll(FleetBlockTransaction.envelope(prof,x,z,initial));
        w.people.put(rider,new FleetBlockTransaction.Point(x+.5,base+1,z+K+1.5));
        ok(admission.depart(car),"closed dock departure");
        for(int zz=K;zz>U;zz--)ok(admission.movePhysical(w,x,z,car,p(base,zz-1),Set.of(rider)).moved(),"verified horizontal physical movement");
        ok(admission.finishTransfer(car),"reaches up lane");
        for(int y=base;y<destination;y++)ok(admission.movePhysical(w,x,z,car,p(y+1,U),Set.of(rider)).moved(),"verified vertical world movement");
        ok(admission.dock(car),"valid destination can dock");
        for(int zz=U;zz<K;zz++)ok(admission.movePhysical(w,x,z,car,p(destination,zz+1),Set.of(rider)).moved(),"verified dock movement");
        ok(admission.finishTransfer(car),"actual dock reached");
        ok(w.blocks.equals(FleetBlockTransaction.envelope(prof,x,z,p(destination,K))),"no orphaned blocks after complete trip");
        ok(w.people.get(rider).equals(new FleetBlockTransaction.Point(x+.5,destination+1,z+K+1.5)),"rider is moved by exact steps throughout");
        if(kind==Kind.ELEVATOR_EXPRESS){
            ok(!reg.commissioned(base+5),"Express intermediate floor not a stop");
            try{ThreeLaneLiftTraffic.Registry.forShaft(kind,base,List.of(0,1));throw new AssertionError("invalid express accepted");}
            catch(IllegalArgumentException expected){checks++;}
        }
    }
    static void direction(){
        var scan=new DirectionalFleetScan();scan.add(2);scan.add(-2);scan.leaveDock(1);scan.add(4);
        scan.arrivedAtLanding(2);ok(scan.nextInDirection(2).orElseThrow()==4,"new call extends route");
        scan.remove(4);ok(scan.nextInDirection(3).orElseThrow()==4,"cancelled endpoint never points backward");
        scan.arrivedAtLanding(4);ok(scan.leaveDock(4).orElseThrow()==-2,"reverse only at completed landing");
    }
    public static void main(String[] args){
        for(Kind k:List.of(Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_EXPRESS)){rules(k);transactions(k);blueprint(k);}
        direction();System.out.println("PASS "+checks+" R7.28 adversarial fleet audit: reservation ownership, opposed arrival, bounds, full volume, verified rollback, capacity");
    }
}
