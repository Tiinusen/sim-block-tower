package com.simblocktower.foundation;
import java.nio.file.*;
import java.lang.reflect.*;
import com.simblocktower.foundation.construction.WorksiteBook;
import com.simblocktower.foundation.journal.FileJournal;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
/** Export a real I0.13a checkpoint with an active, untimed builder mandate. */
public class ExportTimedPredecessor {
    public static void main(String[] args)throws Exception {
        Path target=Path.of(args[0]);Path journal=Files.createTempFile("sbt-i013a-", ".journal");Files.delete(journal);
        try(var h=new BusinessEconomySuite.H(new FileJournal(journal))) {
            var setup=WorksiteSuite.class.getDeclaredMethod("setup",BusinessEconomySuite.H.class,int.class,Mode.class,int.class);setup.setAccessible(true);setup.invoke(null,h,1,Mode.STAIRS,1);
            var loc=Class.forName("com.simblocktower.foundation.WorksiteSuite$Locations");var ctor=loc.getDeclaredConstructor();ctor.setAccessible(true);
            var assign=WorksiteSuite.class.getDeclaredMethod("assign",BusinessEconomySuite.H.class,int.class,int.class,loc);assign.setAccessible(true);
            var m=(WorksiteBook.Mandate)assign.invoke(null,h,1,1,ctor.newInstance());
            if(h.r.trips.trip(m.builder()).isEmpty())throw new AssertionError("expected travelling builder");
            h.run(()->h.r.schedules.planReplace(m.builder(),0,1000,10,java.util.List.of(new com.simblocktower.foundation.person.ScheduleBook.Window(0,1000,com.simblocktower.foundation.person.ScheduleBook.Kind.WORK,m.anchor()))));
        }
        try(var r=new SimulationRoot(new FileJournal(journal))){r.exportCheckpoint(target);}
        Files.delete(journal);System.out.println("EXPORTED I0.13a active worksite + trip: "+target);
    }
}
