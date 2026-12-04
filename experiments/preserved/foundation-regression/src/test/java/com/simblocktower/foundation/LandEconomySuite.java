package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord;
import com.simblocktower.foundation.economy.TreasuryRecord.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.tower.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public final class LandEconomySuite {
    private static int checks,groups;
    private static UUID id(long n){return new UUID(31,n);}
    private static TowerId tower(long n){return new TowerId(id(n));}
    private static Actor actor(long n){return new Actor(id(n),false);}
    private static final Actor HOST=new Actor(id(0),true);
    private static final Template TEMPLATE=new Template(11,18,5,12);
    private static final HeightLimits LIMITS=new HeightLimits(-64,320);
    private static Placement placement(int x,int y,int z,Facing facing){return new Placement(new CellKey("world",x,y,z),facing,TEMPLATE,LIMITS);}
    private static void ok(boolean b,String msg){checks++;if(!b)throw new AssertionError(msg);}
    private static void pass(String msg){groups++;System.out.println("PASS_JVM_I03B "+msg);}
    private static void makeTower(SimulationRoot r,long core,long person,Placement p){
        ok(r.towers.issue(HOST,id(core),id(person)),"issue");ok(r.towers.place(actor(person),id(core),0,"T"+core,p),"place");
    }
    private static long balance(SimulationRoot r,long tower){return r.treasury.account(tower(tower)).orElseThrow().contents().value();}
    private static LandPurchases.Quote quote(long op,long tower,long buyer,int from,int to,long price){return new LandPurchases.Quote(id(op),tower(tower),id(buyer),1,1,from,to,price,"fixture-v1");}
    private static Receipt inbound(long op,long tower,long coins,long notes){return new Receipt(id(op),tower(tower),Kind.INBOUND,new Coins(coins,notes),"exclusive-test-transfer-"+op);}
    private static void drain(AsyncCommandLane lane)throws Exception{
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
        while(!lane.idle()){if(System.nanoTime()>deadline)throw new AssertionError("async deadline");lane.pump();Thread.sleep(1);}
    }
    private static <T>T run(AsyncCommandLane lane,Supplier<Transition<T>> command)throws Exception{
        var t=lane.submit(command).orElseThrow();drain(lane);ok(t.state()==AsyncCommandLane.State.SUCCEEDED,"command must succeed: "+t.reason());return t.value();
    }
    private static void reject(AsyncCommandLane lane,Supplier<Transition<?>> command)throws Exception{
        var t=lane.submit(command::get).orElseThrow();drain(lane);ok(t.state()==AsyncCommandLane.State.REJECTED,"command must be rejected: "+t.reason());
    }
    private static void stop(AsyncCommandLane lane){lane.stopAccepting();}
    private static SimulationRoot root(Path path)throws Exception{return new SimulationRoot(new FileJournal(path),new Random(3));}
    private static void purchaseRoundTrip(Path dir)throws Exception{
        Path path=dir.resolve("land-journal"), compact=dir.resolve("land-checkpoint");
        var q=quote(200,100,1,11,14,2000);LandPurchases.Parcel bought;
        try(var r=root(path)){
            makeTower(r,100,1,placement(0,80,0,Facing.NORTH));makeTower(r,101,2,placement(40,-20,0,Facing.NORTH));r.towers.start(HOST);
            var lane=r.enableRuntime(32);
            run(lane,()->r.treasury.planOpen(tower(100),2,64));run(lane,()->r.treasury.planOpen(tower(101),1,64));
            ok(balance(r,100)==0,"no implicit grant");
            var deposit=inbound(300,100,20,1);
            run(lane,()->r.treasury.planInbound(deposit,0));ok(balance(r,100)==120000,"denominations derive balance");
            ok(r.treasury.account(tower(100)).orElseThrow().inventory().equals(List.of(new Slot(Denomination.COIN,20),new Slot(Denomination.NOTE,1))),"actual slot authority");
            long seq=r.sequence();run(lane,()->r.treasury.planInbound(deposit,0));ok(r.sequence()==seq&&balance(r,100)==120000,"idempotent deposit");
            reject(lane,()->r.treasury.planInbound(inbound(300,100,21,1),1));reject(lane,()->r.treasury.planInbound(inbound(301,100,1,0),0));
            reject(lane,()->r.treasury.planInbound(inbound(302,100,100,0),1));ok(balance(r,100)==120000,"capacity and stale fenced");
            reject(lane,()->r.land.planPurchase(actor(2),q));reject(lane,()->r.land.planPurchase(actor(1),quote(201,100,1,10,12,1000)));
            reject(lane,()->r.land.planPurchase(actor(1),quote(202,100,1,40,43,1000)));
            reject(lane,()->r.land.planPurchase(actor(1),quote(203,100,1,11,14,999)));
            reject(lane,()->r.land.planPurchase(actor(1),quote(204,100,1,11,14,121000)));
            reject(lane,()->r.treasury.planLandCost(id(899),tower(100),1000,"land:fixture-v1"));
            ok(balance(r,100)==120000&&r.treasury.receipt(id(899)).isEmpty(),"standalone land debit cannot be committed");
            reject(lane,()->r.land.planPurchase(actor(1),new LandPurchases.Quote(id(909),tower(100),id(1),1,999,11,14,1000,"fixture-v1")));
            var first=lane.submit(()->r.land.planPurchase(actor(1),q)).orElseThrow();
            var competing=lane.submit(()->r.land.planPurchase(actor(1),quote(205,100,1,12,15,1000))).orElseThrow();drain(lane);
            ok(first.state()==AsyncCommandLane.State.SUCCEEDED&&competing.state()==AsyncCommandLane.State.REJECTED,"competing claims one winner");
            bought=first.value();ok(balance(r,100)==118000&&r.land.parcel(q.operation()).orElseThrow().equals(bought),"atomic paid ownership");
            ok(r.treasury.account(tower(100)).orElseThrow().inventory().equals(List.of(new Slot(Denomination.COIN,18),new Slot(Denomination.NOTE,1))),"no repacking on debit");
            ok(balance(r,101)==0,"other tower unaffected");
            seq=r.sequence();ok(run(lane,()->r.land.planPurchase(actor(1),q)).equals(bought)&&r.sequence()==seq,"same purchase no write");
            reject(lane,()->r.land.planPurchase(actor(1),quote(200,100,1,11,14,3000)));
            run(lane,()->r.towers.planIssue(HOST,id(102),id(3)));
            reject(lane,()->r.towers.planPlace(actor(3),id(102),0,"overlap",placement(14,200,0,Facing.NORTH)));
            ok(r.towers.ownerAt(new CellKey("world",14,200,17)).orElseThrow().equals(tower(100)),"shared global land index");
            ok(r.towers.ownerAt(new CellKey("world",15,80,17)).isEmpty(),"outside unaffected");
            ok(bought.band().equals(new VerticalBand(75,86))&&bought.cellCount()==792,"F0 band and complete depth");
            var set=new HashSet<CellKey>();for(long n=0;n<bought.cellCount();n++){
                var cell=bought.cellAt(n);ok(set.add(cell)&&bought.footprint().contains(cell),"one unique cell per ordinal");
                ok(bought.targetAt(n).equals(cell.y()<80?"minecraft:dirt":"minecraft:air"),"correct target");
            }
            stop(lane);
        }
        try(var r=root(path)){
            ok(balance(r,100)==118000&&r.land.parcel(q.operation()).orElseThrow().equals(bought),"real journal reopen");
            r.exportCheckpoint(compact);
        }
        try(var r=root(compact)){
            ok(balance(r,100)==118000&&r.land.parcel(q.operation()).orElseThrow().equals(bought),"checkpoint preserves parcel and money");
            ok(r.towers.ownerAt(new CellKey("world",14,80,17)).orElseThrow().equals(tower(100)),"checkpoint index reconstructed");
            var lane=r.enableRuntime(8);long seq=r.sequence();run(lane,()->r.land.planPurchase(actor(1),q));ok(r.sequence()==seq,"replay purchase no debit");
            run(lane,()->r.land.planPurchase(actor(1),quote(206,100,1,15,15,1000)));ok(balance(r,100)==117000,"checkpoint suffix");stop(lane);
        }
        try(var r=root(compact)){ok(balance(r,100)==117000&&r.land.parcel(id(206)).isPresent(),"suffix reopened");}
        pass("atomic paid land, capacity, authority, duplicate, overlapping Core, real journal and checkpoint suffix");
    }
    private static void rotations(Path dir)throws Exception{
        for(Facing f:Facing.values())try(var r=root(dir.resolve("rotation-"+f))){
            var p=placement(-30,-60,45,f);makeTower(r,100,1,p);r.towers.start(HOST);
            var lane=r.enableRuntime(8);run(lane,()->r.treasury.planOpen(tower(100),1,64));run(lane,()->r.treasury.planInbound(inbound(300,100,2,0),0));
            var q=quote(200,100,1,-2,-1,1000);var parcel=run(lane,()->r.land.planPurchase(actor(1),q));
            ok(parcel.band().equals(new VerticalBand(-64,-54)),"clip against min height");
            for(int x=-2;x<=-1;x++)for(int z=0;z<TEMPLATE.depth();z++)ok(parcel.footprint().contains(p.local(x,0,z)),"full rotated width");
            ok(!parcel.footprint().contains(p.local(0,0,0)),"initial excluded");stop(lane);
        }
        pass("all four rotations, negative coordinates and clipped underground band");
    }
    private static final class FailingStore implements JournalStore {
        final List<Transaction> tx=new ArrayList<>();boolean fail,ambiguous;
        public List<Transaction> readAll(){return List.copyOf(tx);}
        public void append(Transaction t)throws java.io.IOException{if(fail){if(ambiguous)tx.add(t);throw new java.io.IOException("injected append failure");}tx.add(t);}
        public void close(){}
    }
    private static void failedCommit(boolean ambiguous)throws Exception{
        var disk=new FailingStore();var q=quote(200,100,1,11,12,1000);
        try(var r=new SimulationRoot(disk)){
            makeTower(r,100,1,placement(0,80,0,Facing.NORTH));r.towers.start(HOST);var lane=r.enableRuntime(8);
            run(lane,()->r.treasury.planOpen(tower(100),1,64));run(lane,()->r.treasury.planInbound(inbound(300,100,5,0),0));
            disk.fail=true;disk.ambiguous=ambiguous;var t=lane.submit(()->r.land.planPurchase(actor(1),q)).orElseThrow();drain(lane);
            ok(t.state()==AsyncCommandLane.State.UNKNOWN&&!r.healthy(),"append failure cannot publish purchase");stop(lane);
        }
        disk.fail=false;try(var r=new SimulationRoot(disk)){
            ok(balance(r,100)==(ambiguous?4000:5000)&&r.land.parcel(q.operation()).isPresent()==ambiguous,"failed purchase both or neither side committed");
            var lane=r.enableRuntime(8);run(lane,()->r.land.planPurchase(actor(1),q));ok(balance(r,100)==4000,"safe retry");stop(lane);
        }
        pass("failed atomic purchase never leaves charge or parcel alone; durable despite lost ACK="+ambiguous);
    }
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("sbt-land-economy-");try{purchaseRoundTrip(dir);rotations(dir);failedCommit(false);failedCommit(true);}
        finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
        System.out.printf("LAND_ECONOMY_JVM_PASS %d checks / %d groups%n",checks,groups);
    }
}
