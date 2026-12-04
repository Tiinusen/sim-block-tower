import com.simblocktower.core.VisitorJournal;
import java.nio.file.*;
import java.util.*;
public class VisitorJournalTest {
    static void ok(boolean test,String message){if(!test)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        Path folder=Files.createTempDirectory("sbt-visitor-ledger");Path file=folder.resolve("visitors.dat");
        UUID tower=UUID.randomUUID(),a=UUID.randomUUID(),b=UUID.randomUUID();
        var data=new VisitorJournal.Snapshot(List.of(new VisitorJournal.Traveller(a,tower,false,true,0,12,true,null,false),new VisitorJournal.Traveller(b,tower,true,false,4,-7,false,UUID.randomUUID(),true)),
            List.of(new VisitorJournal.Count(tower,124,8,4,1,0)));
        VisitorJournal.save(file,data);ok(VisitorJournal.load(file).equals(data),"exact checkpoint");
        VisitorJournal.save(file,new VisitorJournal.Snapshot(List.of(),List.of()));
        byte[] broken=Files.readAllBytes(file);broken[3]^=1;Files.write(file,broken);
        boolean rejected=false;try{VisitorJournal.load(file);}catch(java.io.IOException ex){rejected=true;}
        ok(rejected,"checksum prevents silent amnesia");
        ok(VisitorJournal.loadWithBackup(file).equals(data),"fallback to last good backup");
        VisitorJournal.save(file,new VisitorJournal.Snapshot(List.of(),List.of()));
        ok(VisitorJournal.load(file).travellers().isEmpty(),"fresh primary after torn save");
        ok(VisitorJournal.load(file.resolveSibling("visitors.dat.bak")).equals(data),
            "saving after recovery must not overwrite the last good backup with corrupt primary");
        ok(VisitorJournal.load(folder.resolve("missing.dat")).travellers().isEmpty(),"old saves have no ledger");
        System.out.println("PASS visitor journal: atomic codec, integrity, backup, old-world fallback");
    }
}
