package com.simblocktower.foundation;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.FileJournal;
import java.nio.file.Path;
import java.util.*;
/** Compile against unmodified I0.8b production + fixture classes only. */
public final class ExportI08bScaffoldCheckpoint {
    public static void main(String[] args)throws Exception{
        Path journal=Path.of(args[0]);
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))){
            h.setup(1,4,64);var tower=new TowerId(new UUID(905,1));var cell=new CellKey("world",33,65,1);
            var floor=new Section(new UUID(922,1),tower,Kind.SHELL,Policy.STRICT,List.of(new Spec(cell,"stone",List.of())));
            h.run(()->h.r.builds.planRegister(floor));var support=new ScaffoldSupportRegistry.Spec(new UUID(922,2),tower,cell,"air","scaffold");
            h.run(()->h.r.scaffolds.planRequest(support,new UUID(922,3),(s,b)->true));
            for(int i=0;i<8&&h.r.scaffolds.view(support.id()).orElseThrow().state()!=ScaffoldSupportRegistry.State.SUPPORTED;i++)h.run(()->h.r.scaffolds.planCreateStep(support.id(),h.world,(w,o)->CellWorkDriver.Access.ALLOW));
            if(!h.r.resources.fenced(cell))throw new AssertionError("old scaffold not supported");
        }
        try(var r=new SimulationRoot(new FileJournal(journal))){r.exportCheckpoint(Path.of(args[1]));}
    }
}
