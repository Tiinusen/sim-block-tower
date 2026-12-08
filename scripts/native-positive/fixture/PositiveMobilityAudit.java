package com.simblocktower.testfixture;

import com.simblocktower.foundation.*;
import com.simblocktower.foundation.business.RoomCommissioning;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftTypes.Phase;
import com.simblocktower.foundation.person.PersonRegistry.BodyState;
import java.nio.file.*;
import java.util.*;
import java.util.random.RandomGenerator;

/** Host replay of a COPY of the sealed native journal. No native behavior proof and
 * no positive state authoring. Opening the copy may append normal lifecycle frames. */
public final class PositiveMobilityAudit {
    private static final UUID SERVICE=new UUID(2031,4),NPC=new UUID(2031,5000);
    private static final InitialMobilityPlan PLAN=InitialMobilityPlan.parse(new TowerId(new UUID(2031,1)),SERVICE+" 40 0 Z_POS 65 70 75 2 1 400");
    private static void require(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
    public static void main(String[] args)throws Exception{
        require(args.length==4||args.length==5&&args[4].equals("--diagnostic"),"usage: audit disposable-copy player npc-body binding [--diagnostic]");
        var path=Path.of(args[0]);var player=UUID.fromString(args[1]);var body=UUID.fromString(args[2]);var f=args[3].split(";",-1);
        require(f.length>=4&&Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS),"existing isolated journal copy required");
        var seal=new SaveIdentity.WorldBoundary(UUID.fromString(f[0]),UUID.fromString(f[1]),Long.parseLong(f[2]),f[3]);
        try(var r=new SimulationRoot(new FileJournal(path),RandomGenerator.getDefault(),null,new SaveIdentity.WorldStartup(seal.save(),Optional.of(seal),false))){
            require(r.saveIdentity.matchedStartupBoundary().filter(seal::equals).isPresent(),"exact native seal replay");
            if(args.length==5){diagnose(r,player,body);return;}
            var s=PLAN.shaft();var upper=PLAN.rooms().getLast();var commissioning=new InitialMobilityCommissioning(r,PLAN);
            require(commissioning.administrator(player)&&PLAN.sections().stream().allMatch(commissioning::paidSection)&&r.crewOrders.activeCount()==0&&r.worksites.activeCount()==0,"paid fixture ownership changed");
            require(r.lifts.serviceCount()==1&&r.lifts.service(SERVICE).filter(s.service()::equals).isPresent()&&r.lifts.layout(SERVICE).filter(s.layout()::equals).isPresent(),"exact single Fleet service/layout");
            var transferred=r.builds.shaftTransferCells();require(transferred.keySet().equals(InitialShaftGeometry.exclusive(s.service(),s.layout()))&&transferred.values().stream().allMatch(SERVICE::equals),"exact shaft transfer scope");
            var car=r.lifts.soleCar().orElseThrow();require(car.id().equals(s.car())&&car.station().equals(upper.station().id())&&car.target()==null&&car.phase()==Phase.IDLE,"car did not settle at destination");
            require(r.lifts.stationAccessProfiles().size()==1&&r.lifts.stationAccess(SERVICE).filter(p->p.roomBound()&&p.stops().size()==3).isPresent(),"three room-bound stops");
            for(var room:PLAN.rooms())require(r.commissioning.view(room.section().id()).filter(v->v.intent().equals(room.intent())&&v.phase()==RoomCommissioning.Phase.COMMISSIONED).isPresent(),"exact transit room missing");
            require(r.lifts.ticket(player).isEmpty()&&r.lifts.ticket(NPC).isEmpty()&&r.lifts.manifest(car.id()).isEmpty()&&r.trips.trip(NPC).isEmpty(),"unreleased ticket/trip custody");
            var p=r.people.require(NPC);require(p.anchor().equals(upper.corridor().id())&&p.body().generation()==1&&p.body().state()==BodyState.ACTIVE&&body.equals(p.body().entity()),"exact NPC onward body/anchor");
            for(var cell:PLAN.cells()){var state=r.world.cellState(cell).orElseThrow();require(state.owner().equals(s.service().tower())&&!state.quarantined()&&!r.world.hasPhysicalFence(cell)&&r.world.activeOperation(cell).isEmpty(),"unresolved physical effect "+cell);}
            System.out.println("POSITIVE_REPLAY_AUDIT_OK rooms=3 transfer="+transferred.size()+" car=IDLE npc=ACTIVE ticket=NONE native=NOT_INFERRED");
        }
    }
    /** Read actual restored owner state, including deliberately unresolved custody.
     * Never repair, cancel, reconcile or report native movement from replay. */
    private static void diagnose(SimulationRoot r,UUID player,UUID body){
        var c=r.lifts.soleCar().orElse(null);var p=r.people.require(NPC);
        var commission=new InitialMobilityCommissioning(r,PLAN);
        long paid=PLAN.sections().stream().filter(commission::paidSection).count();
        long rooms=PLAN.rooms().stream().filter(room->r.commissioning.view(room.section().id()).filter(v->v.phase()==RoomCommissioning.Phase.COMMISSIONED&&v.intent().equals(room.intent())).isPresent()).count();
        long quarantined=PLAN.cells().stream().filter(cell->r.world.cellState(cell).map(v->v.quarantined()).orElse(false)).count();
        long fenced=PLAN.cells().stream().filter(r.world::hasPhysicalFence).count();
        long active=PLAN.cells().stream().filter(cell->r.world.activeOperation(cell).isPresent()).count();
        System.out.println("POSITIVE_DIAGNOSTIC_REPLAY paid="+paid+" rooms="+rooms+" services="+r.lifts.serviceCount()+" transfer="+r.builds.shaftTransferCells().size()+" quarantined="+quarantined+" fenced="+fenced+" active="+active+" reconciled="+r.lifts.reconciled(SERVICE));
        System.out.println("POSITIVE_DIAGNOSTIC_CAR "+(c==null?"NONE":c));
        System.out.println("POSITIVE_DIAGNOSTIC_PLAYER "+r.lifts.ticket(player).map(Object::toString).orElse("NONE"));
        System.out.println("POSITIVE_DIAGNOSTIC_NPC "+r.lifts.ticket(NPC).map(Object::toString).orElse("NONE")+" anchor="+p.anchor()+" body="+p.body().entity()+" body_match="+body.equals(p.body().entity())+" generation="+p.body().generation()+" state="+p.body().state()+" active_trip="+r.trips.trip(NPC).isPresent());
        System.out.println("POSITIVE_DIAGNOSTIC_REPLAY_COMPLETE native=NOT_INFERRED rejoin_authorized=false");
    }

}
