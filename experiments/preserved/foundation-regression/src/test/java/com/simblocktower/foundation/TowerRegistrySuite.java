package com.simblocktower.foundation;

import com.simblocktower.foundation.calendar.GameCalendar;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.TowerRegistry;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.tower.TowerRegistry.CoreStatus;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerGeometry;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Tests the actual new headless production register, not a separate reference model. */
public final class TowerRegistrySuite {
    private static int checks,groups;
    private static final UUID SAVE=new UUID(5,10);
    private static final Actor HOST=new Actor(new UUID(3,1),true);
    private static UUID id(long n){return new UUID(4,n);}
    private static Actor player(long n){return new Actor(id(n),false);}
    private static TowerId tower(long n){return new TowerId(id(n));}
    private static final Template TEMPLATE=new Template(11,18,5,12); // arbitrary fixture, not gameplay default
    private static final HeightLimits LIMITS=new HeightLimits(-64,320);
    private static Placement place(String dim,int x,int y,int z,Facing f){return new Placement(new CellKey(dim,x,y,z),f,TEMPLATE,LIMITS);}
    private static Placement place(int x,int y){return place("world",x,y,0,Facing.NORTH);}
    private static void ok(boolean b,String label){checks++;if(!b)throw new AssertionError(label);}
    private static void reject(Throwing action,String label)throws Exception{
        boolean no=false;try{action.run();}catch(IllegalArgumentException|IllegalStateException|ArithmeticException e){no=true;}ok(no,label);
    }
    @FunctionalInterface private interface Throwing{void run()throws Exception;}
    private static void pass(String s){groups++;System.out.println("PASS_JVM_I03 "+s);}
    private static SimulationRoot root(Path p)throws Exception{return new SimulationRoot(new FileJournal(p),new Random(53),SAVE);}
    private static void issue(TowerRegistry t,long core,long player){ok(t.issue(HOST,id(core),id(player)),"issue");}
    private static void register(TowerRegistry t,long core,long player,int x,int y){ok(t.place(player(player),id(core),0,"Tower "+core,place(x,y)),"register");}
    private static long membership(TowerRegistry t,long player){return t.membership(id(player)).orElseThrow().generation();}
    private static void lifecycle(Path dir)throws Exception{
        Path p=dir.resolve("lifecycle"),compact=dir.resolve("lifecycle-checkpoint");
        try(var r=root(p)){
            var t=r.towers;
            ok(!t.state().started()&&!t.state().autostart(),"initial safe default");
            reject(()->t.issue(player(1),id(100),id(1)),"host required");
            issue(t,100,1);issue(t,101,2);issue(t,102,3);
            ok(!t.issue(HOST,id(100),id(1)),"duplicate issue");
            reject(()->t.issue(HOST,id(100),id(2)),"same ID other recipient");
            reject(()->t.place(player(2),id(100),0,"stolen",place(0,64)),"wrong holder");
            register(t,100,1,0,64);
            ok(t.activeTowers().isEmpty()&&t.status(id(100))==CoreStatus.PROVISIONAL,"no premature activation");
            ok(t.administrator(tower(100)).orElseThrow().equals(id(1)),"founder admin");
            reject(()->t.place(player(2),id(101),0,"overlap",place(3,100)),"global horizontal collision at different F0");
            ok(t.place(player(1),id(100),1,"renamed",place(40,70)),"provisional move");
            ok(t.ownerAt(new CellKey("world",0,64,0)).isEmpty(),"old claim released");
            reject(()->t.place(player(1),id(100),1,"stale",place(10,64)),"old Core revision rejected");
            register(t,101,2,0,-20);
            ok(t.unplace(player(1),id(100),2),"unplace prestart");
            ok(t.membership(id(1)).isEmpty()&&t.status(id(100))==CoreStatus.ISSUED,"provisional membership released");
            ok(t.place(player(1),id(100),3,"moved again",place(60,100)),"same identity after re-placement");
            ok(t.start(HOST),"first start");long seq=r.sequence();
            ok(!t.start(HOST)&&r.sequence()==seq,"idempotent start");
            ok(t.activeTowers().size()==2&&t.status(id(102))==CoreStatus.INVALIDATED,"invalidate only unplaced prestart");
            reject(()->t.place(player(3),id(102),0,"invalid",place(100,64)),"expired Core denied");
            reject(()->t.unplace(player(1),id(100),4),"active Core cannot move");
            issue(t,103,3);register(t,103,3,100,45);
            ok(t.status(id(103))==CoreStatus.ACTIVE&&t.activeTowers().size()==3,"poststart immediately active");
            issue(t,104,4);ok(t.status(id(104))==CoreStatus.ISSUED,"poststart unplaced still valid");
            r.exportCheckpoint(compact);
        }
        for(Path candidate:List.of(p,compact))try(var r=root(candidate)){
            var t=r.towers;ok(t.activeTowers().size()==3&&t.state().started(),"reopen same towers");
            ok(t.core(id(100)).orElseThrow().placement().origin().y()==100,"independent persisted F0");
            ok(t.status(id(102))==CoreStatus.INVALIDATED&&t.status(id(104))==CoreStatus.ISSUED,"issue phase preserved");
            register(t,104,4,160,80);ok(t.activeTowers().size()==4,"continued suffix");
        }
        pass("manual Start, provisional move/unplace, duplicate IDs, global land conflict, poststart Core, disk and checkpoint");
    }
    private static void automaticAndRace()throws Exception{
        var d=new FoundationSuite.Disk();var r=new SimulationRoot(d,new Random(55));var t=r.towers;
        try{
            ok(t.autostart(HOST,true)&&!t.state().started(),"no zero-Core autostart");
            issue(t,200,10);issue(t,201,11);register(t,200,10,0,64);
            ok(!t.state().started(),"wait all issued");
            var lane=r.enableRuntime(8);
            var a=lane.submit(()->t.planPlace(player(11),id(201),0,"last",place(50,80))).orElseThrow();
            var b=lane.submit(()->t.planPlace(player(11),id(201),0,"duplicate",place(80,80))).orElseThrow();
            waitFor(lane,a);waitFor(lane,b);
            ok(a.value()&&b.state()==AsyncCommandLane.State.REJECTED,"concurrent stale registration loses");
            ok(t.state().started()&&t.activeTowers().size()==2,"atomic last placement and autostart");
            ok(d.frames.getLast().events().stream().anyMatch(e->e.kind().equals("tower.start.v1")),"Start in same transaction");
            lane.stopAccepting();
        }finally{r.close();}
        try(var reopened=new SimulationRoot(d)){
            ok(reopened.towers.state().started()&&reopened.towers.activeTowers().size()==2,"autostart persisted once");
        }
        pass("autostart gate and two queued registrations against same Core");
    }
    private static void waitFor(AsyncCommandLane lane,AsyncCommandLane.Ticket<?> t)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(5);
        while(t.state()==AsyncCommandLane.State.PERSISTING||t.state()==AsyncCommandLane.State.QUEUED){lane.pump();if(System.nanoTime()>deadline)throw new AssertionError("deadline");Thread.sleep(1);}
    }
    private static void membershipAndRace(Path dir)throws Exception{
        Path p=dir.resolve("membership"),compact=dir.resolve("members-checkpoint");
        long oldGeneration;
        try(var r=root(p)){
            var t=r.towers;issue(t,300,20);issue(t,301,21);register(t,300,20,0,64);register(t,301,21,50,64);t.start(HOST);
            long application=t.apply(player(22),tower(300));
            reject(()->t.accept(HOST,id(22),tower(300),application),"server host not tower admin");
            long other=t.apply(player(22),tower(301));
            ok(!t.accept(player(20),id(22),tower(300),application),"replaced application stale");
            ok(t.accept(player(21),id(22),tower(301),other),"admit to tower");
            reject(()->t.apply(player(22),tower(300)),"one membership");
            oldGeneration=membership(t,22);
            ok(t.expel(player(21),id(22),oldGeneration),"expel");
            long reapply=t.apply(player(22),tower(301));ok(t.accept(player(21),id(22),tower(301),reapply),"readmit");
            ok(!t.leave(player(22),oldGeneration),"old membership generation denied");
            ok(t.leave(player(21),membership(t,21)),"admin leaves");
            ok(t.administrator(tower(301)).orElseThrow().equals(id(22)),"remaining member even without online state");
            ok(t.leave(player(22),membership(t,22)),"last admin leaves");
            ok(t.administrator(tower(301)).isEmpty()&&t.status(id(301))==CoreStatus.ACTIVE,"orphan tower active");
            long first=t.apply(player(23),tower(301)),second=t.apply(player(24),tower(301));
            var lane=r.enableRuntime(8);
            var a=lane.submit(()->t.planAccept(player(23),id(23),tower(301),first)).orElseThrow();
            var b=lane.submit(()->t.planAccept(player(24),id(24),tower(301),second)).orElseThrow();
            waitFor(lane,a);waitFor(lane,b);
            ok(a.value()&&b.state()==AsyncCommandLane.State.REJECTED,"exactly one adminless takeover");
            ok(t.administrator(tower(301)).orElseThrow().equals(id(23))&&t.membership(id(24)).isEmpty(),"one successor");
            lane.stopAccepting();
        }
        try(var r=root(p)){ok(r.towers.administrator(tower(301)).orElseThrow().equals(id(23)),"successor persisted");r.exportCheckpoint(compact);}
        try(var r=root(compact)){var t=r.towers;ok(t.administrator(tower(301)).orElseThrow().equals(id(23)),"successor checkpoint");ok(t.application(id(24)).isPresent(),"pending application checkpoint");ok(!t.leave(player(22),oldGeneration),"old generation still denied");}
        pass("member authority, one-tower rule, stale generations, offline succession and atomic adminless race");
    }
    private static void faults()throws Exception{
        for(boolean ambiguous:List.of(false,true)){
            var d=new FoundationSuite.Disk();var r=new SimulationRoot(d);var t=r.towers;issue(t,400,30);t.autostart(HOST,true);
            d.failOn=d.calls+1;d.ambiguous=ambiguous;
            reject(()->t.place(player(30),id(400),0,"failure",place(0,64)),"fault no successful response");
            ok(!r.healthy(),"fenced");r.close();
            try(var reopened=new SimulationRoot(d)){
                var after=reopened.towers;ok(after.state().started()==ambiguous,"atomic Start recovery");
                ok(after.membership(id(30)).isPresent()==ambiguous,"membership and Core atomic");
                if(!ambiguous)register(after,400,30,0,64);
                ok(after.activeTowers().size()==1,"one tower only");
            }
        }
        pass("failed and ambiguous placement/Start transaction recovery");
    }
    private static void identityAndCompatibility(Path dir)throws Exception{
        Path p=dir.resolve("identity"),cp=dir.resolve("identity-cp");
        try(var r=root(p)){ok(r.saveIdentity.identity().orElseThrow().equals(SAVE),"bound save");r.exportCheckpoint(cp);}
        for(Path f:List.of(p,cp)){
            byte[] before=Files.readAllBytes(f);
            reject(()->{try(var ignored=new SimulationRoot(new FileJournal(f),new Random(1),id(999))){}},"wrong save rejected");
            reject(()->{try(var ignored=new SimulationRoot(new FileJournal(f))){}},"bound save cannot open unbound");
            ok(Arrays.equals(before,Files.readAllBytes(f)),"wrong world does not append boot");
            try(var r=root(f)){ok(r.saveIdentity.identity().orElseThrow().equals(SAVE),"same save accepted");}
        }
        Path old=dir.resolve("old-checkpoint");Files.copy(Path.of("VERIFIERING/compatibility/i02d-checkpoint.bin"),old);
        try(var r=new SimulationRoot(new FileJournal(old))){
            ok(r.scheduler.entry(new OperationId(new UUID(42,1))).orElseThrow().job().kind().equals("legacy-fixture"),"real I0.2d checkpoint preserved");
            ok(r.towers.activeTowers().isEmpty()&&!r.towers.state().started()&&r.saveIdentity.identity().isEmpty(),"only new modules empty");
            issue(r.towers,500,40);register(r.towers,500,40,0,64);
        }
        try(var r=new SimulationRoot(new FileJournal(old))){ok(r.towers.status(id(500))==CoreStatus.PROVISIONAL,"new module suffix on old checkpoint");}
        reject(()->{try(var ignored=root(old)){}},"no silent bind of existing unbound journal");
        pass("explicit save identity binding, no cross-save boot, actual old checkpoint + new module suffix");
    }
    private static void geometryAndCalendar()throws Exception{
        for(Facing facing:Facing.values())for(int y=-40;y<=280;y+=5){
            Placement p=place("world",-300,y,500,facing);
            for(int x=0;x<TEMPLATE.width();x++)for(int z=0;z<TEMPLATE.depth();z++)ok(p.footprint().contains(p.local(x,0,z)),"transform within footprint");
            ok(p.floorY(2)==y+10&&p.floorY(-2)==y-10,"floor transform");
            long f=p.highestMonumentFloor().orElseThrow();ok(y+f*5+12<=320&&y+(f+1)*5+12>320,"monument bounds");
            ok(p.aboveGroundFloors()==(320-y)/5&&p.missingBlocksFor100()==Math.max(0,500-(320-y)),"height probe");
        }
        ok(!place(0,64).footprint().intersects(place("other",0,64,0,Facing.NORTH).footprint()),"dimension isolated");
        ok(TowerGeometry.preparationBand(place(0,64),-1,2).equals(new VerticalBand(54,80)),"proposed one floor band incl. next plane");
        ok(TowerGeometry.preparationBand(place(0,-64),0,0).minY()==-64,"world bottom clamp");
        reject(()->place(0,319),"F0 cannot fit");reject(()->place(Integer.MAX_VALUE,64),"coordinate overflow");
        var a=new GameCalendar.Anchor(10_000);
        ok(a.display(10_000).equals(LocalDateTime.of(1994,1,1,6,0)),"start Saturday 1994");
        ok(a.display(34_000).equals(LocalDateTime.of(1994,1,2,6,0)),"day");
        ok(a.display(11_000).equals(LocalDateTime.of(1994,1,1,7,0)),"hour");
        ok(a.display(9_999).equals(LocalDateTime.of(1994,1,1,5,59,56,400_000_000)),"negative tick mapping");
        for(int mask=0;mask<64;mask++){
            var p1=new GameCalendar.Participant((mask&1)!=0,(mask&2)!=0,(mask&4)!=0);
            var p2=new GameCalendar.Participant((mask&8)!=0,(mask&16)!=0,(mask&32)!=0);
            boolean any=(p1.active()&&p1.online())||(p2.active()&&p2.online());
            boolean awake=(p1.active()&&p1.online()&&!p1.sleeping())||(p2.active()&&p2.online()&&!p2.sleeping());
            ok(GameCalendar.allParticipantsSleeping(List.of(p1,p2))==(any&&!awake),"sleep participant truth table");
        }
        ok(GameCalendar.safeForwardTarget(10,100,30,50,false)==30,"stop at due");
        ok(GameCalendar.safeForwardTarget(10,100,30,5,false)==15,"budget");
        ok(GameCalendar.safeForwardTarget(10,100,30,50,true)==10,"critical barrier");
        ok(GameCalendar.safeForwardTarget(10,100,5,50,false)==10,"already overdue");
        pass("four orientations, 260 F0 configurations, dimension/height bounds, pure calendar and sleep/incident barriers");
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("sbt-i03-");try{
            lifecycle(dir);automaticAndRace();membershipAndRace(dir);faults();identityAndCompatibility(dir);geometryAndCalendar();
        }finally{try(var paths=Files.walk(dir)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
        System.out.println("I0.3a PASS_JVM "+groups+" groups / "+checks+" checks; Minecraft NOT_RUN");
    }
}
