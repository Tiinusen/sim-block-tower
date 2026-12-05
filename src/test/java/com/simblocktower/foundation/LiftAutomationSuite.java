package com.simblocktower.foundation;
import com.simblocktower.foundation.business.CashTypes.RevenueProof;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.Depth;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Actual fleet scheduler with simultaneous passengers. Only test fixture supplies safe offscreen proof. */
public final class LiftAutomationSuite {
    private static int checks;
    private static UUID id(long n){return new UUID(922,n);}
    private static final TowerId T=new TowerId(new UUID(905,1));
    private static final UUID SERVICE=id(1),CAR=id(2),EMPTY_SERVICE=id(3),EMPTY_CAR=id(4);
    private static UUID station(int f){return id(100+f);}
    private static UUID person(int p){return id(200+p);}
    private record Journey(int from,int to){}
    private static final List<Journey> JOURNEYS=List.of(new Journey(0,2),new Journey(0,5),new Journey(0,4),new Journey(1,3),new Journey(2,5),new Journey(3,0),new Journey(5,1),new Journey(4,0));
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pump(SimulationDriver d,long target){long limit=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);for(;;){var r=d.pump(target,10000);if(r.state()==SimulationDriver.State.CAUGHT_UP)return;if(r.state()!=SimulationDriver.State.WORKING||System.nanoTime()>limit)throw new AssertionError("driver "+r);Thread.yield();}}
    private static final class Evidence implements LiftFleet.EvidencePort{
        int maxCustody,exits,boards,emptyCarCalls,arrivalChecks;
        public Proof prove(LiftFleet.Check check,Action action,Service service,Car car,List<Ticket> affected,List<Ticket> custody){
            maxCustody=Math.max(maxCustody,custody.size());if(service.id().equals(EMPTY_SERVICE))emptyCarCalls++;
            if(check==LiftFleet.Check.EXIT)exits+=affected.size();if(check==LiftFleet.Check.BOARD)boards+=affected.size();if(check==LiftFleet.Check.ARRIVE)arrivalChecks++;
            if(custody.size()>service.capacity())throw new AssertionError("overcapacity");return Proof.OFFSCREEN;
        }
    }
    private static void scenario(Path path)throws Exception{
        var evidence=new Evidence();var destinations=new ArrayList<UUID>();
        try(var h=new BusinessEconomySuite.H(new FileJournal(path))){
            h.setup(1,4,64);var stops=new ArrayList<Station>();
            for(int f=0;f<=5;f++){int i=f;h.run(()->h.r.floors.planRegister(T,i));h.run(()->h.r.routes.planNode(new Node(station(i),T,new CellKey("world",33,64+5*i,1),NodeKind.INTERIOR)));stops.add(new Station(station(i),64+5*i));}
            var s=new Service(SERVICE,T,Profile.STANDARD,2,1,10,stops);h.run(()->h.r.lifts.planRegister(s,CAR,station(0),(a,b,c)->true));
            var unused=new Service(EMPTY_SERVICE,T,Profile.SERVICE,2,1,10,stops);h.run(()->h.r.lifts.planRegister(unused,EMPTY_CAR,station(0),(a,b,c)->true));
            for(int p=0;p<JOURNEYS.size();p++){
                int i=p;var j=JOURNEYS.get(p);var edge=new Edge(id(300+p),station(j.from()),station(j.to()),Mode.LIFT,1,1,true);h.run(()->h.r.routes.planEdge(edge));
                var person=h.run(()->h.r.people.planCreate(person(i),"Rider "+i,Depth.PERSISTENT,edge.from()));h.run(()->h.r.trips.planStart(person.id(),person.revision(),edge.to(),Set.of(Mode.LIFT),256));destinations.add(edge.to());
            }
            var d=h.r.driver(new SimulationDriver.Ports(a->false,(a,b,c)->RevenueProof.UNKNOWN,(a,b)->false,(a,b)->true),Set.of(Mode.LIFT),256,null,0,null,null,new LiftStepper.Ports((p,t)->Optional.of(SERVICE),(p,l)->true,evidence));
            pump(d,2000);
            for(int i=0;i<JOURNEYS.size();i++){ok(h.r.people.require(person(i)).anchor().equals(destinations.get(i)),"correct individual destination");ok(h.r.trips.trip(person(i)).isEmpty()&&h.r.lifts.ticket(person(i)).isEmpty(),"no terminal ticket or trip");}
            ok(evidence.boards==8&&evidence.exits==8&&evidence.maxCustody==2,"exact boarding and exit count; capacity saturated but never exceeded");
            ok(h.r.lifts.activeCarCount()==0&&h.r.trips.liftLegCount()==0&&h.r.lifts.nextFutureDue().isEmpty(),"derived indexes retire completed work");
            ok(evidence.emptyCarCalls==0&&h.r.lifts.car(EMPTY_CAR).orElseThrow().revision()==1,"idle unused shaft not scanned for evidence");
            ok(h.r.calendar.state().orElseThrow().cursor()==2000&&d.liftMetrics().progressed()>0&&evidence.arrivalChecks>0,"catch-up across movement and boarding deadlines");
            System.out.printf("LIFT_AUTO passengers=%d board=%d exit=%d maxCustody=%d arrivalChecks=%d carSteps=%d progressed=%d waiting=%d unusedCarEvidence=%d%n",JOURNEYS.size(),evidence.boards,evidence.exits,evidence.maxCustody,evidence.arrivalChecks,d.liftMetrics().carSteps(),d.liftMetrics().progressed(),d.liftMetrics().waiting(),evidence.emptyCarCalls);
        }
        try(var r=new com.simblocktower.foundation.SimulationRoot(new FileJournal(path))){ok(r.lifts.activeCarCount()==0&&r.trips.liftLegCount()==0,"replay derives empty live indexes");for(int i=0;i<JOURNEYS.size();i++)ok(r.people.require(person(i)).anchor().equals(destinations.get(i)),"replay actual destination");}
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-auto-lift-");try{scenario(dir.resolve("world.journal"));}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("LIFT_AUTOMATION_JVM_PASS %d explicit checks / 1 group (plus %d shared fixture assertions)%n",checks,BusinessEconomySuite.fixtureChecks());}
}
