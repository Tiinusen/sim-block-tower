package com.simblocktower.foundation;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import java.nio.file.Path;
import java.util.*;
/** Compile against unmodified I0.9a production and fixture classes only. */
public final class ExportI09aCheckpoint {
    public static void main(String[] args)throws Exception{
        var path=Path.of(args[0]);
        try(var h=new BusinessEconomySuite.H(new FileJournal(path))){
            h.setup(1,4,64);var p=h.run(()->h.r.people.planCreate(new UUID(905,79101),"legacy builder",Depth.PERSISTENT,new UUID(905,10100)));
            h.run(()->h.r.people.planEmployment(p.id(),p.revision(),new Job(Employment.TOWER,new TowerId(new UUID(905,1)),"BUILDER")));
            var current=h.r.people.require(p.id());h.run(()->h.r.trips.planStart(p.id(),current.revision(),new UUID(905,10101),Set.of(Mode.WALK),256));
            var s=h.section(1,1,com.simblocktower.foundation.construction.BuildPlanRegistry.Kind.ROOM);h.run(()->h.r.builds.planRegister(s));
        }
        try(var r=new SimulationRoot(new FileJournal(path))){r.exportCheckpoint(Path.of(args[1]));}
    }
}
