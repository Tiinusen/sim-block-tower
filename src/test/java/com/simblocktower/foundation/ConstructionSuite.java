package com.simblocktower.foundation;

import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.construction.CellWorkDriver.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.Coins;
import com.simblocktower.foundation.economy.TreasuryRecord.Receipt;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.world.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** Actual production planners + journal, with an explicit simulated block/body port. NOT Minecraft proof. */
public final class ConstructionSuite {
    private static int checks,groups;
    private static final AccessPort ALLOW=(work,observation)->Access.ALLOW;
    private static final AccessPort MANUAL=(work,observation)->Access.ADOPT_MANUAL;
    private static final ScaffoldSupportRegistry.NeedPort NEED=(s,b)->true;
    private static final ScaffoldSupportRegistry.ClearancePort CLEAR=(s,b)->true;
    private static final ScaffoldSupportRegistry.ClearancePort OCCUPIED=(s,b)->false;
    private static UUID id(long n){return new UUID(701,n);}
    private static TowerId tower(long n){return new TowerId(id(n));}
    private static Actor actor(long n){return new Actor(id(n),false);}
    private static final Actor HOST=new Actor(id(0),true);
    private static final Template TEMPLATE=new Template(12,5,5,10);
    private static final HeightLimits LIMITS=new HeightLimits(-64,320);
    private static CellKey c(int x,int y,int z){return new CellKey("world",x,y,z);}
    private static void ok(boolean condition,String reason){checks++;if(!condition)throw new AssertionError(reason);}
    private static void pass(String s){groups++;System.out.println("PASS_JVM_BUILD "+s);}
    private static void drain(AsyncCommandLane lane)throws Exception{
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while(!lane.idle()){lane.pump();if(System.nanoTime()>end)throw new AssertionError("command deadline");Thread.sleep(1);}
    }
    private static <T>T run(AsyncCommandLane lane,Supplier<Transition<T>> cmd)throws Exception{
        var t=lane.submit(cmd).orElseThrow();drain(lane);ok(t.state()==AsyncCommandLane.State.SUCCEEDED,"command "+t.state()+" "+t.reason());return t.value();
    }
    private static void reject(AsyncCommandLane lane,Supplier<Transition<?>> cmd)throws Exception{
        var t=lane.submit(cmd::get).orElseThrow();drain(lane);ok(t.state()==AsyncCommandLane.State.REJECTED,"expected reject, got "+t.state()+" "+t.reason());
    }
    private static void setup(SimulationRoot r,long number,long person,int x,int y,Template template){
        ok(r.towers.issue(HOST,id(number),id(person)),"issue");
        ok(r.towers.place(actor(person),id(number),0,"T"+number,new Placement(c(x,y,0),Facing.NORTH,template,LIMITS)),"place");
    }
    private static Spec spec(CellKey key,String target,CellKey... deps){return new Spec(key,target,List.of(deps));}
    private static Section section(long number,long tower,Kind kind,Policy policy,Spec... cells){return new Section(id(number),tower(tower),kind,policy,List.of(cells));}
    private static BuildAssignments.Token assign(SimulationRoot r,long builder,Section section,CellKey cell){return r.buildAssignments.assign(id(builder),section.tower(),section.id(),cell,1000).orElseThrow();}
    private static Step step(SimulationRoot r,AsyncCommandLane lane,BuildAssignments.Token token,FoundationSuite.World world,AccessPort access)throws Exception{return run(lane,()->r.buildExecutor.planStep(token,world,access));}
    private static void finish(SimulationRoot r,AsyncCommandLane lane,BuildAssignments.Token token,FoundationSuite.World world,AccessPort access)throws Exception{
        for(int i=0;i<9;i++){var result=step(r,lane,token,world,access);if(result.status()==Status.VERIFIED)return;ok(result.status()==Status.PROGRESS,"unexpected block "+result);}
        throw new AssertionError("task did not complete");
    }
    private static void overlapsAndManual(Path dir)throws Exception{
        var w=new FoundationSuite.World();Path path=dir.resolve("build-journal"),cp=dir.resolve("build-checkpoint");
        CellKey a=c(1,65,1),b=c(2,65,1),c=c(3,65,1),d=c(4,65,1),e=c(5,65,1),f=c(6,65,1),g=c(7,65,1);
        Section roof=section(200,100,Kind.SHELL,Policy.STRICT,spec(a,"stone"),spec(b,"stone"));
        Section room=section(201,100,Kind.ROOM,Policy.TAKE_PLANNED_SHELL,spec(a,"air"),spec(c,"glass"));
        Section lateRoof=section(202,100,Kind.SHELL,Policy.SKIP_CLAIMED,spec(a,"stone"),spec(c,"stone"),spec(d,"stone"));
        Section other=section(203,100,Kind.SHELL,Policy.STRICT,spec(e,"stone"));
        Section manual=section(204,100,Kind.ROOM,Policy.STRICT,spec(f,"glass"));
        Section foreign=section(205,100,Kind.ROOM,Policy.STRICT,spec(g,"glass"));
        BuildAssignments.Token stale;
        try(var r=new SimulationRoot(new FileJournal(path))){
            setup(r,100,1,0,64,TEMPLATE);setup(r,101,2,40,90,TEMPLATE);r.towers.start(HOST);var lane=r.enableRuntime(16);
            run(lane,()->r.builds.planRegister(roof));stale=assign(r,301,roof,a);
            ok(r.buildAssignments.assign(id(302),tower(100),roof.id(),a,100).isEmpty(),"two builders cannot own same task");
            ok(r.buildAssignments.assign(id(301),tower(100),roof.id(),b,100).isEmpty(),"builder cannot hold competing task");
            ok(r.buildAssignments.assign(id(303),tower(101),roof.id(),a,100).isEmpty(),"foreign tower builder rejected");
            step(r,lane,stale,w,ALLOW);step(r,lane,stale,w,ALLOW); // claim + stage, not physical write
            var oldWork=r.builds.task(roof.id(),a).orElseThrow().work();ok(r.world.operation(oldWork.operation()).orElseThrow().phase()==WorldMutationGateway.Phase.PREPARED,"roof prepared");
            run(lane,()->r.builds.planRegister(room));
            ok(r.builds.task(roof.id(),a).orElseThrow().state()==State.SUPERSEDED,"older roof mandate withdrawn");
            ok(r.world.operation(oldWork.operation()).orElseThrow().phase()==WorldMutationGateway.Phase.SUPERSEDED,"physical gateway revoked in same commit");
            ok(step(r,lane,stale,w,ALLOW).reason().equals("STALE_WORK_ASSIGNMENT")&&w.writes==0,"stale builder cannot write");
            ok(run(lane,()->r.world.planAdvance(oldWork.operation(),w)).code()==WorldMutationGateway.Code.REJECTED,"even old gateway operation rejected");
            ok(r.builds.claimAt(a).orElseThrow().section().equals(room.id()),"room AIR owns the space");
            var summary=run(lane,()->r.builds.planRegister(lateRoof));ok(summary.skipped()==2&&summary.pending()==1,"late roof computes only unclaimed difference");
            reject(lane,()->r.builds.planRegister(section(210,100,Kind.TRANSIT,Policy.TAKE_PLANNED_SHELL,spec(a,"air"))));
            reject(lane,()->r.builds.planRegister(section(211,100,Kind.ROOM,Policy.STRICT,spec(c(40,90,1),"air"))));
            reject(lane,()->r.builds.planRegister(section(212,100,Kind.ROOM,Policy.STRICT,spec(c(1,75,1),"air"))));
            // Player had already built the room's glass before any claim. No duplicate block placement.
            w.blocks.put(c,"glass");finish(r,lane,assign(r,303,room,a),w,ALLOW);finish(r,lane,assign(r,303,room,c),w,ALLOW);
            ok(w.writes==0&&r.builds.summary(room.id()).allSpecifiedCellsVerified(),"already correct cells accepted without writes");
            finish(r,lane,assign(r,301,roof,b),w,ALLOW);finish(r,lane,assign(r,304,lateRoof,d),w,ALLOW);
            ok(w.writes==2&&r.builds.summary(roof.id()).returnCrew()&&r.builds.summary(lateRoof.id()).returnCrew(),"remaining shell finished; crew may return");
            // A physical attempt is not revocable by an ordinary room purchase.
            run(lane,()->r.builds.planRegister(other));var t=assign(r,305,other,e);
            for(int i=0;i<3;i++)step(r,lane,t,w,ALLOW);
            ok(r.world.operation(r.builds.task(other.id(),e).orElseThrow().work().operation()).orElseThrow().phase()==WorldMutationGateway.Phase.ATTEMPTED,"durable attempt");
            reject(lane,()->r.builds.planRegister(section(213,100,Kind.ROOM,Policy.TAKE_PLANNED_SHELL,spec(e,"glass"))));
            finish(r,lane,t,w,ALLOW);reject(lane,()->r.builds.planRegister(section(214,100,Kind.ROOM,Policy.TAKE_PLANNED_SHELL,spec(e,"glass"))));
            // Legitimate manual target after a PREPARED task, verified by the explicit trusted port.
            run(lane,()->r.builds.planRegister(manual));var m=assign(r,306,manual,f);step(r,lane,m,w,ALLOW);step(r,lane,m,w,ALLOW);
            w.blocks.put(f,"glass");int before=w.writes;
            ok(step(r,lane,m,w,(work,obs)->{w.generation++;return Access.ADOPT_MANUAL;}).status()==Status.BLOCKED&&r.world.cellState(f).orElseThrow().expected().equals("air"),"changed generation invalidates manual provenance");
            finish(r,lane,m,w,MANUAL);ok(w.writes==before,"authorized manual placement not built twice");
            ok(r.world.operation(r.builds.task(manual.id(),f).orElseThrow().work().operation()).orElseThrow().phase()==WorldMutationGateway.Phase.SUPERSEDED,"manual adoption retired stale write mandate");
            // Matching fingerprint without provenance is not authorization to adopt an edit.
            run(lane,()->r.builds.planRegister(foreign));var x=assign(r,307,foreign,g);step(r,lane,x,w,ALLOW);step(r,lane,x,w,ALLOW);
            w.blocks.put(g,"glass");ok(step(r,lane,x,w,ALLOW).status()==Status.BLOCKED&&r.world.cellState(g).orElseThrow().quarantined(),"foreign matching edit quarantined, not silently adopted");
            ok(r.builds.summary(foreign.id()).pending()==1,"not falsely built");lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(path))){
            ok(r.builds.summary(room.id()).allSpecifiedCellsVerified(),"real journal restores build");ok(!r.buildAssignments.valid(stale),"assignment not restored across session");r.exportCheckpoint(cp);
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){
            ok(r.builds.claimAt(a).orElseThrow().section().equals(room.id())&&r.builds.summary(roof.id()).superseded()==1,"checkpoint restores claim and history");
            var lane=r.enableRuntime(8);long seq=r.sequence();run(lane,()->r.builds.planRegister(room));ok(r.sequence()==seq,"section duplicate no replay");lane.stopAccepting();
        }
        pass("roof before room; room before roof; AIR exclusivity; two builders; old mandates; protected manual edits; disk/checkpoint");
    }
    private static void dependenciesAndUnloading(Path dir)throws Exception{
        var w=new FoundationSuite.World();CellKey a=c(1,64,0),b=c(1,65,0),d=c(41,90,0),e=c(2,64,0),f=c(2,65,0);
        var one=section(220,100,Kind.ROOM,Policy.STRICT,spec(a,"stone"),spec(b,"glass",a));
        var two=section(221,101,Kind.RECEPTION,Policy.STRICT,spec(d,"stone"));
        var cancel=section(222,100,Kind.SHELL,Policy.STRICT,spec(e,"stone"),spec(f,"glass",e));
        try(var r=new SimulationRoot(new FileJournal(dir.resolve("unload")))){
            setup(r,100,1,0,64,TEMPLATE);setup(r,101,2,40,90,TEMPLATE);r.towers.start(HOST);var lane=r.enableRuntime(8);
            run(lane,()->r.builds.planRegister(one));run(lane,()->r.builds.planRegister(two));
            var t=assign(r,310,one,a);var dep=assign(r,311,one,b);ok(step(r,lane,dep,w,ALLOW).status()==Status.BLOCKED,"unbuilt prerequisite blocks");
            for(int i=0;i<3;i++)step(r,lane,t,w,ALLOW);w.unloaded.add(a);w.generation++;
            ok(step(r,lane,t,w,ALLOW).status()==Status.WAIT_UNLOADED&&w.writes==0,"unloaded durable attempt cannot write");
            finish(r,lane,assign(r,312,two,d),w,ALLOW);ok(w.writes==1&&r.builds.summary(one.id()).pending()==2,"unrelated tower progresses");
            w.unloaded.remove(a);w.generation++;ok(step(r,lane,t,w,ALLOW).reason().equals("STALE_OR_UNLOADED_NO_WRITE")&&w.writes==1,"old generation explicitly denied after rejoin");finish(r,lane,t,w,ALLOW);ok(w.writes==2,"fresh generation retry wrote once");
            w.blocks.put(a,"foreign");ok(step(r,lane,dep,w,ALLOW).status()==Status.BLOCKED,"historical prerequisite not current physical proof");w.blocks.put(a,"stone");
            finish(r,lane,dep,w,ALLOW);ok(w.writes==3&&r.builds.summary(one.id()).returnCrew(),"dependency proceeds after fresh observation");
            run(lane,()->r.builds.planRegister(cancel));var old=assign(r,313,cancel,e);
            run(lane,()->r.builds.planRegister(section(223,100,Kind.TRANSIT,Policy.TAKE_PLANNED_SHELL,spec(e,"air"))));
            ok(!r.buildAssignments.valid(old),"superseded assignment invalid");
            var remainder=assign(r,313,cancel,f);ok(step(r,lane,remainder,w,ALLOW).status()==Status.BLOCKED,"dependent task cannot use superseded prerequisite");
            ok(run(lane,()->r.builds.planCancelPending(cancel.id(),tower(100),List.of(f)))==1&&r.builds.summary(cancel.id()).returnCrew(),"explicit unwritten replan/cancel permits crew return");
            var leaseSection=section(224,100,Kind.SHELL,Policy.STRICT,spec(c(8,65,0),"stone"));run(lane,()->r.builds.planRegister(leaseSection));
            var expired=r.buildAssignments.assign(id(314),tower(100),leaseSection.id(),c(8,65,0),1).orElseThrow();
            run(lane,()->r.scheduler.planClaimBatch(2,0,0,1));
            ok(r.buildAssignments.pruneExpired(1)==1,"bounded expiry cleanup");var fresh=assign(r,315,leaseSection,c(8,65,0));ok(!r.buildAssignments.valid(expired)&&r.buildAssignments.valid(fresh),"short assignment expiry permits reassignment, not body release");
            ok(step(r,lane,expired,w,ALLOW).reason().equals("STALE_WORK_ASSIGNMENT"),"expired worker cannot write");finish(r,lane,fresh,w,ALLOW);
            lane.stopAccepting();
        }
        pass("durable unload/rejoin, separate tower, current dependencies and explicit cancellation");
    }
    private static void floorAndPreparation(Path dir)throws Exception{
        var w=new FoundationSuite.World();Path path=dir.resolve("prep"),cp=dir.resolve("prep-cp");var q=new LandPurchases.Quote(id(250),tower(100),id(1),1,1,3,3,1000,"fixture",2);
        LandPurchases.Parcel parcel;
        try(var r=new SimulationRoot(new FileJournal(path))){
            setup(r,100,1,0,64,new Template(3,2,2,4));r.towers.start(HOST);var lane=r.enableRuntime(8);
            run(lane,()->r.treasury.planOpen(tower(100),1,64));run(lane,()->r.treasury.planInbound(new Receipt(id(251),tower(100),com.simblocktower.foundation.economy.TreasuryRecord.Kind.INBOUND,new Coins(5,0),"test receipt"),0));
            run(lane,()->r.floors.planRegister(tower(100),-1));run(lane,()->r.floors.planRegister(tower(100),2));
            ok(r.floors.range(tower(100)).equals(new FloorRegistry.Range(-1,2,2)),"floor range independent of physical blocks");
            reject(lane,()->r.floors.planRegister(tower(100),1000));
            reject(lane,()->r.land.planPurchase(actor(1),new LandPurchases.Quote(id(252),tower(100),id(1),1,1,3,3,1000,"fixture",1)));
            parcel=run(lane,()->r.land.planPurchase(actor(1),q));ok(parcel.band().equals(new VerticalBand(60,71))&&parcel.cellCount()==22,"full registered floor span, bounded new land");
            var newRoom=section(253,100,Kind.ROOM,Policy.STRICT,spec(c(3,64,0),"glass"));reject(lane,()->r.builds.planRegister(newRoom));
            for(long i=0;i<parcel.cellCount();i++){var cell=parcel.cellAt(i);w.blocks.put(cell,cell.y()<64?"stone":"minecraft:air");}
            var first=parcel.cellAt(0);w.unloaded.add(first);ok(run(lane,()->r.preparation.planStep(q.operation(),w,ALLOW)).status()==Status.WAIT_UNLOADED&&r.preparation.cursor(q.operation())==0,"unloaded prep no fake cursor");
            w.unloaded.clear();ok(run(lane,()->r.preparation.planStep(q.operation(),w,(work,observation)->Access.DENY)).status()==Status.BLOCKED&&r.preparation.cursor(q.operation())==0,"protected cell not cleared");
            for(int i=0;i<9&&r.preparation.cursor(q.operation())==0;i++)run(lane,()->r.preparation.planStep(q.operation(),w,ALLOW));
            ok(r.preparation.cursor(q.operation())==1,"first cell confirmed");lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(path))){
            ok(r.preparation.cursor(q.operation())==1&&r.land.parcel(q.operation()).orElseThrow().equals(parcel),"prep cursor survives restart");
            var lane=r.enableRuntime(8);int guard=0;while(r.preparation.cursor(q.operation())<8){if(++guard>200)throw new AssertionError("prep did not complete");run(lane,()->r.preparation.planStep(q.operation(),w,ALLOW));}
            reject(lane,()->r.preparation.planUnchangedBatch(q.operation(),33,w,ALLOW));
            w.unloaded.add(parcel.cellAt(10));long beforeBatch=r.sequence();
            ok(run(lane,()->r.preparation.planUnchangedBatch(q.operation(),32,w,ALLOW))==2&&r.sequence()==beforeBatch+1,"two matching cells share one frame, stop before unloaded cell");
            ok(run(lane,()->r.preparation.planUnchangedBatch(q.operation(),32,w,ALLOW))==0&&r.preparation.cursor(q.operation())==10,"unloaded cell cannot be skipped");
            w.unloaded.clear();beforeBatch=r.sequence();ok(run(lane,()->r.preparation.planUnchangedBatch(q.operation(),32,w,ALLOW))==12&&r.sequence()==beforeBatch+1,"remaining twelve unchanged cells share one frame");
            ok(r.preparation.complete(q.operation()),"batch cursor completes original parcel");
            ok(w.writes==8,"only eight differing dirt cells written; existing air untouched");
            var first=parcel.cellAt(0);w.blocks.put(first,"legitimate-later-edit");int before=w.writes;run(lane,()->r.preparation.planStep(q.operation(),w,ALLOW));ok(w.writes==before&&w.blocks.get(first).equals("legitimate-later-edit"),"completed prep never clears again");
            run(lane,()->r.builds.planRegister(section(253,100,Kind.ROOM,Policy.STRICT,spec(c(3,64,0),"glass"))));
            run(lane,()->r.floors.planRegister(tower(100),4));reject(lane,()->r.builds.planRegister(section(254,100,Kind.ROOM,Policy.STRICT,spec(c(3,72,0),"glass"))));
            run(lane,()->r.floors.planRegister(tower(100),-3));
            reject(lane,()->r.preparation.planRegisterExpansion(id(255),q.operation(),3));
            var extension=run(lane,()->r.preparation.planRegisterExpansion(id(255),q.operation(),4)).orElseThrow();
            ok(extension.delta().after().equals(new VerticalBand(56,75))&&extension.delta().cellCount()==16,"only newly adjacent lower/upper bands");
            reject(lane,()->r.preparation.planRegisterExpansion(id(256),q.operation(),4));
            ok(r.preparation.readyAt(c(3,64,0))&&!r.preparation.readyAt(c(3,72,0)),"old band ready during pending expansion");
            var unique=new HashSet<CellKey>();for(long n=0;n<extension.delta().cellCount();n++){
                var cell=extension.delta().cellAt(n);ok(unique.add(cell)&&parcel.footprint().contains(cell)&&(cell.y()<60||cell.y()>=71),"no old cell in delta");
                w.blocks.put(cell,cell.y()<64?"stone":"minecraft:air");
            }
            while(r.preparation.extension(id(255)).orElseThrow().cursor()==0)run(lane,()->r.preparation.planExpansionStep(id(255),w,ALLOW));
            lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(path))){ok(r.preparation.complete(q.operation())&&r.land.parcel(q.operation()).orElseThrow().equals(parcel),"old purchase geometry unchanged by later floor");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){
            ok(r.preparation.complete(q.operation())&&r.floors.range(tower(100)).highest()==4&&r.builds.claimAt(c(3,64,0)).isPresent(),"checkpoint band/cursor/floor/claim");
            ok(r.preparation.extension(id(255)).orElseThrow().cursor()==1,"extension cursor restores");var lane=r.enableRuntime(8);int guard=0;
            while(r.preparation.extension(id(255)).orElseThrow().cursor()<8){if(++guard>100)throw new AssertionError("extension deadline");run(lane,()->r.preparation.planExpansionStep(id(255),w,ALLOW));}
            long beforeBatch=r.sequence();ok(run(lane,()->r.preparation.planExpansionUnchangedBatch(id(255),32,w,ALLOW))==8&&r.sequence()==beforeBatch+1,"eight unchanged upper cells in one frame");
            ok(r.preparation.extension(id(255)).orElseThrow().complete(),"extension batch completed");
            ok(w.writes==16&&w.blocks.get(parcel.cellAt(0)).equals("legitimate-later-edit"),"eight new dirt writes; never clear old band");
            ok(r.preparation.coveredBand(q.operation()).orElseThrow().equals(new VerticalBand(56,75)),"coverage advances only after full delta");
            run(lane,()->r.builds.planRegister(section(254,100,Kind.ROOM,Policy.STRICT,spec(c(3,72,0),"glass"))));
            ok(run(lane,()->r.preparation.planRegisterExpansion(id(256),q.operation(),4)).isEmpty(),"no additional expansion once covered");
            int before=w.writes;run(lane,()->r.preparation.planExpansionStep(id(255),w,ALLOW));ok(w.writes==before,"extension idempotence");lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.preparation.extension(id(255)).orElseThrow().complete()&&r.builds.claimAt(c(3,72,0)).isPresent(),"extension suffix restores");}
        pass("registered floor span, stale quote, unloaded/protected cell, exact differencing, resume, upper/lower expansion, no terrain replay");
    }
    private static void scaffold(Path dir)throws Exception{
        Path path=dir.resolve("scaffold"),cp=dir.resolve("scaffold-cp");var w=new FoundationSuite.World();CellKey support=c(1,64,0),cancel=c(2,64,0),afterWrite=c(3,64,0);
        var s=new ScaffoldSupportRegistry.Spec(id(260),tower(100),support,"air","scaffold");
        var floor=section(261,100,Kind.SHELL,Policy.STRICT,spec(support,"stone"));
        ScaffoldSupportRegistry.Use u1,u2;
        try(var r=new SimulationRoot(new FileJournal(path))){
            setup(r,100,1,0,64,TEMPLATE);r.towers.start(HOST);var lane=r.enableRuntime(8);run(lane,()->r.builds.planRegister(floor));
            reject(lane,()->r.scaffolds.planRequest(s,id(320),(p,b)->false));u1=run(lane,()->r.scaffolds.planRequest(s,id(320),NEED));
            u2=run(lane,()->r.scaffolds.planJoin(s.id(),r.scaffolds.view(s.id()).orElseThrow().revision(),id(321),NEED));
            ok(r.scaffolds.view(s.id()).orElseThrow().users().size()==2,"shared independent support needs");
            var t=assign(r,322,floor,support);ok(step(r,lane,t,w,ALLOW).status()==Status.BLOCKED,"ordinary build cannot write through support claim");
            w.unloaded.add(support);ok(run(lane,()->r.scaffolds.planCreateStep(s.id(),w,ALLOW)).status()==Status.WAIT_UNLOADED,"no scaffold placed unloaded");w.unloaded.clear();
            for(int i=0;i<8&&r.scaffolds.view(s.id()).orElseThrow().state()!=ScaffoldSupportRegistry.State.SUPPORTED;i++)run(lane,()->r.scaffolds.planCreateStep(s.id(),w,ALLOW));
            ok(w.writes==1&&w.blocks.get(support).equals("scaffold")&&r.resources.fenced(support),"native-block-shaped port write then durable support fence");
            w.unloaded.add(support);ok(!run(lane,()->r.scaffolds.planRelease(u1,w,CLEAR)),"unloaded cannot release use");w.unloaded.clear();
            ok(!run(lane,()->r.scaffolds.planRelease(u1,w,OCCUPIED)),"actual body or return route blocks release");
            ok(run(lane,()->r.scaffolds.planRelease(u1,w,CLEAR)),"first builder clear");
            ok(!run(lane,()->r.scaffolds.planBeginRetirement(s.id(),w,CLEAR))&&r.resources.fenced(support),"second builder keeps shared support");
            lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(path))){ok(r.scaffolds.view(s.id()).orElseThrow().users().containsKey(u2.builder())&&r.resources.fenced(support),"support persists across restart");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){
            var lane=r.enableRuntime(8);ok(!run(lane,()->r.scaffolds.planRelease(u1,w,CLEAR)),"stale release rejected after checkpoint");
            ok(run(lane,()->r.scaffolds.planRelease(u2,w,CLEAR)),"last user clear");
            ok(!run(lane,()->r.scaffolds.planBeginRetirement(s.id(),w,OCCUPIED))&&r.resources.fenced(support),"zero users does not imply physical absence");
            w.unloaded.add(support);ok(!run(lane,()->r.scaffolds.planBeginRetirement(s.id(),w,CLEAR)),"unloaded does not prove clearance");w.unloaded.clear();
            ok(run(lane,()->r.scaffolds.planBeginRetirement(s.id(),w,CLEAR)),"retirement after explicit clearance");
            reject(lane,()->r.scaffolds.planJoin(s.id(),r.scaffolds.view(s.id()).orElseThrow().revision(),id(323),NEED));
            ok(run(lane,()->r.scaffolds.planRetireStep(s.id(),w,ALLOW,OCCUPIED)).status()==Status.BLOCKED,"renewed occupancy blocks retirement");
            w.blocks.put(support,"foreign-glass");int before=w.writes;ok(run(lane,()->r.scaffolds.planRetireStep(s.id(),w,ALLOW,CLEAR)).status()==Status.BLOCKED&&w.writes==before,"foreign block not removed");w.blocks.put(support,"scaffold");
            for(int i=0;i<8&&r.scaffolds.view(s.id()).orElseThrow().state()!=ScaffoldSupportRegistry.State.CLOSED;i++)run(lane,()->r.scaffolds.planRetireStep(s.id(),w,ALLOW,CLEAR));
            ok(r.scaffolds.activeAt(support).isEmpty()&&!r.resources.fenced(support)&&w.blocks.get(support).equals("air"),"retirement actual readback");
            finish(r,lane,assign(r,324,floor,support),w,ALLOW);ok(w.blocks.get(support).equals("stone"),"floor can proceed after safe support retirement");
            // User departs after durable attempt but before any write: same-boot live mandate can be cancelled.
            var q=new ScaffoldSupportRegistry.Spec(id(262),tower(100),cancel,"air","scaffold");var use=run(lane,()->r.scaffolds.planRequest(q,id(325),NEED));
            for(int i=0;i<3;i++)run(lane,()->r.scaffolds.planCreateStep(q.id(),w,ALLOW));
            ok(run(lane,()->r.scaffolds.planRelease(use,w,CLEAR)),"last user leaves pending support");before=w.writes;
            ok(run(lane,()->r.scaffolds.planCancelUnplaced(q.id(),w,CLEAR))&&w.writes==before,"cancel only same-boot unwritten attempt");
            ok(r.scaffolds.activeAt(cancel).isEmpty(),"cancel releases logical support reservation");
            // Last user departs after write but before final support confirmation: no second placement.
            var z=new ScaffoldSupportRegistry.Spec(id(263),tower(100),afterWrite,"air","scaffold");var uz=run(lane,()->r.scaffolds.planRequest(z,id(326),NEED));
            for(int i=0;i<4;i++)run(lane,()->r.scaffolds.planCreateStep(z.id(),w,ALLOW));
            ok(w.blocks.get(afterWrite).equals("scaffold"),"write completed but domain confirmation pending");
            run(lane,()->r.scaffolds.planRelease(uz,w,CLEAR));before=w.writes;
            ok(run(lane,()->r.scaffolds.planCreateStep(z.id(),w,ALLOW)).status()==Status.VERIFIED&&w.writes==before,"finish support receipt for safe cleanup even without users");
            ok(run(lane,()->r.scaffolds.planBeginRetirement(z.id(),w,CLEAR)),"can retire orphaned-but-verified support");
            lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.scaffolds.view(s.id()).orElseThrow().state()==ScaffoldSupportRegistry.State.CLOSED&&r.builds.summary(floor.id()).allSpecifiedCellsVerified(),"suffix safe retirement and floor persisted");}
        pass("JIT request, shared support, durable fence, unload, simulated clearance port, protected retirement and cancellation boundaries");
    }
    private static void orphanSupport(Path dir)throws Exception{
        var w=new FoundationSuite.World();Path path=dir.resolve("scaffold-orphan");var spec=new ScaffoldSupportRegistry.Spec(id(265),tower(100),c(2,64,0),"air","scaffold");
        ScaffoldSupportRegistry.Use use;
        try(var r=new SimulationRoot(new FileJournal(path))){
            setup(r,100,1,0,64,TEMPLATE);r.towers.start(HOST);var lane=r.enableRuntime(8);use=run(lane,()->r.scaffolds.planRequest(spec,id(400),NEED));
            for(int i=0;i<3;i++)run(lane,()->r.scaffolds.planCreateStep(spec.id(),w,ALLOW));
            ok(w.writes==0,"durable attempt, no world write");lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(path))){
            var lane=r.enableRuntime(8);run(lane,()->r.scaffolds.planRelease(use,w,CLEAR));
            ok(!run(lane,()->r.scaffolds.planCancelUnplaced(spec.id(),w,CLEAR))&&r.world.cellState(spec.cell()).orElseThrow().quarantined(),"old boot cannot cancel unknown attempt as if no write");
            ok(r.scaffolds.hasActive(spec.cell()),"unresolved support remains local claim");
            var c=r.world.cellState(spec.cell()).orElseThrow();var reconcile=new WorldMutationGateway.Reconciliation(new OperationId(id(266)),spec.cell(),spec.tower(),c.revision(),"air");
            ok(run(lane,()->r.world.planAdoptObserved(reconcile,w)).code()==WorldMutationGateway.Code.ACCEPTED,"explicit authorized reconciliation");
            ok(run(lane,()->r.scaffolds.planCancelUnplaced(spec.id(),w,CLEAR))&&!r.scaffolds.hasActive(spec.cell())&&w.writes==0,"resolved orphan closes without new placement");lane.stopAccepting();
        }
        pass("old-boot scaffold attempt quarantined, explicit reconciliation permits local cancellation without fake support");
    }
    private static void failedTakeover(boolean ambiguous)throws Exception{
        var disk=new FoundationSuite.Disk();var w=new FoundationSuite.World();var cell=c(1,65,0);
        var roof=section(270,100,Kind.SHELL,Policy.STRICT,spec(cell,"stone"));var room=section(271,100,Kind.ROOM,Policy.TAKE_PLANNED_SHELL,spec(cell,"air"));
        OperationId op;
        try(var r=new SimulationRoot(disk)){
            setup(r,100,1,0,64,TEMPLATE);r.towers.start(HOST);var lane=r.enableRuntime(8);run(lane,()->r.builds.planRegister(roof));var token=assign(r,330,roof,cell);
            step(r,lane,token,w,ALLOW);step(r,lane,token,w,ALLOW);op=r.builds.task(roof.id(),cell).orElseThrow().work().operation();
            disk.failOn=disk.calls+1;disk.ambiguous=ambiguous;var t=lane.submit(()->r.builds.planRegister(room)).orElseThrow();drain(lane);
            ok(t.state()==AsyncCommandLane.State.UNKNOWN&&!r.healthy()&&w.writes==0,"unknown takeover no published success");lane.stopAccepting();
        }
        disk.failOn=-1;try(var r=new SimulationRoot(disk)){
            ok(r.builds.claimAt(cell).orElseThrow().section().equals(ambiguous?room.id():roof.id()),"claim recovered atomically");
            ok(r.world.operation(op).orElseThrow().phase()==(ambiguous?WorldMutationGateway.Phase.SUPERSEDED:WorldMutationGateway.Phase.PREPARED),"matching world mandate recovered");
        }
        pass("atomic takeover fault, persisted despite lost ACK="+ambiguous);
    }
    private static void historicalCompatibility(Path dir)throws Exception{
        for(String kind:List.of("journal","checkpoint")){
            Path copy=dir.resolve("old-"+kind);Files.copy(Path.of("VERIFIERING/compatibility/i03b-land-v1-"+kind+".bin"),copy);
            UUID oldParcel=new UUID(808,4);TowerId t=new TowerId(new UUID(808,2));Actor owner=new Actor(new UUID(808,1),false);
            try(var r=new SimulationRoot(new FileJournal(copy))){
                var p=r.land.parcel(oldParcel).orElseThrow();ok(p.quote().floorRevision()==0&&p.lowestFloor()==0&&p.highestFloor()==0&&p.band().equals(new VerticalBand(62,67)),"old land v1 restored exactly");
                ok(r.treasury.account(t).orElseThrow().contents().value()==4000&&r.preparation.cursor(oldParcel)==0,"old payment retained, no invented prep");
                var lane=r.enableRuntime(8);long seq=r.sequence();run(lane,()->r.land.planPurchase(owner,p.quote()));ok(r.sequence()==seq,"old purchase duplicate not recharged");
                run(lane,()->r.floors.planRegister(t,1));var newer=new LandPurchases.Quote(new UUID(808,5),t,owner.player(),1,1,4,4,1000,"new-v2",1);
                var newParcel=run(lane,()->r.land.planPurchase(owner,newer));ok(newParcel.band().equals(new VerticalBand(62,69)),"v2 suffix on historical source");lane.stopAccepting();
            }
            try(var r=new SimulationRoot(new FileJournal(copy))){ok(r.land.parcel(oldParcel).orElseThrow().band().equals(new VerticalBand(62,67))&&r.treasury.account(t).orElseThrow().contents().value()==3000,"old purchase immutable after new floor/suffix");}
        }
        pass("actual I0.3b v1 file and checkpoint fixtures, additive migration and v2 suffix");
    }
    private record StressResult(Map<CellKey,String> blocks,int writes,int verified){}
    private static StressResult stressRun(Path dir,boolean delayed)throws Exception{
        var w=new FoundationSuite.World();var sections=new ArrayList<Section>();var tokens=new HashMap<UUID,BuildAssignments.Token>();
        int count=0;Path path=dir.resolve("stress-"+delayed);
        try(var r=new SimulationRoot(new FileJournal(path))){
            for(int t=0;t<5;t++)setup(r,500+t,50+t,t*40,64+t*3,new Template(16,5,5,10));r.towers.start(HOST);
            var lane=r.enableRuntime(16);
            for(int t=0;t<5;t++)for(int batch=0;batch<2;batch++){
                var cells=new ArrayList<Spec>();for(int i=0;i<16;i++){
                    var cell=c(t*40+i,64+t*3,batch);cells.add(spec(cell,"stone"));if(i%4==0)w.blocks.put(cell,"stone");
                    if(delayed&&t==0)w.unloaded.add(cell);
                }
                var s=new Section(id(600+t*2+batch),tower(500+t),Kind.SHELL,Policy.STRICT,cells);sections.add(s);run(lane,()->r.builds.planRegister(s));
            }
            long seqBefore=r.sequence();int round=0;boolean rejoined=!delayed;
            while(count<160){
                if(++round>200)throw new AssertionError("stress deadline");
                for(Section s:sections){
                    var pending=r.builds.pending(s.id());if(pending.isEmpty())continue;
                    var task=pending.getFirst();var token=tokens.computeIfAbsent(s.id(),k->r.buildAssignments.assign(s.id(),s.tower(),s.id(),task.spec().cell(),1000).orElseThrow());
                    var result=step(r,lane,token,w,ALLOW);
                    if(result.status()==Status.VERIFIED){tokens.remove(s.id());count++;}
                    else ok(result.status()==Status.PROGRESS||result.status()==Status.WAIT_UNLOADED,"stress safe progress "+result);
                }
                if(!rejoined&&count==128){
                    ok(sections.stream().filter(s->s.tower().equals(tower(500))).allMatch(s->r.builds.summary(s.id()).pending()==16),"other four towers finished before rejoin, delayed tower unchanged");
                    ok(w.writes==96,"only other towers actually wrote");w.unloaded.clear();w.generation++;rejoined=true;
                }
            }
            ok(w.writes==120,"exactly one write per differing block");ok(r.sequence()-seqBefore==680,"measured work transaction count; changed=5, unchanged=2 per task");lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(path))){ok(sections.stream().allMatch(s->r.builds.summary(s.id()).allSpecifiedCellsVerified()),"all stress results restored");}
        return new StressResult(Map.copyOf(w.blocks),w.writes,count);
    }
    private static void stress(Path dir)throws Exception{
        var loaded=stressRun(dir,false);var delayed=stressRun(dir,true);
        ok(loaded.equals(delayed),"same converged block state and number of actual fixture writes after rejoin; NOT same-time Minecraft parity");
        pass("five towers, 160 cells per run, loaded vs delayed simulated world, 120 writes and 680 work frames each, identical converged state");
    }
    private static final ScaffoldSupportRegistry.FloorProof FLOOR_PROOF=(support,floor,observation)->true;
    private static Step floorStep(SimulationRoot r,AsyncCommandLane lane,BuildAssignments.Token t,FoundationSuite.World w,ScaffoldSupportRegistry.FloorProof proof)throws Exception{
        return run(lane,()->r.buildExecutor.planStep(t,w,ALLOW,proof));
    }
    private static ScaffoldSupportRegistry.Use createSupport(SimulationRoot r,AsyncCommandLane lane,FoundationSuite.World w,ScaffoldSupportRegistry.Spec s,long builder)throws Exception{
        var u=run(lane,()->r.scaffolds.planRequest(s,id(builder),NEED));
        for(int i=0;i<8&&r.scaffolds.view(s.id()).orElseThrow().state()!=ScaffoldSupportRegistry.State.SUPPORTED;i++)run(lane,()->r.scaffolds.planCreateStep(s.id(),w,ALLOW));
        ok(r.scaffolds.view(s.id()).orElseThrow().state()==ScaffoldSupportRegistry.State.SUPPORTED&&r.resources.fenced(s.cell()),"support created with fence");return u;
    }
    private static void occupiedFloorHandoff(Path dir)throws Exception{
        var w=new FoundationSuite.World();var cell=c(1,64,0);var other=c(41,90,0);Path file=dir.resolve("occupied-handoff"),cp=dir.resolve("occupied-handoff-cp");
        var s=new ScaffoldSupportRegistry.Spec(id(500),tower(100),cell,"air","scaffold");var floor=section(501,100,Kind.SHELL,Policy.STRICT,spec(cell,"stone"));var remote=section(502,101,Kind.ROOM,Policy.STRICT,spec(other,"glass"));
        ScaffoldSupportRegistry.Use a,b;OperationId op;
        try(var r=new SimulationRoot(new FileJournal(file))){
            setup(r,100,1,0,64,TEMPLATE);setup(r,101,2,40,90,TEMPLATE);r.towers.start(HOST);var lane=r.enableRuntime(8);run(lane,()->r.builds.planRegister(floor));run(lane,()->r.builds.planRegister(remote));
            a=createSupport(r,lane,w,s,510);b=run(lane,()->r.scaffolds.planJoin(s.id(),r.scaffolds.view(s.id()).orElseThrow().revision(),id(511),NEED));var token=assign(r,512,floor,cell);
            int before=w.writes;ok(step(r,lane,token,w,ALLOW).status()==Status.BLOCKED,"ordinary builder proof insufficient");
            ok(floorStep(r,lane,token,w,FLOOR_PROOF).reason().equals("FLOOR_HANDOFF_STARTED"),"occupied support may enter dedicated handoff");
            ok(r.resources.fenced(cell)&&r.scaffolds.view(s.id()).orElseThrow().users().size()==2&&w.writes==before,"no air gap or dropped users");
            reject(lane,()->r.resources.planReleaseVerifiedFence(cell,r.resources.fenceAuthority(cell).orElseThrow()));
            reject(lane,()->r.scaffolds.planJoin(s.id(),r.scaffolds.view(s.id()).orElseThrow().revision(),id(513),NEED));
            reject(lane,()->r.builds.planCancelPending(floor.id(),floor.tower(),List.of(cell)));
            ok(!run(lane,()->r.scaffolds.planBeginRetirement(s.id(),w,CLEAR)),"ordinary retirement forbidden during handoff");
            var state=r.world.cellState(cell).orElseThrow();var foreign=new MutationIntent(new OperationId(id(515)),floor.tower(),cell,state.revision(),"scaffold","air");
            ok(run(lane,()->r.world.planStage(foreign)).code()!=WorldMutationGateway.Code.ACCEPTED,"unrelated raw write cannot stage across scaffold fence");
            floorStep(r,lane,token,w,FLOOR_PROOF);op=r.world.activeOperation(cell).orElseThrow();
            ok(run(lane,()->r.world.planAdvance(op,w)).reason().equals("DOMAIN_COORDINATOR_REQUIRED"),"raw advance cannot borrow floor authority");
            floorStep(r,lane,token,w,FLOOR_PROOF);w.unloaded.add(cell);w.generation++;
            ok(floorStep(r,lane,token,w,FLOOR_PROOF).status()==Status.WAIT_UNLOADED&&r.resources.fenced(cell)&&w.writes==before,"unloaded support never replaced or released");
            finish(r,lane,assign(r,516,remote,other),w,ALLOW);ok(w.writes==before+1,"other tower unaffected");
            w.unloaded.remove(cell);w.generation++;ok(floorStep(r,lane,token,w,FLOOR_PROOF).reason().equals("STALE_OR_UNLOADED_NO_WRITE"),"old attempt cannot write on new observation generation");
            floorStep(r,lane,token,w,FLOOR_PROOF);var calls=new int[]{0};
            floorStep(r,lane,token,w,(v,t,o)->++calls[0]==1);
            ok(w.writes==before+1&&w.blocks.get(cell).equals("scaffold")&&r.resources.fenced(cell),"fresh compareWrite proof can refuse even after initial proof");
            floorStep(r,lane,token,w,FLOOR_PROOF);floorStep(r,lane,token,w,FLOOR_PROOF);
            ok(w.writes==before+2&&w.blocks.get(cell).equals("stone")&&r.world.operation(op).orElseThrow().phase()==WorldMutationGateway.Phase.VERIFIED,"direct one-write scaffold to floor, no intermediate air");
            ok(r.builds.summary(floor.id()).pending()==1&&r.resources.fenced(cell),"durable world receipt not yet domain completion");lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.scaffolds.view(s.id()).orElseThrow().handoffEpoch()==1&&r.scaffolds.view(s.id()).orElseThrow().users().size()==2,"handoff and uses reopen");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){
            var lane=r.enableRuntime(8);var token=assign(r,517,floor,cell);int before=w.writes;
            ok(floorStep(r,lane,token,w,(v,t,o)->false).status()==Status.BLOCKED,"no old proof after checkpoint");
            ok(floorStep(r,lane,token,w,FLOOR_PROOF).status()==Status.VERIFIED&&r.builds.summary(floor.id()).allSpecifiedCellsVerified(),"fresh readback commits floor and permanent support together");
            ok(w.writes==before&&r.scaffolds.view(s.id()).orElseThrow().state()==ScaffoldSupportRegistry.State.PERMANENT&&r.resources.fenced(cell),"no rewrite; fence retained with active uses");
            ok(!run(lane,()->r.scaffolds.planClosePermanent(s.id(),w,CLEAR)),"cannot close with users");
            ok(run(lane,()->r.scaffolds.planRelease(a,w,CLEAR)),"first use released");w.unloaded.add(cell);
            ok(!run(lane,()->r.scaffolds.planRelease(b,w,CLEAR)),"unloaded second user retained");w.unloaded.clear();
            ok(run(lane,()->r.scaffolds.planRelease(b,w,CLEAR))&&!run(lane,()->r.scaffolds.planClosePermanent(s.id(),w,OCCUPIED)),"last lease does not prove all-clear");
            ok(run(lane,()->r.scaffolds.planClosePermanent(s.id(),w,CLEAR)),"close verified permanent obligation");
            ok(w.writes==before&&w.blocks.get(cell).equals("stone")&&!r.resources.fenced(cell)&&!r.scaffolds.hasActive(cell),"closure never mines the floor");
            ok(run(lane,()->r.scaffolds.planRetireStep(s.id(),w,ALLOW,CLEAR)).status()==Status.BLOCKED,"old retirement cannot remove permanent floor");
            reject(lane,()->r.scaffolds.planRequest(new ScaffoldSupportRegistry.Spec(id(518),floor.tower(),cell,"air","scaffold"),id(519),NEED));lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.scaffolds.view(s.id()).orElseThrow().state()==ScaffoldSupportRegistry.State.CLOSED&&r.builds.summary(floor.id()).allSpecifiedCellsVerified(),"final closure persists");}
        pass("occupied floor handoff, two independent uses, raw bypass, local unload/other tower, fresh compareWrite, checkpoint and no destructive cleanup");
    }
    private static void orphanFloorHandoff(boolean writeHappened,boolean durable)throws Exception{
        var disk=new FoundationSuite.Disk();var w=new FoundationSuite.World();var cell=c(1,64,0);var s=new ScaffoldSupportRegistry.Spec(id(530),tower(100),cell,"air","scaffold");var floor=section(531,100,Kind.SHELL,Policy.STRICT,spec(cell,"stone"));
        OperationId old;ScaffoldSupportRegistry.Use use;
        try(var r=new SimulationRoot(disk)){
            setup(r,100,1,0,64,TEMPLATE);r.towers.start(HOST);var lane=r.enableRuntime(8);run(lane,()->r.builds.planRegister(floor));use=createSupport(r,lane,w,s,532);var t=assign(r,533,floor,cell);
            floorStep(r,lane,t,w,FLOOR_PROOF);floorStep(r,lane,t,w,FLOOR_PROOF);old=r.world.activeOperation(cell).orElseThrow();floorStep(r,lane,t,w,FLOOR_PROOF);
            if(writeHappened){disk.failOn=disk.calls+1;disk.ambiguous=durable;var ticket=lane.submit(()->r.buildExecutor.planStep(t,w,ALLOW,FLOOR_PROOF)).orElseThrow();drain(lane);ok(ticket.state()==AsyncCommandLane.State.UNKNOWN&&w.blocks.get(cell).equals("stone"),"physical replacement with lost ACK");}
            lane.stopAccepting();
        }
        disk.failOn=-1;
        try(var r=new SimulationRoot(disk)){
            var lane=r.enableRuntime(8);var t=assign(r,534,floor,cell);int before=w.writes;
            ok(r.resources.fenced(cell)&&r.scaffolds.view(s.id()).orElseThrow().users().containsKey(use.builder()),"occupancy survives lost attempt/ACK");
            var result=floorStep(r,lane,t,w,FLOOR_PROOF);
            if(durable){ok(result.status()==Status.VERIFIED,"durable verified write completes after current readback");}
            else{
                ok(result.status()==Status.BLOCKED&&r.world.cellState(cell).orElseThrow().quarantined(),"old attempt quarantined, no repeated write");
                ok(!run(lane,()->r.buildExecutor.planRecoverFloor(t,1,w,(v,f,o)->false)),"unverified provenance does not reconcile");
                w.unloaded.add(cell);ok(!run(lane,()->r.buildExecutor.planRecoverFloor(t,1,w,(v,f,o)->true)),"unavailable cannot reconcile");w.unloaded.clear();
                var actual=w.blocks.get(cell);w.blocks.put(cell,"foreign-inventory");ok(!run(lane,()->r.buildExecutor.planRecoverFloor(t,1,w,(v,f,o)->true)),"foreign block never adopted as support/floor");w.blocks.put(cell,actual);
                ok(run(lane,()->r.buildExecutor.planRecoverFloor(t,1,w,(v,f,o)->true)),"explicit verified reconciliation");
                ok(r.world.operation(old).orElseThrow().phase()==WorldMutationGateway.Phase.QUARANTINED&&w.writes==before,"no fabricated old write receipt");
                if(!writeHappened){
                    var next=assign(r,535,floor,cell);floorStep(r,lane,next,w,FLOOR_PROOF);ok(r.scaffolds.view(s.id()).orElseThrow().handoffEpoch()==2,"fresh epoch for support retry");
                    ok(!run(lane,()->r.buildExecutor.planRecoverFloor(next,1,w,(v,f,o)->true)),"stale recovery generation denied");floorStep(r,lane,next,w,FLOOR_PROOF);
                    ok(!r.world.activeOperation(cell).orElseThrow().equals(old),"never reuse terminal operation ID");
                    for(int i=0;i<6&&r.builds.summary(floor.id()).pending()>0;i++)floorStep(r,lane,next,w,FLOOR_PROOF);
                    ok(w.writes==before+1,"retry writes once");
                }
            }
            ok(r.builds.summary(floor.id()).allSpecifiedCellsVerified()&&r.resources.fenced(cell),"verified floor with retained physical obligation");
            run(lane,()->r.scaffolds.planRelease(use,w,CLEAR));w.blocks.put(cell,"foreign-player-edit");int writes=w.writes;
            ok(!run(lane,()->r.scaffolds.planClosePermanent(s.id(),w,CLEAR)),"damaged floor not mistaken for intact");
            ok(!run(lane,()->r.scaffolds.planCloseDamagedPermanent(s.id(),w,OCCUPIED)),"damage cannot clear actual occupancy");
            ok(run(lane,()->r.scaffolds.planCloseDamagedPermanent(s.id(),w,CLEAR)),"damaged permanent floor hands off to damage owner after clearance");
            ok(w.writes==writes&&w.blocks.get(cell).equals("foreign-player-edit")&&!r.resources.fenced(cell)&&r.builds.claimAt(cell).orElseThrow().spec().target().equals("stone"),"foreign edit untouched, design preserved");lane.stopAccepting();
        }
        pass("handoff attempt recovery, write="+writeHappened+", durable="+durable+", no old receipt replay and damaged floor clearance");
    }
    private static void scaffoldMigration(Path dir)throws Exception{
        Path copy=dir.resolve("legacy-i08b-scaffold");Files.copy(Path.of("VERIFIERING/compatibility/i08b-scaffold-checkpoint.bin"),copy);
        var support=new UUID(922,2);var section=new UUID(922,1);var cell=new CellKey("world",33,65,1);var tower=new TowerId(new UUID(905,1));var w=new FoundationSuite.World();w.blocks.put(cell,"scaffold");
        try(var r=new SimulationRoot(new FileJournal(copy))){
            var v=r.scaffolds.view(support).orElseThrow();ok(v.state()==ScaffoldSupportRegistry.State.SUPPORTED&&v.handoffEpoch()==0&&v.users().size()==1&&r.resources.fenced(cell),"old ten-field scaffold checkpoint with active use restored");
            ok(r.scaffolds.activeCount()==1&&r.scaffolds.nextActive(null).orElseThrow().equals(support),"new active index derived from old schema");
            var lane=r.enableRuntime(8);var token=r.buildAssignments.assign(id(540),tower,section,cell,100).orElseThrow();
            for(int i=0;i<8&&r.builds.summary(section).pending()>0;i++)floorStep(r,lane,token,w,FLOOR_PROOF);
            ok(r.scaffolds.view(support).orElseThrow().handoffEpoch()==1&&r.builds.summary(section).allSpecifiedCellsVerified()&&w.writes==1,"legacy support can take new handoff path");
            run(lane,()->r.scaffolds.planRelease(v.users().values().iterator().next(),w,CLEAR));ok(run(lane,()->r.scaffolds.planClosePermanent(support,w,CLEAR)),"new suffix closes legacy support without deleting floor");lane.stopAccepting();
        }
        try(var r=new SimulationRoot(new FileJournal(copy))){ok(r.scaffolds.view(support).orElseThrow().state()==ScaffoldSupportRegistry.State.CLOSED&&r.scaffolds.activeCount()==0&&r.builds.summary(section).allSpecifiedCellsVerified(),"new suffix restored over original I0.8b checkpoint");}
        pass("actual unmodified I0.8b checkpoint with occupied support, epoch migration and new suffix");
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("sbt-construction-");try{overlapsAndManual(dir);dependenciesAndUnloading(dir);floorAndPreparation(dir);scaffold(dir);orphanSupport(dir);failedTakeover(false);failedTakeover(true);historicalCompatibility(dir);stress(dir);occupiedFloorHandoff(dir);orphanFloorHandoff(false,false);orphanFloorHandoff(true,false);orphanFloorHandoff(true,true);scaffoldMigration(dir);}
        finally{try(var paths=Files.walk(dir)){for(var p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
        System.out.printf("CONSTRUCTION_JVM_PASS %d checks / %d groups%n",checks,groups);
    }
}
