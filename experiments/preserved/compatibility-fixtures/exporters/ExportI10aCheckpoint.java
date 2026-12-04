package com.simblocktower.foundation;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import java.nio.file.Path;
import java.util.*;
/** Compile against the unchanged I0.10a original production and fixture classes. */
public final class ExportI10aCheckpoint {
    public static void main(String[] args)throws Exception{
        Path file=Path.of(args[0]);
        try(var h=new BusinessEconomySuite.H(new FileJournal(file))){h.setup(1,4,64);var id=new UUID(905,97801);var t=new TowerId(new UUID(905,1));var p=h.run(()->h.r.people.planCreate(id,"Legacy builder",Depth.PERSISTENT,new UUID(905,10104)));h.run(()->h.r.people.planEmployment(id,p.revision(),new Job(Employment.TOWER,t,"BUILDER")));var s=h.section(1,1,Kind.ROOM);h.run(()->h.r.builds.planRegister(s));h.run(()->h.r.worksites.planAssign(id,t,s.id(),s.specs().getFirst().cell(),new UUID(905,10106),Set.of(Mode.WALK),256,new WorksiteBook.SitePort(){public Optional<UUID> candidate(Person p,Task task){return Optional.of(new UUID(905,10106));}public boolean clear(Person p,WorksiteBook.Mandate m){return true;}}));}
        try(var r=new SimulationRoot(new FileJournal(file))){r.exportCheckpoint(Path.of(args[1]));}
    }
}
