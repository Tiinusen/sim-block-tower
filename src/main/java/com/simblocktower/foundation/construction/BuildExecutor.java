package com.simblocktower.foundation.construction;

import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.world.WorldCellsPort;
import static com.simblocktower.foundation.construction.CellWorkDriver.*;

/** One bounded task microstep; no wait for world or other builder on the command lane. */
public final class BuildExecutor {
    private final JournalEngine journal;
    private final BuildPlanRegistry plans;
    private final BuildAssignments assignments;
    private final CellWorkDriver driver;
    private final ScaffoldSupportRegistry scaffolds;
    private final InitialDoorPlacement initialDoors;
    public BuildExecutor(JournalEngine journal,BuildPlanRegistry plans,BuildAssignments assignments,CellWorkDriver driver,ScaffoldSupportRegistry scaffolds,InitialDoorPlacement initialDoors){this.journal=journal;this.plans=plans;this.assignments=assignments;this.driver=driver;this.scaffolds=scaffolds;this.initialDoors=initialDoors;}
    private Transition<Step> planRecovery(BuildPlanRegistry.Task task,WorldCellsPort port,AccessPort access){
        var cell=plans.recoveryCell(task);if(cell==null)return null;
        var o=port.observe(task.spec().cell());if(!cell.expected().equals(o.fingerprint())||!driver.recoveryAllowed(task.work(),port,access,o))return null;
        return cell.quarantined()?plans.planRestoreBaseline(task,port,o):plans.planRenewAttempt(task,port,o);
    }
    public Transition<Step> planStep(BuildAssignments.Token token,WorldCellsPort world,AccessPort access){
        return planStep(token,world,access,(support,floor,observation)->false);
    }
    public Transition<Step> planStep(BuildAssignments.Token token,WorldCellsPort world,AccessPort access,ScaffoldSupportRegistry.FloorProof floorProof){
        return planStep(token,world,access,floorProof,false);
    }
    Transition<Step> planCrewStep(BuildAssignments.Token token,WorldCellsPort world,AccessPort access,ScaffoldSupportRegistry.FloorProof floorProof){return planStep(token,world,access,floorProof,true);}
    private Transition<Step> planStep(BuildAssignments.Token token,WorldCellsPort world,AccessPort access,ScaffoldSupportRegistry.FloorProof floorProof,boolean crew){
        journal.requirePlanning();
        if(!assignments.valid(token))return done(Status.BLOCKED,"STALE_WORK_ASSIGNMENT");
        var task=plans.task(token.section(),token.cell()).orElseThrow();
        if(initialDoors.reservedLeaf(token.cell()))return planDoor(token,world,access,crew);
        if(!plans.physicalPrerequisites(task,world))return done(Status.BLOCKED,"PREREQUISITE_NOT_CURRENTLY_VERIFIED");
        if(scaffolds.hasActive(task.spec().cell())){
            var step=scaffolds.planFloorStep(task,world,access,floorProof);
            return step.value().status()==Status.VERIFIED?step.after(()->assignments.release(token)):step;
        }
        var recovery=planRecovery(task,world,access);if(recovery!=null)return recovery;
        var step=driver.planStep(task.work(),world,access);
        if(step.value().status()!=Status.VERIFIED)return step;
        if(!step.events().isEmpty())throw new IllegalStateException("confirmation requires fresh no-write readback");
        return Transition.of(step.value(),plans.confirmation(task)).after(()->assignments.release(token));
    }
    private Transition<Step> planDoor(BuildAssignments.Token t,WorldCellsPort world,AccessPort access,boolean crew){
        if(!(world instanceof InitialDoorPlacement.Port paired))return done(Status.BLOCKED,"INITIAL_DOOR_PAIRED_PORT_REQUIRED");
        return crew?initialDoors.planCrewStep(t,paired,access):initialDoors.planStep(t,paired,access);
    }
    public Transition<Boolean> planRecoverFloor(BuildAssignments.Token token,long expectedEpoch,WorldCellsPort world,ScaffoldSupportRegistry.FloorRecoveryProof proof){
        journal.requirePlanning();if(!assignments.valid(token))return Transition.done(false);
        var task=plans.task(token.section(),token.cell()).orElseThrow();if(!plans.physicalPrerequisites(task,world))return Transition.done(false);
        var result=scaffolds.planRecoverFloor(task,expectedEpoch,world,proof);
        return result.value()?result.after(()->assignments.release(token)):result;
    }
}
