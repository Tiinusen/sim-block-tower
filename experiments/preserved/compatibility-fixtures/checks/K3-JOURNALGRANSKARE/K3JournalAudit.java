package com.simblocktower.foundation;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import java.nio.file.*;
import java.util.*;
/** Offline read-only review of the paired diagnostic's actual domain journal, never a physical oracle. */
public final class K3JournalAudit {
    private static UUID id(long n){return new UUID(0x5342544b33L,n);}
    private static final UUID A=id(105),B=id(205);
    private static void require(boolean b,String why){if(!b)throw new IllegalArgumentException(why);}
    static void audit(Path original)throws Exception{
        require(Files.isRegularFile(original)&&Files.size(original)>0,"missing journal");Path copy=Files.createTempFile("sbt-k3-review-",".journal");
        try{Files.copy(original,copy,StandardCopyOption.REPLACE_EXISTING);List<JournalStore.Transaction> frames;try(var j=new FileJournal(copy)){frames=j.readAll();}
            var offices=new HashSet<String>();var receipts=new HashSet<String>();var earned=new HashMap<String,Event>();long cursor=0;
            for(var frame:frames){int roomEvents=0,receiptEvents=0;
                for(var e:frame.events())switch(e.kind()){
                    case "calendar.cursor.v1" -> cursor=Long.parseLong(e.fields().getFirst());
                    case "office.create.v1" -> {require(offices.add(e.fields().getFirst()),"duplicate office");roomEvents++;}
                    case "commission.phase.v1" -> {require(e.fields().get(1).equals("COMMISSIONED")&&receipts.add(e.fields().getFirst()),"duplicate/nonterminal commission");receiptEvents++;}
                    case "cash.earn.v1" -> {require(cursor==1000&&e.fields().get(12).equals("1000")&&earned.putIfAbsent(e.fields().getFirst(),e)==null,"wrong/duplicate due");require(frame.events().stream().anyMatch(x->x.kind().equals("calendar.series.v1")&&x.fields().getFirst().equals("office-rent:"+e.fields().getFirst())),"missing atomic agenda completion");}
                    default -> {if(e.kind().startsWith("cash.")&&!e.kind().equals("cash.pending.v1"))throw new IllegalArgumentException("unexpected cash event "+e.kind());}
                }
                require(roomEvents==receiptEvents&&roomEvents<=1,"commission not atomic");
            }
            require(offices.equals(Set.of(A.toString(),B.toString()))&&receipts.equals(Set.of(id(104).toString(),id(204).toString()))&&earned.keySet().equals(offices),"missing or extra room/rent identity");
            require(earned.get(A.toString()).fields().get(11).equals("UNKNOWN")&&earned.get(B.toString()).fields().get(11).equals("QUALIFIED"),"unexpected rent outcome");
            try(var r=new SimulationRoot(new FileJournal(copy))){var ka=new SourceKey(A,1);var kb=new SourceKey(B,1);var sa=r.cash.source(ka).orElseThrow();var sb=r.cash.source(kb).orElseThrow();
                require(r.towers.activeCount()==2&&r.calendar.state().orElseThrow().cursor()==1000,"wrong tower/cursor");
                require(sa.earned()==0&&sa.nextPeriod()==1&&sb.earned()==1000&&sb.nextPeriod()==1,"wrong money or period");
                var pending=r.cash.pending(new PendingKey(ka,0)).orElseThrow();require(pending.due()==1000&&pending.amount()==1000&&r.cash.pending(new PendingKey(kb,0)).isEmpty(),"pending mismatch");
                for(long base:List.of(100L,200L)){var o=r.offices.office(id(base+5)).orElseThrow();require(o.phase()==OfficeBook.Phase.ACTIVE&&o.layout().tower().value().equals(id(base+1))&&r.builds.summary(id(base+4)).verified()==80&&r.builds.summary(id(base+30)).verified()==1,"room/fixture mismatch");require(r.calendar.series(OfficeBook.rentSeries(o.layout().room())).orElseThrow().due().orElseThrow()==2000,"next due mismatch");}
            }
            System.out.println("K3_PAIRED_JOURNAL_CONSISTENT; two real office leases in disposable fixture; same due1000; A pending, B earned; physical review and G-U0 authority separate");
        }finally{Files.deleteIfExists(copy);}
    }
    public static void main(String[] args)throws Exception{if(args.length!=1)throw new IllegalArgumentException("usage: K3JournalAudit foundation-v1.journal");audit(Path.of(args[0]));}
}
