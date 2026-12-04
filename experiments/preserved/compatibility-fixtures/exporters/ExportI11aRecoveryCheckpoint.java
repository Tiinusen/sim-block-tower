package com.simblocktower.foundation;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.journal.FileJournal;
import java.nio.file.Path;
import java.util.*;
/** Compile against unchanged I0.11a, not the current production classes. */
public final class ExportI11aRecoveryCheckpoint {
 public static void main(String[] args)throws Exception{
  var file=Path.of(args[0]);var t=new TowerId(new UUID(905,1));var section=new UUID(905,1800000);var cell=new CellKey("world",33,65,1);
  try(var h=new BusinessEconomySuite.H(new FileJournal(file))){h.setup(1,4,64);h.run(()->h.r.builds.planRegister(new Section(section,t,Kind.ROOM,Policy.STRICT,List.of(new Spec(cell,"stone",List.of())))));var token=h.r.buildAssignments.assign(new UUID(905,1800001),t,section,cell,1000).orElseThrow();var access=(CellWorkDriver.AccessPort)(w,o)->CellWorkDriver.Access.ALLOW;for(int i=0;i<2;i++)h.run(()->h.r.buildExecutor.planStep(token,h.world,access));h.world.blocks.put(cell,"foreign");h.run(()->h.r.buildExecutor.planStep(token,h.world,access));if(h.r.world.operation(h.r.builds.task(section,cell).orElseThrow().work().operation()).orElseThrow().phase()!=WorldMutationGateway.Phase.QUARANTINED)throw new AssertionError("old terminal operation");}
  try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(Path.of(args[1]));}
 }
}
