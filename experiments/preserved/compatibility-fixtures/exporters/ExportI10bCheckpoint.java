package com.simblocktower.foundation;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.Kind;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import java.nio.file.Path;
import java.util.UUID;
/** Compile against the unchanged I0.10b production and fixture classes. */
public final class ExportI10bCheckpoint {
    public static void main(String[] args)throws Exception{
        Path file=Path.of(args[0]);
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){h.setup(1,4,64);var s=h.section(1,1,Kind.ROOM);var buyer=new UUID(905,101);var o=new CrewOrders.Order(s.id(),s.tower(),buyer,h.r.towers.membership(buyer).orElseThrow().generation(),new UUID(905,120099),1000,1,new UUID(905,10104));h.run(()->h.r.crewOrders.planPurchase(new Actor(buyer,false),o,s,(x,y)->true));}
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(Path.of(args[1]));}
    }
}
