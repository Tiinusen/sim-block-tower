package com.simblocktower.foundation;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.Depth;
import com.simblocktower.foundation.lift.LiftFleet;
import com.simblocktower.foundation.lift.LiftTypes.*;
import java.nio.file.Path;
import java.util.*;
/** Compile against unmodified I0.9b production and fixture classes. */
public final class ExportI09bLiftCustody {
    private static UUID id(long n){return new UUID(1031,n);}
    public static void main(String[] args)throws Exception{
        Path file=Path.of(args[0]);var t=new TowerId(new UUID(905,1));
        LiftFleet.EvidencePort proof=(a,b,c,d,e,f)->Proof.OFFSCREEN;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            h.setup(1,4,64);h.run(()->h.r.floors.planRegister(t,1));
            h.run(()->h.r.routes.planNode(new Node(id(10),t,new CellKey("world",33,69,0),NodeKind.INTERIOR)));
            UUID origin=new UUID(905,10100);var s=new Service(id(1),t,Profile.STANDARD,2,1,6,List.of(new Station(origin,64),new Station(id(10),69)));
            h.run(()->h.r.lifts.planRegister(s,id(2),origin,(a,b,c)->true));h.run(()->h.r.lifts.planReconcile(h.r.lifts.action(id(2)).orElseThrow(),proof));
            h.run(()->h.r.routes.planEdge(new Edge(id(3),origin,id(10),Mode.LIFT,1,1,true)));
            for(int i=0;i<2;i++){int p=i;var person=h.run(()->h.r.people.planCreate(id(100+p),"legacy rider",Depth.PERSISTENT,origin));var trip=h.run(()->h.r.trips.planStart(person.id(),person.revision(),id(10),Set.of(Mode.LIFT),256));h.run(()->h.r.lifts.planQueue(person.id(),trip.serial(),trip.index(),s.id(),(a,b)->true,proof));}
            h.run(()->h.r.lifts.planDispatch(h.r.lifts.action(id(2)).orElseThrow(),(a,b)->true,proof));h.run(()->h.r.lifts.planOpened(h.r.lifts.action(id(2)).orElseThrow(),proof));h.run(()->h.r.lifts.planExit(h.r.lifts.action(id(2)).orElseThrow(),proof));
            var offers=h.run(()->h.r.lifts.planOffer(h.r.lifts.action(id(2)).orElseThrow(),(a,b)->true,proof));
            h.run(()->h.r.lifts.planBoard(h.r.lifts.action(id(2)).orElseThrow(),List.of(offers.getFirst().person()),(a,b)->true,proof));
            if(h.r.lifts.manifest(id(2)).size()!=2)throw new AssertionError("old active custody missing");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(Path.of(args[1]));}
    }
}
