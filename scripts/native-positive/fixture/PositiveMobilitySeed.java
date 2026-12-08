package com.simblocktower.testfixture;

import com.simblocktower.foundation.*;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.lift.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import com.simblocktower.foundation.navigation.RouteNetwork.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldCellsPort.*;
import java.nio.file.*;
import java.util.*;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/** Host-only test seed. Never included in the product JAR or observer mod.
 * Actual current Foundation owners; synthetic tender, crew, reception, and physical
 * input ONLY. No registered Fleet, commissioned rooms, body binding, or lift ticket
 * can be seeded as a successful native result. */
public final class PositiveMobilitySeed {
    private static UUID id(long n){return new UUID(2031,n);}
    private static final TowerId TOWER=new TowerId(id(1));
    private static final Actor HOST=new Actor(id(3),true);
    private static Actor ADMIN;
    private static final UUID SERVICE=id(4),RECEPTION=id(104),NPC=id(5000);
    private static final String ARGS=SERVICE+" 40 0 Z_POS 65 70 75 2 1 400";
    private static final InitialMobilityPlan PLAN=InitialMobilityPlan.parse(TOWER,ARGS);
    private static final Set<Mode> WALK=Set.of(Mode.WALK);
    private static final CellWorkDriver.AccessPort ALLOW=(w,o)->CellWorkDriver.Access.ALLOW;
    private static final BodyPort BODY=new BodyPort(){public boolean uniqueBodyAt(Person p,UUID e,long g,Node n){return true;}public boolean uniqueCurrentBody(Person p,UUID e,long g){return true;}public boolean safeToUnbind(Person p){return true;}public boolean safeToSpawn(Person p,Node a){return true;}};
    private static CellKey c(int x,int y,int z){return new CellKey("minecraft:overworld",x,y,z);}
    private static void require(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
    private static final class FixtureWorld implements InitialDoorPlacement.Port {
        final Map<CellKey,String> blocks=new HashMap<>();int groups,halves,ordinaryDoor;
        public Observation observe(CellKey c){return new Observation(Availability.ENTITY_TICKING,blocks.getOrDefault(c,"air"),1);}
        public WriteResult compareWrite(MutationIntent i,Observation o){if(i.after().startsWith("lift-door:")){ordinaryDoor++;return WriteResult.REFUSED_NO_WRITE;}if(!observe(i.cell()).equals(o))return WriteResult.REFUSED_NO_WRITE;blocks.put(i.cell(),i.after());return WriteResult.APPLIED;}
        private boolean matches(CellGroup g,Map<CellKey,Observation> o,boolean after){return InitialDoorPlacement.groupShape(g)&&g.cells().stream().allMatch(d->observe(d.key()).equals(o.get(d.key()))&&(after?d.after():d.before()).equals(o.get(d.key()).fingerprint()));}
        public boolean ready(CellGroup g,Map<CellKey,Observation> o){return matches(g,o,false);}
        public WriteResult compareWrite(CellGroup g,Map<CellKey,Observation> o){if(!ready(g,o))return WriteResult.REFUSED_NO_WRITE;groups++;for(var d:g.cells())if(d.changes()){blocks.put(d.key(),d.after());halves++;}return WriteResult.APPLIED;}
        public boolean currentPlaced(CellGroup g,Map<CellKey,Observation> o){return matches(g,o,true);}
    }
    private static final class H implements AutoCloseable {
        final SimulationRoot r;final AsyncCommandLane lane;final FixtureWorld world=new FixtureWorld();final long rawDay;
        H(SimulationRoot root,long rawDay){r=root;lane=r.enableRuntime(32);this.rawDay=rawDay;}
        <T>T run(Supplier<Transition<T>> plan)throws Exception{var t=lane.submit(plan).orElseThrow();waitFor(t);return t.value();}
        void waitFor(AsyncCommandLane.Ticket<?> t)throws Exception{long end=System.nanoTime()+10_000_000_000L;while(t.state()==AsyncCommandLane.State.QUEUED||t.state()==AsyncCommandLane.State.PERSISTING){lane.pump();require(System.nanoTime()<end,"fixture lane deadline");Thread.yield();}require(t.state()==AsyncCommandLane.State.SUCCEEDED,"fixture command "+t.state()+": "+t.reason());}
        long now(){return r.calendar.state().orElseThrow().cursor();}
        void advance(long target)throws Exception{for(int i=0;i<1000&&now()<target;i++)run(()->r.calendar.planAdvance(Math.addExact(rawDay,target),100000,false));require(now()==target,"fixture work time");}
        void finish(Section s)throws Exception{var cell=s.specs().getFirst().cell();var token=r.buildAssignments.assign(id(99999),s.tower(),s.id(),cell,1000).orElseThrow();for(int n=0;n<10;n++){if(run(()->r.buildExecutor.planStep(token,world,ALLOW)).status()==CellWorkDriver.Status.VERIFIED){r.buildAssignments.release(token);return;}}throw new IllegalStateException("fixture reception not built");}
        SaveIdentity.WorldBoundary seal()throws Exception{lane.stopAccepting();var t=lane.sealWorldAfterDrain(r.saveIdentity,emptyDigest()).orElseThrow();waitFor(t);return t.value();}
        public void close()throws Exception{lane.stopAccepting();r.close();}
    }
    private static String emptyDigest()throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(new byte[0]));}
    private static void setup(H h)throws Exception{
        h.run(()->h.r.towers.planIssue(HOST,TOWER.value(),ADMIN.player()));
        h.run(()->h.r.towers.planPlace(ADMIN,TOWER.value(),0,"fixture",new Placement(c(40,64,0),Facing.NORTH,new Template(24,24,5,10),new HeightLimits(-64,320))));
        h.run(()->h.r.towers.planStart(HOST,h.rawDay));h.run(()->h.r.floors.planRegister(TOWER,1));h.run(()->h.r.floors.planRegister(TOWER,2));
        var nodes=new ArrayList<UUID>();for(int i=0;i<6;i++){int n=i;var node=new Node(id(100+n),TOWER,c(50+n,65,1),NodeKind.INTERIOR);h.run(()->h.r.routes.planNode(node));nodes.add(node.id());}
        var rec=new Section(id(110),TOWER,Kind.RECEPTION,Policy.STRICT,List.of(new Spec(c(50,64,1),"stone",List.of())));
        h.run(()->h.r.builds.planRegister(rec));h.finish(rec);h.run(()->h.r.reception.planRegister(new ReceptionBook.Layout(TOWER,rec.id(),nodes.subList(0,4),RECEPTION,nodes.getLast()),s->h.r.builds.physicallyCurrent(s.id(),h.world)));
    }
    private static final class Site implements CrewOrders.Ports,WorksiteBook.SitePort,CrewWork.WorksitePort{
        final UUID worker;Site(UUID worker){this.worker=worker;}
        public Optional<UUID> applicant(CrewOrders.Order o){return Optional.of(worker);}
        public boolean canRecruit(CrewOrders.Order o,Person p){return true;}
        public boolean safeReturn(CrewOrders.Order o,Person p){return true;}
        public boolean departed(CrewOrders.Order o,Person p){return true;}
        public Optional<UUID> candidate(Person p,Task task){return Optional.of(RECEPTION);}
        public boolean clear(Person p,WorksiteBook.Mandate m){return true;}
        public long workTicks(Person p,Task task){return task.spec().target().startsWith("lift-door:")?1:0;}
        public long worked(Person p,WorksiteBook.Mandate m,Task task,long after,long through){return through-after;}
        public boolean safeWorksite(Person p,BuildAssignments.Token t){return p.anchor().equals(RECEPTION);}
    }
    private static boolean verified(H h,Section section,CellKey cell){return h.r.builds.task(section.id(),cell).orElseThrow().state()==State.VERIFIED;}
    private static void quote(H h,Section s,long n)throws Exception{
        var tender=new Coins(10,0);var payment=id(1000+n);var order=new CrewOrders.Order(s.id(),TOWER,ADMIN.player(),h.r.towers.membership(ADMIN.player()).orElseThrow().generation(),payment,tender.value(),1,RECEPTION);
        var q=new BuildPayments.Quote(order,s,c(55,65,1),tender,"fixture-price-v1");
        h.run(()->h.r.buildPayments.planQuote(ADMIN,q,x->true));h.run(()->h.r.buildPayments.planArm(ADMIN,payment,x->true));h.run(()->h.r.buildPayments.planObserve(payment,x->BuildPayments.Outcome.EXCLUSIVE_DEBIT));h.run(()->h.r.buildPayments.planConsume(payment));
    }
    private static void build(H h,Section s,FixtureWorld port,long n)throws Exception{
        var worker=id(2000+n);var site=new Site(worker);h.run(()->h.r.people.planCreate(worker,"Paid crew",Depth.VISITOR,RECEPTION));
        if(!h.run(()->h.r.crewOrders.planStep(s.id(),site,WALK,256)).progressed())throw new AssertionError("crew recruitment");
        var p=h.r.people.require(worker);var reserved=h.run(()->h.r.people.planReserveBody(worker,p.revision(),id(3000+n),BODY));h.run(()->h.r.people.planConfirmBody(worker,reserved.body().generation(),reserved.body().entity(),BODY));
        for(var spec:s.specs()){
            var cell=spec.cell();if(verified(h,s,cell))continue;
            var mandate=h.run(()->h.r.worksites.planAssign(worker,TOWER,s.id(),cell,RECEPTION,WALK,256,site));
            for(int i=0;i<20&&!verified(h,s,cell);i++){
                var result=h.run(()->h.r.crewDispatch.planRoutedStep(worker,TOWER,128,1000,port,ALLOW,site,(person,task)->true,site,WALK,256));
                if(result.step().reason().equals("WORK_TIME_STARTED"))h.advance(h.now()+1);
                if(i==19)throw new AssertionError("paid construction wait "+cell+" "+result);
            }
            if(!h.run(()->h.r.worksites.planRelease(mandate,site)))throw new AssertionError("worksite release");
        }
        var body=h.r.people.require(worker).body();h.run(()->h.r.people.planUnbind(worker,body.generation(),BODY));
        for(int i=0;i<3&&!h.r.crewOrders.view(s.id()).orElseThrow().closed();i++)h.run(()->h.r.crewOrders.planStep(s.id(),site,WALK,256));
        if(!h.r.crewOrders.view(s.id()).orElseThrow().closed()||!h.r.builds.verifiedOwnershipCurrent(s.id()))throw new AssertionError("paid section not closed/current");
    }
    private static void demand(H h)throws Exception{
        var from=PLAN.rooms().getFirst();var to=PLAN.rooms().getLast();
        for(var node:List.of(from.station(),to.station(),to.corridor()))h.run(()->h.r.routes.planNode(node));
        var lift=PLAN.lifts().stream().filter(e->e.from().equals(from.station().id())&&e.to().equals(to.station().id())).findFirst().orElseThrow();
        h.run(()->h.r.routes.planEdge(lift));h.run(()->h.r.routes.planEdge(to.onward()));
        var p=h.run(()->h.r.people.planCreate(NPC,"Fixture rider",Depth.VISITOR,from.station().id()));
        h.run(()->h.r.trips.planStart(NPC,p.revision(),to.corridor().id(),Set.of(Mode.WALK,Mode.LIFT),256));
    }
    private static void verifyUncommissioned(SimulationRoot r,UUID player){
        var x=new InitialMobilityCommissioning(r,PLAN);
        require(x.administrator(player)&&PLAN.sections().stream().allMatch(s->x.paidSection(s)&&r.builds.verifiedOwnershipCurrent(s.id())),"exact paid closed fixture sections");
        require(r.crewOrders.activeCount()==0&&r.worksites.activeCount()==0&&r.lifts.serviceCount()==0&&r.lifts.stationAccessProfiles().isEmpty()&&r.builds.shaftTransferCells().isEmpty(),"no seeded commission/transfer");
        require(PLAN.rooms().stream().allMatch(room->r.commissioning.view(room.section().id()).isEmpty()),"no seeded transit commission");
        require(r.lifts.ticket(player).isEmpty()&&r.lifts.ticket(NPC).isEmpty()&&r.people.person(player).isEmpty(),"no seeded passenger tickets");
        var p=r.people.require(NPC);var trip=r.trips.trip(NPC).orElseThrow();
        require(p.body().state()==BodyState.NONE&&p.body().generation()==0&&trip.index()==0&&trip.current().mode()==Mode.LIFT&&trip.destination().equals(PLAN.rooms().getLast().corridor().id()),"one exact unmaterialized NPC demand");
    }
    private static void writeCells(H h,Path output)throws Exception{
        var cells=new TreeMap<CellKey,String>(Comparator.comparing(CellKey::dimension).thenComparingInt(CellKey::y).thenComparingInt(CellKey::x).thenComparingInt(CellKey::z));
        for(var s:PLAN.sections())for(var t:s.specs())require(cells.putIfAbsent(t.cell(),t.target())==null,"duplicate plan cell");
        cells.put(c(50,64,1),"stone");require(cells.size()==1159,"fixture footprint");
        var lines=new ArrayList<String>();
        for(var e:cells.entrySet()){
            var k=e.getKey();var state=h.r.world.cellState(k).orElseThrow();
            require(!state.quarantined()&&state.owner().equals(TOWER)&&state.expected().equals(e.getValue())&&h.world.observe(k).fingerprint().equals(e.getValue()),"fixture baseline mismatch "+k);
            require(h.r.world.activeOperation(k).isEmpty()&&!h.r.world.hasPhysicalFence(k),"unresolved fixture effect");
            lines.add(k.dimension()+"\t"+k.x()+"\t"+k.y()+"\t"+k.z()+"\t"+e.getValue());
        }
        Files.writeString(output,String.join("\n",lines)+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
    }
    private static String encode(SaveIdentity.WorldBoundary b){return b.save()+";"+b.session()+";"+b.sequence()+";"+b.evidenceDigest();}
    private static SaveIdentity.WorldBoundary decode(String text){var f=text.split(";",-1);require(f.length==4,"empty-world boundary required");return new SaveIdentity.WorldBoundary(UUID.fromString(f[0]),UUID.fromString(f[1]),Long.parseLong(f[2]),f[3]);}
    public static void main(String[] args)throws Exception{
        require(args.length==5,"usage: seed copied-empty-journal output-directory player boundary raw-day");
        var journal=Path.of(args[0]);var out=Path.of(args[1]);var player=UUID.fromString(args[2]);var previous=decode(args[3]);long raw=Long.parseLong(args[4]);
        require(previous.sequence()==4&&previous.evidenceDigest().equals(emptyDigest())&&raw>=0,"exact fresh seed seal required");
        require(!player.equals(HOST.player())&&!player.equals(NPC),"fixture player collision");ADMIN=new Actor(player,false);
        require(Files.isRegularFile(journal,LinkOption.NOFOLLOW_LINKS)&&Files.isDirectory(out,LinkOption.NOFOLLOW_LINKS),"existing isolated inputs required");
        var startup=new SaveIdentity.WorldStartup(previous.save(),Optional.of(previous),false);SaveIdentity.WorldBoundary sealed;
        try(var h=new H(new SimulationRoot(new FileJournal(journal),RandomGenerator.getDefault(),null,startup),raw)){
            require(h.r.saveIdentity.matchedStartupBoundary().filter(previous::equals).isPresent()&&h.r.sequence()==6&&h.r.towers.activeCount()==0&&h.r.people.size()==0&&h.r.lifts.serviceCount()==0,"not exact empty-world journal");
            setup(h);long n=0;for(var s:PLAN.sections()){quote(h,s,n);build(h,s,h.world,n++);}
            require(h.world.groups==6&&h.world.halves==12&&h.world.ordinaryDoor==0,"paired fixture construction");
            demand(h);verifyUncommissioned(h.r,player);writeCells(h,out.resolve("cells.tsv"));sealed=h.seal();
        }
        // Independent replay on a disposable copy. The output journal remains sealed.
        var audit=out.resolve("audit.journal");Files.copy(journal,audit);
        try(var r=new SimulationRoot(new FileJournal(audit),RandomGenerator.getDefault(),null,new SaveIdentity.WorldStartup(sealed.save(),Optional.of(sealed),false))){
            require(r.saveIdentity.matchedStartupBoundary().filter(sealed::equals).isPresent(),"fixture seal replay");verifyUncommissioned(r,player);
        }finally{Files.delete(audit);}
        var from=PLAN.rooms().getFirst();var to=PLAN.rooms().getLast();var button=StationCallButton.at(PLAN.shaft().service(),PLAN.shaft().layout(),from.station().id());
        Files.writeString(out.resolve("seed.properties"),"scope=TEST_ONLY_SYNTHETIC_CONSTRUCTION\nplayer="+player+"\nnpc="+NPC+"\nservice="+SERVICE+"\ncar="+PLAN.shaft().car()+"\nfrom="+from.station().id()+"\nto="+to.station().id()+"\ncorridor="+to.corridor().id()+"\ncommission="+ARGS+"\nboundary="+encode(sealed)+"\nbutton="+button.cell().x()+","+button.cell().y()+","+button.cell().z()+"\n",StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
        System.out.println("POSITIVE_FIXTURE_READY cells=1159 sections="+PLAN.sections().size()+" doors=6 native=NOT_RUN");
    }
}
