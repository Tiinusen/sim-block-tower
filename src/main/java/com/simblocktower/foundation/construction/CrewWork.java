package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.person.*;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.foundation.world.MutationIntent;
import com.simblocktower.foundation.world.CellGroup;
import java.util.*;

/** Person-aware entrance to the existing build machinery. Assignment alone never means arrival or safety. */
public final class CrewWork {
    @FunctionalInterface public interface WorksitePort {
        boolean safeWorksite(PersonRegistry.Person builder,BuildAssignments.Token task);
        default boolean safeFloorReplacement(PersonRegistry.Person builder,BuildAssignments.Token task,ScaffoldSupportRegistry.View support,BuildPlanRegistry.Task floor,WorldCellsPort.Observation observation){return false;}
    }
    public record Permit(BuildAssignments.Token task,long jobGeneration) {}
    private final PersonRegistry people;
    private final TripCoordinator trips;
    private final BuildAssignments assignments;
    private final BuildExecutor executor;
    public CrewWork(PersonRegistry people,TripCoordinator trips,BuildAssignments assignments,BuildExecutor executor){
        this.people=people;this.trips=trips;this.assignments=assignments;this.executor=executor;
    }
    public Optional<Permit> assign(UUID builder,TowerId tower,UUID section,CellKey cell,long ttl){
        if(!people.isBuilder(builder,tower))return Optional.empty();
        return assignments.assign(builder,tower,section,cell,ttl).map(t->new Permit(t,people.require(builder).jobGeneration()));
    }
    /** Route/occupancy/body must be confirmed anew before each task microstep. No work while en route. */
    public Transition<CellWorkDriver.Step> planStep(Permit permit,WorldCellsPort world,CellWorkDriver.AccessPort access,WorksitePort worksite){
        var token=permit.task();
        if(!people.isBuilder(token.builder(),token.tower())||people.require(token.builder()).jobGeneration()!=permit.jobGeneration())return CellWorkDriver.done(CellWorkDriver.Status.BLOCKED,"BUILDER_AUTHORITY_LOST");
        if(trips.trip(token.builder()).isPresent())return CellWorkDriver.done(CellWorkDriver.Status.BLOCKED,"BUILDER_EN_ROUTE");
        var p=people.require(token.builder());var body=p.body();
        if(body.state()!=PersonRegistry.BodyState.ACTIVE||!people.authorizes(p.id(),body.entity(),body.generation()))return CellWorkDriver.done(CellWorkDriver.Status.BLOCKED,"BODY_UNVERIFIED");
        if(!worksite.safeWorksite(p,token)||!people.authorizes(p.id(),body.entity(),body.generation()))return CellWorkDriver.done(CellWorkDriver.Status.BLOCKED,"WORKSITE_UNVERIFIED");
        return executor.planCrewStep(token,guarded(permit,world,worksite),guardedAccess(permit,worksite,access),(support,floor,observation)->worksite.safeFloorReplacement(p,token,support,floor,observation));
    }
    private CellWorkDriver.AccessPort guardedAccess(Permit permit,WorksitePort site,CellWorkDriver.AccessPort access){
        return new CellWorkDriver.AccessPort(){
            public CellWorkDriver.Access check(CellWorkDriver.Work work,WorldCellsPort.Observation o){return access.check(work,o);}
            public boolean restored(CellWorkDriver.Work work,WorldCellsPort.Observation o){
                var token=permit.task();var p=people.require(token.builder());var body=p.body();
                return access.restored(work,o)&&assignments.valid(token)&&people.authorizes(p.id(),body.entity(),body.generation())&&site.safeWorksite(p,token)&&people.authorizes(p.id(),body.entity(),body.generation());
            }
        };
    }
    /** Last owner-thread check at each actual physical boundary, including the paired port.
     * No detached wrapper can retain authority when the person, assignment or site changes. */
    private boolean current(Permit permit,WorksitePort site){
        var task=permit.task();var p=people.require(task.builder());var body=p.body();
        return p.jobGeneration()==permit.jobGeneration()&&people.isBuilder(p.id(),task.tower())&&assignments.valid(task)&&trips.trip(p.id()).isEmpty()
            &&people.authorizes(p.id(),body.entity(),body.generation())&&site.safeWorksite(p,task)&&people.authorizes(p.id(),body.entity(),body.generation());
    }
    private WorldCellsPort guarded(Permit permit,WorldCellsPort delegate,WorksitePort site){
        if(!(delegate instanceof InitialDoorPlacement.Port paired))return WorldCellsPort.guarded(delegate,(intent,expected)->current(permit,site));
        return new InitialDoorPlacement.Port(){
            public Observation observe(CellKey c){return paired.observe(c);}
            public boolean roomExposureAllowed(Collection<CellKey> cells){return current(permit,site)&&paired.roomExposureAllowed(cells);}
            public WriteReadiness preflight(MutationIntent i,Observation o){return paired.preflight(i,o);}
            public WriteResult compareWrite(MutationIntent i,Observation o){return current(permit,site)?paired.compareWrite(i,o):WriteResult.REFUSED_NO_WRITE;}
            public boolean ready(CellGroup g,Map<CellKey,Observation> o){return current(permit,site)&&paired.ready(g,o);}
            public WriteResult compareWrite(CellGroup g,Map<CellKey,Observation> o){return current(permit,site)?paired.compareWrite(g,o):WriteResult.REFUSED_NO_WRITE;}
            public boolean currentPlaced(CellGroup g,Map<CellKey,Observation> o){return current(permit,site)&&paired.currentPlaced(g,o);}
        };
    }
}
