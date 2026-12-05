package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.economy.TreasuryRecord.*;
import com.simblocktower.foundation.security.*;
import com.simblocktower.foundation.maintenance.RepairBook;
import java.nio.file.*;
import java.util.*;

public final class SearchRecoverySuite {
    private static int checks,groups;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_SEARCH_RECOVERY "+why);}
    private static UUID id(long n){return new UUID(0,n);}
    // use actual fixture identity conventions
    private static TowerId tower(BusinessEconomySuite.H h,int n){return h.r.towers.activeTowers().stream().filter(c->c.name().equals("Tower "+n)).findFirst().orElseThrow().tower();}
    private static UUID node(BusinessEconomySuite.H h,TowerId t,ReceptionBook.Role role){return h.r.reception.layout(t).orElseThrow().station(role);}
    private static SearchPassBook.Coverage coverage=(t,n)->true;
    private static void search(Path dir)throws Exception{
        Path file=dir.resolve("search"),cp=dir.resolve("search-cp");TowerId t;UUID a,b,g,g2;SearchPassBook.Area held;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            h.setup(1,4,64);t=tower(h,1);a=node(h,t,ReceptionBook.Role.GUARD);b=node(h,t,ReceptionBook.Role.CASHIER);g=h.r.reception.post(t,ReceptionBook.Role.GUARD).orElseThrow().person();g2=id(9989);
            var p=h.run(()->h.r.people.planCreate(g2,"second guard",Depth.PERSISTENT,b));h.run(()->h.r.people.planEmployment(g2,p.revision(),new Job(Employment.TOWER,t,"GUARD")));
            h.reject(()->h.r.searches.planStart(t,1,List.of(a,b),(x,y)->false));
            ok(h.run(()->h.r.searches.planStart(t,1,List.of(a,b),coverage)),"start pass");
            ok(!h.run(()->h.r.searches.planStart(t,1,List.of(a,b),coverage)),"duplicate start");
            long gen=h.r.people.require(g).jobGeneration(),gen2=h.r.people.require(g2).jobGeneration();
            var first=h.run(()->h.r.searches.planAssign(t,1,a,0,g,gen,64));
            h.reject(()->h.r.searches.planAssign(t,1,a,1,g2,gen2,64));h.reject(()->h.r.searches.planAssign(t,1,b,0,g,gen,64));
            h.reject(()->h.r.trips.planStart(g,h.r.people.require(g).revision(),b,Set.of(Mode.WALK),64));
            ok(!h.run(()->h.r.searches.planInspect(first,(person,area)->false)),"unloaded/unknown not checked");
            ok(h.run(()->h.r.searches.planInspect(first,(person,area)->true)),"first checked");
            h.reject(()->h.r.searches.planInspect(first,(person,area)->true));
            ok(!h.run(()->h.r.searches.planClose(t,1,coverage,true)),"incomplete cannot close");
            held=h.run(()->h.r.searches.planAssign(t,1,b,0,g,gen,64));
            ok(h.r.trips.trip(g).isPresent(),"atomic route assignment");
            ok(!h.run(()->h.r.searches.planInspect(held,(person,area)->true)),"not arrived");
            ok(!h.run(()->h.r.searches.planRelease(held)),"active trip cannot be abandoned");
            h.arrive(h.r.trips.trip(g).orElseThrow());
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.searches.assignment(g).orElseThrow().equals(held),"durable mandate");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            ok(h.run(()->h.r.searches.planInspect(held,(person,area)->true)),"fresh proof after reopen");
            ok(!h.run(()->h.r.searches.planClose(t,1,coverage,false)),"unresolved other threats");
            var checked=h.r.searches.areas(t).getFirst();ok(h.run(()->h.r.searches.planReinspect(t,1,a,checked.generation(),1,true)),"new observation reopens checked area");
            var p=h.r.people.require(g2);var again=h.run(()->h.r.searches.planAssign(t,1,a,checked.generation()+1,g2,p.jobGeneration(),64));h.arrive(h.r.trips.trip(g2).orElseThrow());
            ok(h.run(()->h.r.searches.planInspect(again,(person,area)->true)),"reinspection");
            var rechecked=h.r.searches.areas(t).getFirst();ok(!h.run(()->h.r.searches.planReinspect(t,1,a,rechecked.generation(),1,true)),"duplicate observation cannot reopen again");
            ok(h.run(()->h.r.searches.planClose(t,1,coverage,true)),"complete pass closes");
            ok(h.r.searches.areas(t).isEmpty()&&h.r.searches.assignment(g).isEmpty(),"no completed area history");
        }
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){ok(!h.run(()->h.r.searches.planStart(t,1,List.of(a,b),coverage)),"old pass cannot resurrect");ok(h.run(()->h.r.searches.planStart(t,2,List.of(a,b),coverage)),"new pass");}
        pass("exclusive search mandate, common trip, physical proof, reopen, repeat observation, closure and old serial");
    }
    private static void repair()throws Exception{
        var disk=new FoundationSuite.Disk();var cell=new CellKey("world",32,65,1);var op=new OperationId(id(9951));
        try(var h=new BusinessEconomySuite.H(disk)){
            h.setup(1,4,64);var t=tower(h,1);var worker=h.r.reception.post(t,ReceptionBook.Role.MAINTENANCE).orElseThrow();h.world.blocks.put(cell,"air");
            h.run(()->h.r.repairs.planReport(op,cell,3000,h.world,(d,o)->true));
            h.run(()->h.r.repairs.planStep(cell,op,worker.person(),worker.jobGeneration(),h.world,(d,o)->true,(p,d)->true));
            ok(h.r.maintenanceBudget.account(t).reserved()==3000,"reserve");h.reject(()->h.r.maintenanceBudget.planRelease(t,3000));
            int writes=h.world.writes;ok(h.run(()->h.r.repairs.planReleaseUnstarted(cell,op,0)),"release unstarted");ok(h.r.maintenanceBudget.account(t).reserved()==0&&h.r.maintenanceBudget.account(t).balance()==0,"no spend");
            ok(h.r.repairs.damage(cell).orElseThrow().phase()==RepairBook.Phase.REPORTED&&h.r.world.cellState(cell).orElseThrow().quarantined()&&writes==h.world.writes,"damage and fence survive");
            ok(!h.run(()->h.r.repairs.planReleaseUnstarted(cell,op,0)),"duplicate release no effect");
            h.run(()->h.r.repairs.planStep(cell,op,worker.person(),worker.jobGeneration(),h.world,(d,o)->true,(p,d)->true));
            ok(!h.run(()->h.r.repairs.planReleaseUnstarted(cell,op,0)),"old release cannot cancel new reservation");
            h.run(()->h.r.repairs.planStep(cell,op,worker.person(),worker.jobGeneration(),h.world,(d,o)->true,(p,d)->true));
            ok(!h.run(()->h.r.repairs.planReleaseUnstarted(cell,op,1)),"adopted not silently released");
        }
        try(var r=new SimulationRoot(disk)){ok(r.repairs.damage(cell).orElseThrow().phase()==RepairBook.Phase.ADOPTED&&r.maintenanceBudget.account(r.repairs.damage(cell).orElseThrow().tower()).reserved()==3000,"reserve and adopted phase survive");}
        pass("atomic unstarted release, no spend/no physical write, durable fence and safe retry");
    }
    private static void migration(Path dir)throws Exception{
        Path copy=dir.resolve("legacy-i07a");Files.copy(Path.of("VERIFIERING/compatibility/i07a-checkpoint.bin"),copy);
        try(var h=new BusinessEconomySuite.H(new FileJournal(copy))){
            var t=tower(h,1);var cell=new CellKey("world",32,65,1);var damage=h.r.repairs.damage(cell).orElseThrow();
            ok(damage.phase()==RepairBook.Phase.RESERVED&&damage.reservationGeneration()==0&&h.r.maintenanceBudget.account(t).reserved()==3000,"real old reservation migrated");
            ok(h.r.searches.pass(t).isEmpty()&&!h.r.hazards.critical()&&h.r.progression.state(t).stars()==1,"new modules safe defaults");
            ok(h.run(()->h.r.repairs.planReleaseUnstarted(cell,damage.id(),0)),"old reservation can be safely released");
        }
        try(var r=new SimulationRoot(new FileJournal(copy))){ok(r.repairs.damage(new CellKey("world",32,65,1)).orElseThrow().reservationGeneration()==1,"new suffix after old checkpoint");}
        pass("original I0.7a checkpoint with live reservation and new suffix");
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-search-");try{search(dir);repair();migration(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("SEARCH_RECOVERY_JVM_PASS %d explicit checks / %d groups (plus %d shared fixture assertions)%n",checks,groups,BusinessEconomySuite.fixtureChecks());}
}
