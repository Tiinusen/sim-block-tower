package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CondoBook.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.Kind;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.economy.TreasuryRecord.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.person.ScheduleBook;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Production owners and driver, actual journal, explicit synthetic observations. */
public final class ExportHousingPredecessor {
    private static int checks,groups;
    static UUID id(long n){return new UUID(905,n);}
    static UUID fixture(long n){return new UUID(941,n);}
    static TowerId tower(int t){return new TowerId(id(t));}
    static UUID node(int t,int n){return id(10000+t*100+n);}
    static UUID hh(int t){return fixture(t*100);}
    static UUID person(int t,int n){return fixture(t*100+n+1);}
    static UUID unit(int t,int n){return fixture(t*100+10+n);}
    static Actor member(int t){return new Actor(id(100+t),false);}
    static final ReceptionBook.Qualification Q=s->true;
    static final ReceptionBook.Presence P=(p,n)->true;
    static final KeyProof KEY=(a,h,o,n)->true;
    static final MoneyProof MONEY=(h,m,s)->true;
    static final Set<Mode> WALK=Set.of(Mode.WALK);
    static Coins coins(long value){return new Coins(value/1000,0);}
    static Household house(BusinessEconomySuite.H h,int t){return h.r.condos.household(hh(t)).orElseThrow();}
    static void setup(BusinessEconomySuite.H h,int t)throws Exception{
        h.setup(t,4,256);
        registerHousing(h,t);
        for(int i=0;i<3;i++){final int k=i;h.run(()->h.r.people.planCreate(person(t,k),"Family "+k,Depth.PERSISTENT,node(t,k)));}
        var worker=h.r.people.require(person(t,1));h.run(()->h.r.people.planEmployment(worker.id(),worker.revision(),new Job(Employment.OUT_OF_TOWN,null,"")));
        h.run(()->h.r.condos.planForm(hh(t),tower(t),List.of(person(t,0),person(t,1),person(t,2)),person(t,0)));
    }
    static void registerHousing(BusinessEconomySuite.H h,int t)throws Exception{
        var rec=h.r.reception.layout(tower(t)).orElseThrow();var cell=h.r.builds.section(rec.section()).orElseThrow().specs().getFirst().cell();
        h.run(()->h.r.treasuryAccess.planRegister(tower(t),cell,Q,m->true));
        for(int i=0;i<3;i++){final int k=i;var sec=h.section(t,6+i,Kind.ROOM);h.run(()->h.r.builds.planRegister(sec));h.finish(sec);
            h.run(()->h.r.condos.planRegister(new Layout(unit(t,k),tower(t),sec.id(),node(t,6+k),node(t,5)),Q));}
    }
    static Household buy(BusinessEconomySuite.H h,int t,int u,long price,long paid)throws Exception{
        var old=house(h,t);var room=h.r.condos.unit(unit(t,u)).orElseThrow();
        return h.run(()->h.r.condos.planAcquire(old.id(),old.revision(),member(t),new Offer(room.layout().room(),room.generation(),price,"fixture"),coins(paid),Q,P,KEY,MONEY));
    }
    static void travel(BusinessEconomySuite.H h,UUID p,UUID target)throws Exception{
        var old=h.r.people.require(p);if(!old.anchor().equals(target))h.arrive(h.run(()->h.r.trips.planStart(p,old.revision(),target,WALK,128)));
    }
    static void activateDirect(BusinessEconomySuite.H h,int t)throws Exception{
        var a=house(h,t);for(var p:a.members()){var target=h.r.condos.unit(a.home()).orElseThrow().layout().anchor();if(!h.r.people.require(p).anchor().equals(target))h.arrive(h.run(()->h.r.condos.planJourney(a.id(),a.revision(),p,target,WALK,128)));}
        h.run(()->h.r.condos.planActivate(a.id(),a.revision(),Q,P));
    }
    static void disable(BusinessEconomySuite.H h,int t)throws Exception{var a=house(h,t);h.run(()->h.r.condos.planDisable(a.id(),a.revision(),member(t)));}
    public static void main(String[] args)throws Exception{
        Path dest=Path.of(args[0]);Path journal=Files.createTempFile("sbt-i14a-housing-",".journal");Files.delete(journal);
        try{
            try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){setup(h,1);setup(h,2);buy(h,1,0,80000,80000);activateDirect(h,1);disable(h,1);buy(h,2,0,80000,80000);}
            try(var r=new SimulationRoot(new FileJournal(journal))){r.exportCheckpoint(dest);}
        }finally{Files.deleteIfExists(journal);}
    }
}
