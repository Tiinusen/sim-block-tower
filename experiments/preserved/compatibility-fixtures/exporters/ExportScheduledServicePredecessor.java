package com.simblocktower.foundation;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.person.ScheduleBook.*;
import java.nio.file.*;
import java.util.*;
/** Compile and execute with unmodified I0.15a classes only. */
public final class ExportScheduledServicePredecessor {
    public static void main(String[] args)throws Exception{
        Path out=Path.of(args[0]);if(Files.exists(out))throw new IllegalArgumentException("destination exists");
        Path f=Files.createTempFile("sbt-i15a-legacy-visit-",".journal");Files.delete(f);
        var p=new UUID(945,1);var room=new UUID(906,1);var corridor=new UUID(905,10105);
        try{
            try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
                ServiceVisitSuite.setup(h,1,1,1000);
                h.run(()->h.r.people.planCreate(p,"Legacy resident",Depth.PERSISTENT,corridor));
                var v=h.run(()->h.r.visits.planBegin(1,room,p,1,s->true));
                h.run(()->h.r.visits.planQueue(1,v.revision(),s->true,(person,node)->true));
                h.run(()->h.r.schedules.planReplace(p,0,100,2,List.of(new Window(50,90,Kind.NEED,new UUID(905,10100)))));
            }
            try(var r=new SimulationRoot(new FileJournal(f))){r.exportCheckpoint(out);}
        }finally{Files.deleteIfExists(f);}
    }
}
