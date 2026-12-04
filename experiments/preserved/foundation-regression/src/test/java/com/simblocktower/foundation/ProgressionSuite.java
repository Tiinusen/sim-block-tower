package com.simblocktower.foundation;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.progression.ProgressionBook;
import com.simblocktower.foundation.progression.ProgressionBook.*;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;

public final class ProgressionSuite {
    private static int checks;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static final Actor HOST=new Actor(new UUID(0,1),true),PLAYER=new Actor(new UUID(0,2),false);
    private static TowerId tower(BusinessEconomySuite.H h,int n){return h.r.towers.activeTowers().stream().filter(c->c.name().equals("Tower "+n)).findFirst().orElseThrow().tower();}
    private static Placement place(int y,int max){return new Placement(new CellKey("world",0,y,0),Facing.NORTH,new Template(12,5,5,10),new HeightLimits(-64,max));}
    private static void geometry(){
        ok(ProgressionBook.prestigeFloor(place(64,574)).orElseThrow()==100,"100 floors and full cathedral fit exactly");
        ok(ProgressionBook.prestigeFloor(place(64,573)).orElseThrow()==99,"one block short requires height exception");
        ok(ProgressionBook.prestigeFloor(place(64,320)).orElseThrow()==49,"true build-height limit");
        ok(ProgressionBook.prestigeFloor(place(64,1024)).orElseThrow()==100,"taller dimension still requires 100");
        ok(ProgressionBook.prestigeFloor(place(315,320)).isEmpty(),"monument cannot fit");
    }
    private static void awards(Path dir)throws Exception{
        Path file=dir.resolve("progression"),cp=dir.resolve("progression-cp");TowerId t,u;
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
            h.setup(1,4,64);h.setup(2,4,64);t=tower(h,1);u=tower(h,2);
            var p=h.r.progression;ok(p.state(t).stars()==1&&p.settings().prestigePopulation()==10000,"normal default");
            h.reject(()->p.planPrestigePopulation(PLAYER,0,100));h.reject(()->p.planTestFive(PLAYER,u,0));
            long cash=h.r.treasury.account(u).orElseThrow().contents().value(),people=h.r.people.size();
            ok(h.run(()->p.planTestFive(HOST,u,0)),"explicit five-star test");
            ok(p.state(u).testOverride()&&p.state(u).stars()==5&&p.state(t).stars()==1,"test override local");
            ok(h.r.treasury.account(u).orElseThrow().contents().value()==cash&&h.r.people.size()==people,"no money/people created");
            ok(h.run(()->p.planPrestigePopulation(HOST,0,200)),"shared setting");h.reject(()->p.planPrestigePopulation(HOST,0,100));
            var requirements=Set.of(Requirement.SECURITY,Requirement.MEDICAL);var rule=new Rule(2,300,requirements,"fixture-not-balance");
            var missing=new Facts(299,Set.of(Requirement.SECURITY),OptionalInt.empty(),false);
            ok(ProgressionBook.assess(rule,missing).missing().equals(List.of("POPULATION","MEDICAL")),"explain missing facts");
            ok(!h.run(()->p.planAdvance(t,0,rule,x->Optional.of(new Facts(1000,requirements,OptionalInt.empty(),false)))),"no approved profile no award");
            p.installProfile(List.of(rule,new Rule(3,1,Set.of(),rule.version()),new Rule(4,1,Set.of(),rule.version()),new Rule(5,1,Set.of(),rule.version())));
            ok(!h.run(()->p.planAdvance(t,0,rule,x->Optional.empty())),"no producer no award");
            ok(!h.run(()->p.planAdvance(t,0,rule,x->Optional.of(missing))),"not qualified");
            var qualified=new Facts(1000,EnumSet.allOf(Requirement.class),OptionalInt.of(49),true);
            ok(h.run(()->p.planAdvance(t,0,rule,x->Optional.of(qualified))),"first transition");
            for(int s=3;s<=5;s++){int star=s;long rev=p.state(t).revision();ok(h.run(()->p.planAdvance(t,rev,new Rule(star,1,Set.of(),"fixture-not-balance"),x->Optional.of(qualified))),"sequential award");}
            var wrong=new Facts(1000,qualified.operating(),OptionalInt.of(48),true);
            ok(!p.assessPrestige(t,wrong).eligible(),"short tower not voluntary exception");
            ok(!h.run(()->p.planPrestige(t,4,1,x->Optional.of(qualified),false)),"final event required");
            ok(!h.run(()->p.planPrestige(u,1,1,x->Optional.of(qualified),true)),"test mode not normal prestige");
            ok(h.run(()->p.planPrestige(t,4,1,x->Optional.of(qualified),true)),"normal prestige with approved fixture facts");
            ok(h.run(()->p.planPrestigePopulation(HOST,1,10000))&&p.state(t).prestige(),"setting does not reset earned prestige");
        }
        try(var r=new SimulationRoot(new FileJournal(file))){ok(r.progression.state(t).prestige(),"durable prestige");r.exportCheckpoint(cp);}
        try(var r=new SimulationRoot(new FileJournal(cp))){ok(r.progression.state(t).prestige()&&r.progression.state(u).testOverride()&&r.progression.settings().prestigePopulation()==10000,"checkpoint progression");}
    }
    public static void main(String[] args)throws Exception{geometry();Path dir=Files.createTempDirectory("sbt-progression-");try{awards(dir);}finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}System.out.printf("PROGRESSION_JVM_PASS %d explicit checks / 2 groups (plus %d shared fixture assertions)%n",checks,BusinessEconomySuite.fixtureChecks());}
}
