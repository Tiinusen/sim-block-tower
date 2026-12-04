package com.simblocktower.foundation;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.progression.ProgressionBook.*;
import java.nio.file.*;
import java.util.*;
public final class ExportHotelPredecessor {
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("oldhotel");Path f=dir.resolve("journal");
        try{
            try(var h=new BusinessEconomySuite.H(new FileJournal(f))){
                HotelSuite.setup(h);var t=new TowerId(new UUID(905,1));var room=new UUID(920,5);
                var p=h.run(()->h.r.people.planCreateManaged(1,"Legacy hotel guest",Depth.VISITOR,new UUID(905,10100)));
                var r=h.r.hotels.room(room).orElseThrow();h.run(()->h.r.hotels.planReserve(room,r.revision(),p.orElseThrow().id(),s->true));
                var rules=List.of(new Rule(2,1,Set.of(),"legacy-fixture"),new Rule(3,1,Set.of(),"legacy-fixture"),new Rule(4,1,Set.of(),"legacy-fixture"),new Rule(5,1,Set.of(),"legacy-fixture"));h.r.progression.installProfile(rules);
                if(!h.run(()->h.r.progression.planAdvance(t,0,rules.getFirst(),x->Optional.of(new Facts(10,Set.of(),OptionalInt.empty(),false)))))throw new AssertionError("legacy star");
            }
            try(var r=new SimulationRoot(new FileJournal(f))){r.exportCheckpoint(Path.of(args[0]));}
        }finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
    }
}
