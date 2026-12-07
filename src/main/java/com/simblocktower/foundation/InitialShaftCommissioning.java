package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.journal.Transition;
import com.simblocktower.foundation.journal.Event;
import com.simblocktower.foundation.construction.BuildPlanRegistry;
import com.simblocktower.foundation.lift.InitialShaftGeometry;
import com.simblocktower.foundation.lift.InitialShaftGeometry.*;
import com.simblocktower.foundation.lift.StationDoor;
import com.simblocktower.foundation.world.WorldCellsPort;
import java.util.*;

/** First-shaft readback and atomic transfer through existing durable owners.
 * No physical writer or passenger/movement authorization. */
public final class InitialShaftCommissioning {
    public enum Status { READY, INVALID_PROPOSAL, ESTATE_OR_SHAFT, CELL_UNOWNED, CELL_CONFLICT, BUILD_CLAIM, PHYSICAL_FENCE, UNLOADED, MISMATCH, BODY_OR_BLOCK_ENTITY, HANDOVER_SCOPE }
    public record Result(Status status,CellKey cell){}
    @FunctionalInterface public interface Clearance { boolean clear(Plan plan); }
    private final SimulationRoot root;
    public InitialShaftCommissioning(SimulationRoot root){this.root=Objects.requireNonNull(root);}
    /** Derive observation footprint without reading the world or installing any state. */
    public Optional<Plan> reviewedProposal(Proposal p){
        if(!root.healthy())return Optional.empty();
        try{
            root.lifts.validateInitialGeometryProposal(p.service(),p.car(),p.station(),p.layout());
            return Optional.of(InitialShaftGeometry.derive(p));
        }catch(IllegalArgumentException|NoSuchElementException|ArithmeticException ex){return Optional.empty();}
    }
    /** Verify every expected cell, including AIR. A durable build claim on a mutable
     * cell is a real cross-owner blocker, not permission to erase that claim. */
    public Result inspect(Proposal p,WorldCellsPort world,Clearance clearance){
        var plan=reviewedProposal(p).orElse(null);
        if(plan==null)return new Result(Status.INVALID_PROPOSAL,null);
        return inspectPlan(plan,world,clearance,Set.of());
    }
    private Result inspectPlan(Plan plan,WorldCellsPort world,Clearance clearance,Set<UUID> sections){
        var cells=plan.cells();
        if(root.scaffolds.hasActiveWithin(cells::contains)||root.logicalBuilds.hasActiveWithin(cells::contains))return new Result(Status.PHYSICAL_FENCE,null);
        for(var cell:cells){var status=logicalCell(plan,cell,sections);if(status!=Status.READY)return new Result(status,cell);}
        if(!world.roomExposureAllowed(cells))return new Result(Status.PHYSICAL_FENCE,null);
        for(var cell:cells){var status=physicalCell(cell,world);if(status!=Status.READY)return new Result(status,cell);}
        return new Result(clearance.clear(plan)?Status.READY:Status.BODY_OR_BLOCK_ENTITY,null);
    }
    private Status logicalCell(Plan p,CellKey cell,Set<UUID> sections){
        var tower=p.proposal().service().tower();
        if(root.towers.ownerAt(cell).filter(tower::equals).isEmpty()||!root.lifts.allowsOrdinaryWrite(cell)||root.builds.transferredServiceAt(cell).isPresent())return Status.ESTATE_OR_SHAFT;
        if(root.world.activeOperation(cell).isPresent()||root.world.hasPhysicalFence(cell)||root.worksites.reservedCell(cell))return Status.PHYSICAL_FENCE;
        var claim=root.builds.claimAt(cell).orElse(null);
        if(claim!=null&&(!root.builds.verifiedTaskOwnershipCurrent(claim)||p.exclusive().contains(cell)&&!sections.contains(claim.section())))return Status.BUILD_CLAIM;
        var owned=root.world.cellState(cell).orElse(null);
        if(owned==null)return Status.CELL_UNOWNED;
        if(owned.quarantined()||!owned.owner().equals(tower)||!expected(p,cell,owned.expected()))return Status.CELL_CONFLICT;
        return Status.READY;
    }
    private static boolean expected(Plan p,CellKey cell,String value){return p.supports().contains(cell)?StationDoor.support(value):Objects.equals(p.exact().get(cell),value);}
    private Status physicalCell(CellKey cell,WorldCellsPort world){
        var sample=world.observe(cell);
        if(sample.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return Status.UNLOADED;
        return root.world.cellState(cell).orElseThrow().expected().equals(sample.fingerprint())?Status.READY:Status.MISMATCH;
    }
    /** Full scope from completed dedicated construction sections. Static walls remain ordinary
     * verified construction. No partial release, ordinary room transfer, or inherited repair. */
    private Set<UUID> handoverSections(Plan plan){
        var sections=new HashSet<UUID>();
        for(var cell:plan.exclusive()){
            var task=root.builds.claimAt(cell).orElseThrow(()->new IllegalArgumentException("missing dedicated shaft claim"));
            sections.add(task.section());
            if(root.repairs.damage(cell).isPresent())throw new IllegalArgumentException("active shaft repair");
        }
        if(sections.isEmpty()||sections.size()>128)throw new IllegalArgumentException("shaft section count");
        var cells=new HashSet<CellKey>();
        for(var section:sections){
            if(root.crewOrders.view(section).filter(v->!v.closed()).isPresent())throw new IllegalArgumentException("shaft crew not returned");
            for(var task:root.builds.shaftTransferTasks(section)){
                if(!task.tower().equals(plan.proposal().service().tower())||!cells.add(task.spec().cell()))throw new IllegalArgumentException("shaft transfer owner/duplicate");
            }
        }
        if(!cells.equals(plan.exclusive()))throw new IllegalArgumentException("whole dedicated sections must equal exclusive shaft scope");
        return Set.copyOf(sections);
    }
    public Result inspectConstructionHandover(Proposal p,WorldCellsPort world,Clearance clearance){
        var plan=reviewedProposal(p).orElse(null);if(plan==null)return new Result(Status.INVALID_PROPOSAL,null);
        Set<UUID> sections;try{sections=handoverSections(plan);}catch(IllegalArgumentException ex){return new Result(Status.HANDOVER_SCOPE,null);}
        return inspectPlan(plan,world,clearance,sections);
    }
    /** The only construction handover producer. One durable frame, no world write or movement grant. */
    public Transition<Boolean> planRegisterConstruction(Proposal p,WorldCellsPort world,Clearance clearance){
        var plan=reviewedProposal(p).orElseThrow(()->new IllegalArgumentException("invalid shaft proposal"));
        var sections=handoverSections(plan);
        var registration=root.lifts.planRegister(p.service(),p.car(),p.station(),p.layout(),(s,l,c,i)->inspectPlan(plan,world,clearance,sections).status()==Status.READY);
        var events=new ArrayList<>(registration.events());
        sections.stream().sorted().forEach(section->events.add(root.builds.shaftTransferEvent(section,p.service().id())));
        return new Transition<>(events,registration.value(),registration.afterInstall());
    }
    /** Cross-owner frame checks apply on live planning and replay. No positive physical inference. */
    void validateHandoverFrame(List<Event> events){
        if(events.stream().noneMatch(e->e.kind().equals(BuildPlanRegistry.SHAFT_TRANSFER)))return;
        var registration=InitialShaftGeometry.registrationPrefix(events);
        if(events.size()<4||events.size()>131)throw new IllegalArgumentException("shaft transfer frame bound");
        var targets=new HashMap<CellKey,String>();var sections=new HashSet<UUID>();
        for(var e:events.subList(3,events.size())){
            var tasks=root.builds.shaftTransferTasksForFrame(e);
            var section=UUID.fromString(e.fields().getFirst());
            if(!e.fields().get(1).equals(registration.service().id().toString())||!sections.add(section)||!root.crewOrders.drainedForShaftTransferFrame(section))throw new IllegalArgumentException("shaft transfer scope/crew identity");
            for(var t:tasks)collectTransferTarget(registration,targets,t);
        }
        if(!InitialShaftGeometry.initialTargetsMatch(registration,targets)||root.logicalBuilds.activeWithinForFrame(targets::containsKey))throw new IllegalArgumentException("incomplete/incorrect shaft targets or active logical work");
    }
    private void collectTransferTarget(InitialShaftGeometry.Registration registration,Map<CellKey,String> targets,BuildPlanRegistry.Task task){
        var cell=task.spec().cell();
        if(!task.tower().equals(registration.service().tower())||targets.putIfAbsent(cell,task.spec().target())!=null)throw new IllegalArgumentException("shaft transfer cell owner/duplicate");
        if(root.worksites.reservedForFrame(cell)||root.scaffolds.activeForFrame(cell)||root.repairs.damageForFrame(cell))throw new IllegalArgumentException("outstanding construction obligations");
    }
    /** Snapshot restore is not a new physical read. Cross-check the conserved owner scope. */
    void validateRestoredHandover(){
        for(var section:root.builds.shaftTransferredSections())if(root.crewOrders.view(section).filter(v->!v.closed()).isPresent())throw new IllegalStateException("restored undrained shaft crew");
        var groups=new HashMap<UUID,Set<CellKey>>();
        for(var entry:root.builds.shaftTransferCells().entrySet())groups.computeIfAbsent(entry.getValue(),k->new HashSet<>()).add(entry.getKey());
        for(var entry:groups.entrySet()){
            var service=root.lifts.service(entry.getKey()).orElseThrow();var layout=root.lifts.layout(entry.getKey()).orElseThrow();
            if(!entry.getValue().equals(InitialShaftGeometry.exclusive(service,layout)))throw new IllegalStateException("incomplete restored shaft transfer");
            if(root.scaffolds.hasActiveWithin(entry.getValue()::contains)||root.logicalBuilds.hasActiveWithin(entry.getValue()::contains))throw new IllegalStateException("restored shaft construction work conflict");
            for(var cell:entry.getValue())if(!restoredCellOwner(cell,service.tower()))throw new IllegalStateException("restored shaft owner conflict");
        }
    }
    private boolean restoredCellOwner(CellKey cell,com.simblocktower.foundation.core.Ids.TowerId tower){
        return root.builds.claimAt(cell).isEmpty()&&root.world.cellState(cell).filter(c->c.owner().equals(tower)).isPresent()&&!root.worksites.reservedCell(cell)&&root.repairs.damage(cell).isEmpty();
    }
    /** Trusted server lane command. Repeat all live checks at planning; Fleet retains
     * its original atomic service/layout/car registration. No direct fixture claim. */
    public Transition<Boolean> planRegister(Proposal p,WorldCellsPort world,Clearance clearance){
        return root.lifts.planRegister(p.service(),p.car(),p.station(),p.layout(),(s,l,c,i)->inspect(p,world,clearance).status()==Status.READY);
    }
}
