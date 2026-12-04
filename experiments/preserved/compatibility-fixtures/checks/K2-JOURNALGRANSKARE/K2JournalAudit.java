package com.simblocktower.foundation;

import com.simblocktower.foundation.business.OfficeBook;
import com.simblocktower.foundation.business.RoomCommissioning;
import com.simblocktower.foundation.journal.FileJournal;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Offline consistency review of I0.17b K2 evidence, not a physical oracle. No writes to original files. */
public final class K2JournalAudit {
    static UUID id(long n){return new UUID(0x5342544b32L,n);}
    private static void require(boolean ok,String reason){if(!ok)throw new IllegalArgumentException(reason);}
    private static long number(String detail,String key){var m=Pattern.compile(Pattern.quote(key)+"([0-9]+)").matcher(detail);require(m.find(),"missing "+key);return Long.parseLong(m.group(1));}
    record Trace(long absentCursor,long registeredCursor){}
    static Trace trace(Path path)throws Exception{
        var names=List.of("SAVE","START","FIXTURE","DOOR_DYNAMIC_LIMITATION","INGRESS","ABSENT","REGISTERED","COMPLETE","STOP");
        int next=0;UUID run=null;long absent=-1,registered=-1;
        for(String line:Files.readAllLines(path)){
            var f=line.split("\\t",4);require(f.length==4,"malformed evidence row");java.time.Instant.parse(f[0]);var actual=UUID.fromString(f[1]);
            if(run==null)run=actual;require(run.equals(actual),"mixed run identities");
            if(f[2].equals("STEP"))continue;
            require(next<names.size()&&names.get(next).equals(f[2]),"unexpected/missing milestone: "+f[2]);next++;
            switch(f[2]){
                case "ABSENT" -> {absent=number(f[3],"logical cursor=");require(number(f[3],"commission attempts=")>0&&f[3].contains("SAFE_PENDING_NOT_PARITY"),"absence evidence scope");}
                case "REGISTERED" -> {registered=number(f[3],"cursor=");require(number(f[3],"writes=")==0,"product write reported");}
                case "COMPLETE" -> require(f[3].startsWith("PASS_K2_SCOPED;")&&f[3].contains("G-U0=NOT_RUN"),"not a completed scoped pass");
                default -> {}
            }
        }
        require(next==names.size()&&absent>=0&&registered>=absent,"incomplete or reversed trace");return new Trace(absent,registered);
    }
    static void audit(Path evidence,Path journal)throws Exception{
        var t=trace(evidence);require(Files.isRegularFile(journal)&&Files.size(journal)>0,"missing journal");
        Path copy=Files.createTempFile("sbt-k2-review-",".journal");
        try{
            Files.copy(journal,copy,StandardCopyOption.REPLACE_EXISTING);
            List<com.simblocktower.foundation.journal.JournalStore.Transaction> frames;
            try(var store=new FileJournal(copy)){frames=store.readAll();}
            long cursor=0;int offices=0,commission=0;long commissionAt=-1;
            for(var frame:frames){int roomEvents=0,receiptEvents=0;
                for(var e:frame.events()){
                    switch(e.kind()){
                        case "calendar.cursor.v1" -> cursor=Long.parseLong(e.fields().getFirst());
                        case "office.create.v1" -> {require(e.fields().getFirst().equals(id(5).toString()),"unexpected office");roomEvents++;offices++;}
                        case "commission.phase.v1" -> {require(e.fields().equals(List.of(id(4).toString(),"COMMISSIONED")),"unexpected commission phase");receiptEvents++;commission++;commissionAt=cursor;}
                        case "cell.stage.v1","office.update.v1" -> throw new IllegalArgumentException("unexpected staged mutation or lease: "+e.kind());
                        default -> {if(e.kind().startsWith("cash."))throw new IllegalArgumentException("unexpected cash event");}
                    }
                }
                require(roomEvents==receiptEvents&&roomEvents<=1,"registration not paired with commission receipt");
            }
            require(offices==1&&commission==1&&commissionAt>=t.absentCursor()&&commissionAt<=t.registeredCursor(),"commission count or cursor inconsistent with trace");
            try(var root=new SimulationRoot(new FileJournal(copy))){
                var office=root.offices.office(id(5)).orElseThrow();var view=root.commissioning.view(id(4)).orElseThrow();
                require(office.phase()==OfficeBook.Phase.AVAILABLE&&office.layout().tower().value().equals(id(1))&&office.layout().section().equals(id(4)),"unexpected office state");
                require(view.phase()==RoomCommissioning.Phase.COMMISSIONED&&root.builds.summary(id(4)).verified()==80,"missing 80 verified cells or commission");
                require(root.calendar.state().orElseThrow().cursor()>=t.registeredCursor(),"journal predates registration log");
            }
            System.out.println("K2_TRACE_AND_JOURNAL_CONSISTENT; one ordinary office, one commission, cursor="+commissionAt+"; PHYSICAL_EVIDENCE_REVIEW_REQUIRED; G-U0=NOT_RUN");
        }finally{Files.deleteIfExists(copy);}
    }
    public static void main(String[] args)throws Exception{if(args.length!=2)throw new IllegalArgumentException("usage: K2JournalAudit events-<run>.tsv foundation-v1.journal");audit(Path.of(args[0]),Path.of(args[1]));}
}
