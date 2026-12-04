package com.simblocktower.foundation;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.business.ReceptionBook;
import com.simblocktower.foundation.journal.FileJournal;
import java.nio.file.Path;
import java.util.UUID;
/** Compile against unmodified I0.7a production and fixture classes only. */
public final class ExportI07aCheckpoint {
    public static void main(String[] args)throws Exception{
        var path=Path.of(args[0]);
        try(var h=new BusinessEconomySuite.H(new FileJournal(path))){
            h.setup(1,4,64);var t=h.r.towers.activeTowers().getFirst().tower();var c=new CellKey("world",32,65,1);var op=new OperationId(new UUID(0,9911));
            var worker=h.r.reception.post(t,ReceptionBook.Role.MAINTENANCE).orElseThrow();h.world.blocks.put(c,"air");
            h.run(()->h.r.repairs.planReport(op,c,3000,h.world,(d,o)->true));
            h.run(()->h.r.repairs.planStep(c,op,worker.person(),worker.jobGeneration(),h.world,(d,o)->true,(p,d)->true));
        }
        try(var r=new SimulationRoot(new FileJournal(path))){r.exportCheckpoint(Path.of(args[1]));}
    }
}
