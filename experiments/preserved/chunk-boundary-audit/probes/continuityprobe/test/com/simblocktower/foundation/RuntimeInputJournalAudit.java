package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import java.nio.file.*;
import java.util.*;

/** Independent offline review of K3r4; reads copied journal and replays actual reducers.
 * Does not prove physical observation, Mixin completeness, or general production authority. */
public final class RuntimeInputJournalAudit {
    private static UUID id(long n){return new UUID(0x5342544b33L,n);}
    private static final long INTERVAL=20000;
    private static final List<String> A=List.of("QUALIFIED","NOT_OPERATING","NOT_OPERATING","QUALIFIED","UNKNOWN","QUALIFIED");
    private static final List<String> B=List.of("QUALIFIED","NOT_OPERATING","QUALIFIED","QUALIFIED","QUALIFIED","QUALIFIED");
    private static void require(boolean v,String why){if(!v)throw new IllegalArgumentException(why);}
    private static void replay(Path copy)throws Exception{
        try(var r=new SimulationRoot(new FileJournal(copy))){
            require(r.towers.activeCount()==2&&r.roomInputs.retainedFacts()==2&&r.logicalBuilds.activeCount()==0,"replay active state");
            for(long n:new long[]{105,205}){var key=new SourceKey(id(n),1);var cash=r.cash.source(key).orElseThrow();
                require(cash.nextPeriod()==6&&cash.earned()==(n==105?3000:5000),"replay cash");
                var room=r.offices.office(id(n)).orElseThrow();require(room.phase()==OfficeBook.Phase.ACTIVE,"room identity");
                var fact=r.roomInputs.lastFact(room.layout().section()).orElseThrow();require(fact.revision()==3&&fact.condition()==RoomInputBook.Condition.FUNCTIONAL,"last committed actual input");
                for(int i=0;i<6;i++)require(r.cash.pending(new PendingKey(key,i)).isPresent()==(n==105&&i==4),"pending not exactly original unknown occurrence");
            }
        }
    }
    private static void checkRent(Map<String,Event> rent,long n,List<String> expected){long total=0;
        for(int i=0;i<expected.size();i++){long due=INTERVAL*(i+1);var e=rent.get(id(n)+"/"+due);require(e!=null,"missing original occurrence");var f=e.fields();String status=expected.get(i);if(status.equals("QUALIFIED"))total+=1000;
            require(f.get(11).equals(status)&&f.get(5).equals(Long.toString(total)),"wrong income or status at "+due+" room="+n);}
    }
    public static void main(String[] args)throws Exception{
        require(args.length==1,"usage: RuntimeInputJournalAudit journal");Path src=Path.of(args[0]);require(Files.size(src)>0,"empty journal");var copy=Files.createTempFile("sbt-k3-runtime-review-",".journal");
        try{Files.copy(src,copy,StandardCopyOption.REPLACE_EXISTING);List<JournalStore.Transaction> frames;try(var j=new FileJournal(copy)){frames=j.readAll();}
            var rent=new HashMap<String,Event>();var inputs=new HashMap<String,List<String>>();var offices=new HashSet<String>();var pending=new ArrayList<String>();long cursor=0;
            for(var frame:frames)for(var e:frame.events())switch(e.kind()){
                case "calendar.cursor.v1" -> cursor=Long.parseLong(e.fields().getFirst());
                case "office.create.v1" -> require(offices.add(e.fields().getFirst()),"duplicate room registration");
                case "room.input.v1" -> {var f=e.fields();require(Long.parseLong(f.get(5))==cursor&&Long.parseLong(f.get(6))==cursor,"actual input at original cursor");inputs.computeIfAbsent(f.get(1),k->new ArrayList<>()).add(f.get(7));}
                case "cash.earn.v1" -> {var f=e.fields();require(cursor==Long.parseLong(f.get(12)),"wrong occurrence cursor");require(rent.putIfAbsent(f.getFirst()+"/"+cursor,e)==null,"duplicate rent");require(frame.events().stream().anyMatch(a->a.kind().equals("calendar.series.v1")&&a.fields().getFirst().equals("office-rent:"+f.getFirst())),"agenda not atomic");}
                case "cash.pending.v1" -> {var f=e.fields();require(f.get(1).equals("1")&&f.get(2).equals("4")&&f.get(3).equals("100000")&&f.get(4).equals("1000"),"unexpected pending shape");pending.add(f.getFirst());require(frame.events().stream().anyMatch(x->x.kind().equals("cash.earn.v1")&&x.fields().getFirst().equals(f.getFirst())),"pending without ordinary rent");}
                default -> {require(!e.kind().startsWith("cash.")&&!e.kind().startsWith("logical."),"unexpected economic or projection event "+e.kind());}
            }
            require(offices.equals(Set.of(id(105).toString(),id(205).toString()))&&rent.size()==12,"room/rent count");require(pending.equals(List.of(id(105).toString())),"exactly one pending");
            for(long n:new long[]{105,205})require(inputs.get(id(n).toString()).equals(List.of("FUNCTIONAL","BLOCKED","FUNCTIONAL")),"actual input sequence");
            checkRent(rent,105,A);checkRent(rent,205,B);replay(copy);
            System.out.println("K3_RUNTIME_INPUT_JOURNAL_CONSISTENT; 12 original periods; six actual condition transitions; A=3000 B=5000; one original UNKNOWN; no retroactive money; scoped evidence only");
        }finally{Files.deleteIfExists(copy);}
    }
}
