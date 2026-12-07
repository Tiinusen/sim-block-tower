package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.navigation.RoutePlanner;
import com.simblocktower.foundation.world.WorldCellsPort;
import java.util.*;

/** Select one currently reachable microstep for an already present authorized builder.
 * Does not assign travel, construct a route, or claim a virtual block placement. */
public final class CrewDispatch {
    /** Trusted server observation of crew/order ownership and normal-work readiness for this exact task.
     * Must not grant work merely because the logical calendar advanced or a task was selected. */
    @FunctionalInterface public interface Readiness {boolean current(PersonRegistry.Person builder,BuildPlanRegistry.Task task);}
    public record Selection(Optional<CellKey> cell,int inspected,CellWorkDriver.Step step){}
    private final JournalEngine journal;
    private final BuildPlanRegistry plans;
    private final BuildAssignments assignments;
    private final CrewWork work;
    private final PersonRegistry people;
    private final TripCoordinator trips;
    private WorksiteBook worksites;
    @FunctionalInterface public interface ProtectedWork {
        Transition<Selection> step(PersonRegistry.Person builder,WorksiteBook.Mandate mandate,BuildPlanRegistry.Task task,WorksiteBook.SitePort locations,boolean leaving);
    }
    private ProtectedWork protectedWork=(p,m,t,l,b)->null;
    public void installProtectedWork(ProtectedWork port){journal.checkThread();protectedWork=Objects.requireNonNull(port);}
    private CrewOrders orders;
    private LogicalBuildBook logical;
    public void installLogical(LogicalBuildBook logical){journal.checkThread();this.logical=Objects.requireNonNull(logical);}
    public void installOrders(CrewOrders orders){journal.checkThread();this.orders=Objects.requireNonNull(orders);}
    public void installWorksites(WorksiteBook book){journal.checkThread();worksites=Objects.requireNonNull(book);}
    private record Cursor(TowerId tower,CellKey cell){}
    private final Map<UUID,Cursor> cursors=new HashMap<>();
    public CrewDispatch(JournalEngine journal,BuildPlanRegistry plans,BuildAssignments assignments,CrewWork work,PersonRegistry people,TripCoordinator trips){
        this.journal=journal;this.plans=plans;this.assignments=assignments;this.work=work;this.people=people;this.trips=trips;
    }
    public Transition<Selection> planStep(UUID builder,TowerId tower,int candidateBudget,long ttl,WorldCellsPort world,CellWorkDriver.AccessPort access,CrewWork.WorksitePort site,Readiness ready){
        journal.requirePlanning();if(candidateBudget<1||candidateBudget>128||ttl<1)throw new IllegalArgumentException("crew selection budget/TTL");
        var p=people.person(builder).orElse(null);
        if(p==null||!people.isBuilder(builder,tower)){cursors.remove(builder);return blocked(0,"BUILDER_NOT_AVAILABLE");}
        if(trips.trip(builder).isPresent())return blocked(0,"BUILDER_NOT_AVAILABLE");
        var body=p.body();if(body.state()!=PersonRegistry.BodyState.ACTIVE||!people.authorizes(builder,body.entity(),body.generation()))return blocked(0,"BODY_UNVERIFIED");
        return select(p,tower,candidateBudget,ttl,world,access,site,ready);
    }
    /** New routed driver: reserve a specific cell/anchor durably before any travel. */
    public Transition<Selection> planRoutedStep(UUID builder,TowerId tower,int budget,long ttl,WorldCellsPort world,CellWorkDriver.AccessPort access,CrewWork.WorksitePort site,Readiness ready,WorksiteBook.SitePort locations,Set<Mode> modes,int routeBudget){
        return planRoutedStep(builder,tower,budget,ttl,world,access,site,ready,locations,modes,routeBudget,null);
    }
    public Transition<Selection> planRoutedStep(UUID builder,TowerId tower,int budget,long ttl,WorldCellsPort world,CellWorkDriver.AccessPort access,CrewWork.WorksitePort site,Readiness ready,WorksiteBook.SitePort locations,Set<Mode> modes,int routeBudget,LogicalBuildBook.Proof logicalProof){
        journal.requirePlanning();if(budget<1||budget>128||ttl<1)throw new IllegalArgumentException("crew selection budget/TTL");
        var p=people.require(builder);var m=worksites.mandate(builder).orElse(null);
        if(m!=null)return atMandate(p,m,ttl,world,access,site,ready,locations,logicalProof);
        if(!people.isBuilder(builder,tower)||trips.trip(builder).isPresent())return blocked(0,"BUILDER_NOT_AVAILABLE");
        return chooseSite(p,tower,budget,locations,modes,routeBudget);
    }
    private Transition<Selection> atMandate(PersonRegistry.Person p,WorksiteBook.Mandate m,long ttl,WorldCellsPort world,CellWorkDriver.AccessPort access,CrewWork.WorksitePort site,Readiness ready,WorksiteBook.SitePort locations,LogicalBuildBook.Proof logicalProof){
        if(trips.trip(p.id()).isPresent())return blocked(0,"BUILDER_EN_ROUTE");
        var task=plans.task(m.section(),m.cell()).orElseThrow();
        boolean leaving=!worksites.current(m)||!p.anchor().equals(m.anchor())||locations.abandon(p,m);
        var shaft=protectedWork.step(p,m,task,locations,leaving);if(shaft!=null)return shaft;
        if(leaving){
            var release=worksites.planRelease(m,locations);return new Transition<>(release.events(),new Selection(Optional.of(m.cell()),0,new CellWorkDriver.Step(release.value()?CellWorkDriver.Status.PROGRESS:CellWorkDriver.Status.BLOCKED,release.value()?"WORKSITE_RELEASED":"WORKSITE_CLEARANCE_REQUIRED")),release.afterInstall());
        }
        if(!ready.current(p,task))return blocked(1,"WORKSITE_NOT_READY");
        if(worksites.needsTimedWork(m,p,task,locations)){
            var timed=earnWork(p,m,task,world,locations,logicalProof);if(timed!=null)return timed;
        }
        if(logicalProof!=null&&world.observe(m.cell()).availability()==WorldCellsPort.Availability.UNAVAILABLE){
            var step=logical.planWork(m,world,logicalProof);return new Transition<>(step.events(),new Selection(Optional.of(m.cell()),1,step.value()),step.afterInstall());
        }
        var assigned=assignments.assignFresh(p.id(),m.tower(),m.section(),m.cell(),ttl);
        return assigned.isEmpty()?blocked(1,"WORKSITE_LEASE_UNAVAILABLE"):execute(p,task,assigned.get(),1,world,access,site,ready);
    }
    private Transition<Selection> earnWork(PersonRegistry.Person p,WorksiteBook.Mandate m,BuildPlanRegistry.Task task,WorldCellsPort world,WorksiteBook.SitePort locations,LogicalBuildBook.Proof logicalProof){
        var availability=world.observe(m.cell()).availability();var body=p.body();
        var scope=plans.worksiteCells(m.section(),m.cell());
        if(scope.size()>1&&(scope.stream().anyMatch(c->world.observe(c).availability()!=WorldCellsPort.Availability.ENTITY_TICKING)||!plans.physicalPrerequisites(task,world)))return blocked(1,"PAIR_WORK_TIME_OBSERVATION_MISSING");
        boolean observed=switch(availability){
            case ENTITY_TICKING -> body.state()==PersonRegistry.BodyState.ACTIVE&&people.authorizes(p.id(),body.entity(),body.generation());
            case UNAVAILABLE -> logicalProof!=null&&body.state()==PersonRegistry.BodyState.NONE;
            case BLOCK_DATA -> false;
        };
        if(!observed)return blocked(1,"WORK_TIME_OBSERVATION_MISSING");
        var earned=worksites.planEarn(m,p,task,locations);
        return earned==null?null:new Transition<>(earned.events(),new Selection(Optional.of(m.cell()),1,earned.value()),earned.afterInstall());
    }
    private Transition<Selection> chooseSite(PersonRegistry.Person p,TowerId tower,int budget,WorksiteBook.SitePort locations,Set<Mode> modes,int routeBudget){
        int inspected=0;var cursor=cursors.get(p.id());CellKey after=cursor!=null&&cursor.tower().equals(tower)?cursor.cell():null;
        for(var task:candidates(p.id(),tower,after,budget)){
            var cell=task.spec().cell();cursors.put(p.id(),new Cursor(tower,cell));inspected++;
            if(!plans.selectableWorksite(task)||!logical.needsWork(task.section(),cell)||!logical.prerequisitesReady(task)||!orders.permitsWork(p.id(),task.section())||!worksites.available(p.id(),cell))continue;
            var anchor=locations.candidate(p,task);if(anchor.isEmpty())continue;
            try{var plan=worksites.planAssign(p.id(),tower,task.section(),cell,anchor.get(),modes,routeBudget,locations);
                return new Transition<>(plan.events(),new Selection(Optional.of(cell),inspected,new CellWorkDriver.Step(CellWorkDriver.Status.PROGRESS,"WORKSITE_ASSIGNED")),plan.afterInstall());
            }catch(TripCoordinator.NoRoute|RoutePlanner.BudgetExceeded|WorksiteBook.Unavailable e){/* local unreachable candidate */}
        }
        if(inspected==0)cursors.remove(p.id());return blocked(inspected,"NO_ROUTABLE_WORKSITE");
    }
    private Transition<Selection> select(PersonRegistry.Person p,TowerId tower,int budget,long ttl,WorldCellsPort world,CellWorkDriver.AccessPort access,CrewWork.WorksitePort site,Readiness ready){
        int inspected=0;
        var cursor=cursors.get(p.id());CellKey after=cursor!=null&&cursor.tower().equals(tower)?cursor.cell():null;
        for(var task:candidates(p.id(),tower,after,budget)){
            var cell=task.spec().cell();cursors.put(p.id(),new Cursor(tower,cell));inspected++;
            if(!plans.selectableWorksite(task)||!logical.needsWork(task.section(),cell)||!logical.prerequisitesReady(task)||!orders.permitsWork(p.id(),task.section())||!ready.current(p,task))continue;
            if(world.observe(cell).availability()!=WorldCellsPort.Availability.ENTITY_TICKING)continue;
            var assigned=assignments.assignFresh(p.id(),tower,task.section(),cell,ttl);if(assigned.isEmpty())continue;
            var token=assigned.get();
            // Exactly one possible world-mutation step per selection. The old mandate owner is never borrowed.
            return execute(p,task,token,inspected,world,access,site,ready);
        }
        if(inspected==0)cursors.remove(p.id());
        return blocked(inspected,"NO_SELECTABLE_PENDING_CELL");
    }
    private List<BuildPlanRegistry.Task> candidates(UUID builder,TowerId tower,CellKey after,int budget){
        var member=orders.member(builder).orElse(null);if(member==null)return plans.pendingAfter(tower,after,budget);
        return plans.pendingSectionAfter(member.section(),after,budget);
    }
    private Transition<Selection> execute(PersonRegistry.Person p,BuildPlanRegistry.Task task,BuildAssignments.Token token,int inspected,WorldCellsPort world,CellWorkDriver.AccessPort access,CrewWork.WorksitePort site,Readiness ready){
        try{
            var currentSite=new CrewWork.WorksitePort(){
                public boolean safeWorksite(PersonRegistry.Person person,BuildAssignments.Token mandate){return ready.current(person,task)&&site.safeWorksite(person,mandate);}
                public boolean safeFloorReplacement(PersonRegistry.Person person,BuildAssignments.Token mandate,ScaffoldSupportRegistry.View support,BuildPlanRegistry.Task floor,WorldCellsPort.Observation observation){return safeWorksite(person,mandate)&&site.safeFloorReplacement(person,mandate,support,floor,observation);}
            };
            var step=work.planStep(new CrewWork.Permit(token,p.jobGeneration()),world,access,currentSite);
            return new Transition<>(step.events(),new Selection(Optional.of(token.cell()),inspected,step.value()),step.afterInstall()).after(()->assignments.release(token));
        }catch(RuntimeException e){assignments.release(token);throw e;}
    }
    private static Transition<Selection> blocked(int inspected,String reason){return Transition.done(new Selection(Optional.empty(),inspected,new CellWorkDriver.Step(CellWorkDriver.Status.BLOCKED,reason)));}
}
