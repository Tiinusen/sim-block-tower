package com.simblocktower.foundation;
import com.simblocktower.foundation.business.ReceptionBook;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.security.HazardBook;
import java.nio.file.*;
import java.util.*;
/** Compile and run against the original I0.13b source only. */
public class ExportIncidentPredecessor {
    public static void main(String[] args)throws Exception{
        Path target=Path.of(args[0]);if(Files.exists(target))throw new IllegalArgumentException("destination exists");
        Path dir=Files.createTempDirectory("sbt-i13b-predecessor");Path file=dir.resolve("journal");
        try{
            try(var h=new BusinessEconomySuite.H(new FileJournal(file))){
                h.setup(1,4,64);var tower=h.r.towers.activeTowers().getFirst().tower();
                var c=new CellKey("world",32,65,1);var id=new OperationId(new UUID(907,1));var worker=h.r.reception.post(tower,ReceptionBook.Role.MAINTENANCE).orElseThrow();
                h.world.blocks.put(c,"air");h.run(()->h.r.repairs.planReport(id,c,2000,h.world,(d,o)->true));
                h.run(()->h.r.repairs.planStep(c,id,worker.person(),worker.jobGeneration(),h.world,(d,o)->true,(p,d)->true));
                var l=h.r.reception.layout(tower).orElseThrow();var g=h.r.reception.post(tower,ReceptionBook.Role.GUARD).orElseThrow();
                h.run(()->h.r.searches.planStart(tower,1,List.of(l.station(ReceptionBook.Role.GUARD),l.station(ReceptionBook.Role.CASHIER)),(t,n)->true));
                var a=h.run(()->h.r.searches.planAssign(tower,1,l.station(ReceptionBook.Role.GUARD),0,g.person(),g.jobGeneration(),64));h.run(()->h.r.searches.planInspect(a,(p,n)->true));
                var fire=new HazardBook.Key(tower,1);var bomb=new HazardBook.Key(tower,2);
                h.run(()->h.r.hazards.planOpen(fire,HazardBook.Kind.FIRE,new CellKey("world",32,65,2),-1,x->true));
                h.run(()->h.r.hazards.planOpen(bomb,HazardBook.Kind.BOMB,new CellKey("world",33,65,2),10,x->true));
                h.run(()->h.r.hazards.planClear(h.r.hazards.hazard(bomb).orElseThrow(),x->true));
            }
            try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(target);}
        }finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
    }
}
