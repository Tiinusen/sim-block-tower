package com.simblocktower.foundation;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.security.HazardBook.*;
import com.simblocktower.foundation.security.HazardBook;
import java.nio.file.*;
import java.util.*;

public final class HazardSuite {
    private static int checks;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static TowerId tower(BusinessEconomySuite.H h,int n){return h.r.towers.activeTowers().stream().filter(c->c.name().equals("Tower "+n)).findFirst().orElseThrow().tower();}
    private static void deadlines(Path dir)throws Exception{
        Path file=dir.resolve("hazard"),cp=dir.resolve("hazard-cp");Key bomb,defused,fire;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            h.setup(1,4,64);h.setup(2,4,64);var t=tower(h,1);var u=tower(h,2);
            bomb=new Key(t,1);defused=new Key(t,2);fire=new Key(u,1);
            var a=new CellKey("world",32,65,1);var b=new CellKey("world",33,65,1);var c=new CellKey("world",64,65,1);
            h.reject(()->h.r.hazards.planOpen(bomb,Kind.BOMB,a,10,x->false));
            ok(h.run(()->h.r.hazards.planOpen(bomb,Kind.BOMB,a,10,x->true)),"registered deadline");
            ok(h.run(()->h.r.hazards.planOpen(defused,Kind.BOMB,b,15,x->true)),"another same tower");
            ok(h.run(()->h.r.hazards.planOpen(fire,Kind.FIRE,c,-1,x->true)),"other tower fire");
            ok(!h.run(()->h.r.hazards.planOpen(bomb,Kind.BOMB,a,99,x->true)),"old admission cannot reset timer");
            ok(h.run(()->h.r.calendar.planAcceleratedAdvance(100,100,false))==0,"critical barrier to sleep");
            var original=h.r.hazards.hazard(bomb).orElseThrow();ok(h.run(()->h.r.hazards.planDiscover(original,x->true)),"discovery");
            var found=h.r.hazards.hazard(bomb).orElseThrow();ok(found.deadline()==10&&!h.run(()->h.r.hazards.planDiscover(found,x->true)),"one report/no reset");
            ok(!h.run(()->h.r.hazards.planClear(found,x->false)),"unverified removal no effect");
            ok(h.run(()->h.r.hazards.planClear(h.r.hazards.hazard(defused).orElseThrow(),x->true)),"defused before deadline");
            ok(h.run(()->h.r.hazards.planClear(h.r.hazards.hazard(fire).orElseThrow(),x->true)),"other tower fire cleared");
            ok(!h.r.hazards.critical(u)&&h.r.hazards.critical(t),"local critical state");
            ok(h.run(()->h.r.calendar.planAdvance(100,100,false))==10,"ordinary time stops at earliest due");
            ok(!h.run(()->h.r.hazards.planClear(found,x->true)),"expired cannot be retroactively defused");
            h.run(()->h.r.hazards.planDue(bomb,0));ok(h.r.hazards.hazard(bomb).orElseThrow().phase()==Phase.CONSEQUENCE_PENDING,"expired consequence pending not physical success");
            ok(h.run(()->h.r.calendar.planAdvance(100,100,false))==15,"other due processed");
            h.run(()->h.r.hazards.planDue(defused,0));ok(h.r.hazards.hazard(defused).isEmpty(),"no consequence for cleared hazard");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.hazards.critical()&&r.hazards.hazard(bomb).orElseThrow().phase()==Phase.CONSEQUENCE_PENDING,"pending outcome durable");r.exportCheckpoint(cp);}
        try(var h=new BusinessEconomySuite.H(new FileJournal(cp))){
            var pending=h.r.hazards.hazard(bomb).orElseThrow();ok(!h.run(()->h.r.hazards.planConsequenceComplete(pending,x->false)),"no fake consequence");
            ok(h.run(()->h.r.hazards.planConsequenceComplete(pending,x->true)),"actual outcome accepted");
            ok(!h.r.hazards.critical()&&h.run(()->h.r.calendar.planAcceleratedAdvance(100,100,false))==100,"sleep barrier clears");
            ok(!h.run(()->h.r.hazards.planOpen(defused,Kind.BOMB,pending.cell(),150,x->true)),"retired ID fenced");
        }
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(!r.hazards.critical()&&r.hazards.hazard(bomb).isEmpty(),"closure suffix survives");}
    }
    public static void main(String[] args)throws Exception{Path dir=Files.createTempDirectory("sbt-hazard-");try{deadlines(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("HAZARD_JVM_PASS %d explicit checks / 1 group (plus %d shared fixture assertions)%n",checks,BusinessEconomySuite.fixtureChecks());}
}
