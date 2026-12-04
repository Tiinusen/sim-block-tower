package com.simblocktower.foundation;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import java.nio.file.*;
import java.util.*;

/** Independent, read-only replay of copied K3r5 journals. Does not verify physical evidence
 * or equate deliberate UNKNOWN on restart with accepted parity. */
public final class FinalRoomJournalAudit {
    private static UUID id(long n){return new UUID(0x5342544b33L,n);}
    private static final String A=id(105).toString(),B=id(205).toString(),AS=id(104).toString();
    private static void require(boolean v,String why){if(!v)throw new IllegalArgumentException(why);}
    private static List<JournalStore.Transaction> read(Path file)throws Exception{try(var j=new FileJournal(file)){return j.readAll();}}
    private static List<Event> events(List<JournalStore.Transaction> frames,String kind){return frames.stream().flatMap(f->f.events().stream()).filter(e->e.kind().equals(kind)).toList();}
    private static void checkProjection(List<JournalStore.Transaction> frames){
        var builds=events(frames,"logical.build.v1");var closes=events(frames,"logical.close.v1");var stages=events(frames,"cell.stage.v1");
        require(builds.size()==2&&closes.size()==2&&stages.size()==2,"exactly two original receipts and two physical operations");
        var cells=new HashSet<String>();for(var e:builds){var f=e.fields();require(f.get(1).equals(AS)&&f.get(11).equals("air"),"foreign receipt");cells.add(String.join("/",f.subList(2,6)));}
        require(cells.size()==2,"distinct roofs");var stageCells=new HashSet<String>();var operations=new HashSet<String>();for(var e:stages){var f=e.fields();require(f.get(1).equals(id(101).toString())&&f.get(7).equals("air")&&f.get(8).equals("stone"),"unexpected write intent");stageCells.add(String.join("/",f.subList(2,6)));operations.add(f.getFirst());}
        require(stageCells.equals(cells)&&operations.size()==2,"roof operations only");
        var phase=events(frames,"cell.phase.v1");require(phase.size()==4,"two attempted and verified phases only");for(var op:operations)require(phase.stream().filter(e->e.fields().getFirst().equals(op)).map(e->e.fields().get(1)).toList().equals(List.of("ATTEMPTED","VERIFIED")),"operation phases");
        require(events(frames,"logical.conflict.v1").size()==1&&events(frames,"logical.rebase.v1").size()==1&&events(frames,"cell.auditFence.v1").size()==1&&events(frames,"cell.reconcile.v1").size()==1,"foreign conflict and explicit restoration");
        require(closes.stream().map(e->e.fields().getFirst()).collect(java.util.stream.Collectors.toSet()).equals(builds.stream().map(e->e.fields().getFirst()).collect(java.util.stream.Collectors.toSet())),"original receipt identities");
    }
    private static void checkCommission(List<JournalStore.Transaction> frames){
        var offices=new HashSet<String>();int closes=0;boolean firstB=false;for(var frame:frames){for(var e:frame.events())switch(e.kind()){
            case "logical.close.v1" -> {closes++;require(frame.events().stream().anyMatch(x->x.kind().equals("build.phase.v1")&&x.fields().getLast().equals("VERIFIED")),"close without atomic physical confirmation");}
            case "cash.earn.v1" -> {if(e.fields().getFirst().equals(B)&&e.fields().get(12).equals("20000")){require(closes==0&&!offices.contains(A),"A commissioned before first B due");firstB=true;}}
            case "office.create.v1" -> {var room=e.fields().getFirst();require(offices.add(room),"duplicate registration");if(room.equals(A))require(closes==2&&firstB,"A before physical completion or B due");require(frame.events().stream().map(Event::kind).toList().equals(List.of("office.create.v1","commission.phase.v1","room.input.bind-commission.v1")),"profile and commission not atomic");}
            default -> {}
        }}require(offices.equals(Set.of(A,B))&&events(frames,"room.input.bind-commission.v1").size()==2&&events(frames,"room.input.bind.v1").isEmpty(),"two atomic commissions, no separate fixture profile registration");
    }
    private static void checkRent(List<JournalStore.Transaction> frames,boolean resumed){
        Map<String,List<String>> expected=new HashMap<>();expected.put(B,resumed?List.of("QUALIFIED","QUALIFIED","QUALIFIED","QUALIFIED","QUALIFIED"):List.of("QUALIFIED","QUALIFIED","QUALIFIED"));expected.put(A,resumed?List.of("QUALIFIED","NOT_OPERATING","UNKNOWN","QUALIFIED"):List.of("QUALIFIED","NOT_OPERATING"));
        var seen=new HashMap<String,Integer>();var earned=new HashMap<String,Long>();long cursor=0;for(var frame:frames)for(var e:frame.events()){
            if(e.kind().equals("calendar.cursor.v1"))cursor=Long.parseLong(e.fields().getFirst());
            if(e.kind().equals("cash.earn.v1")){var f=e.fields();String room=f.getFirst();int i=seen.getOrDefault(room,0);String status=expected.get(room).get(i);long due=20000L*(i+(room.equals(A)?2:1));long total=earned.getOrDefault(room,0L)+(status.equals("QUALIFIED")?1000:0);
                require(cursor==due&&Long.parseLong(f.get(12))==due&&f.get(11).equals(status)&&Long.parseLong(f.get(5))==total,"original occurrence outcome "+room+"/"+due);require(frame.events().stream().anyMatch(x->x.kind().equals("calendar.series.v1")&&x.fields().getFirst().equals("office-rent:"+room)),"agenda not atomic");seen.put(room,i+1);earned.put(room,total);}
            if(e.kind().startsWith("cash.")&&!Set.of("cash.earn.v1","cash.pending.v1").contains(e.kind()))throw new IllegalArgumentException("unexpected cash event "+e.kind());
        }for(var e:expected.entrySet())require(seen.getOrDefault(e.getKey(),0)==e.getValue().size(),"missing original occurrence");
        var pending=events(frames,"cash.pending.v1");require(pending.size()==(resumed?1:0),"pending count");if(resumed)require(pending.getFirst().fields().subList(0,5).equals(List.of(A,"1","3","80000","1000")),"wrong original unknown");
        var facts=events(frames,"room.input.v1");require(facts.stream().filter(e->e.fields().get(1).equals(A)).map(e->e.fields().getLast()).toList().equals(List.of("FUNCTIONAL","BLOCKED","FUNCTIONAL")),"A input history");require(facts.stream().filter(e->e.fields().get(1).equals(B)).map(e->e.fields().getLast()).toList().equals(List.of("FUNCTIONAL")),"B input history");
    }
    private static void replay(Path file,boolean resumed)throws Exception{try(var root=new SimulationRoot(new FileJournal(file))){require(root.towers.activeCount()==2&&root.logicalBuilds.activeCount()==0&&root.roomInputs.boundProfiles().size()==2&&root.builds.summary(id(104)).allSpecifiedCellsVerified(),"restored authority");var a=new SourceKey(id(105),1);var b=new SourceKey(id(205),1);require(root.cash.source(a).orElseThrow().earned()==(resumed?2000:1000)&&root.cash.source(b).orElseThrow().earned()==(resumed?5000:3000),"replay cash");require(root.cash.pending(new PendingKey(a,3)).isPresent()==resumed,"replay original unknown");}}
    public static void main(String[] args)throws Exception{
        require(args.length==2,"usage: FinalRoomJournalAudit phase1.journal phase2.journal");var a=Files.createTempFile("sbt-final-room-phase1-",".journal");var b=Files.createTempFile("sbt-final-room-phase2-",".journal");
        try{Files.copy(Path.of(args[0]),a,StandardCopyOption.REPLACE_EXISTING);Files.copy(Path.of(args[1]),b,StandardCopyOption.REPLACE_EXISTING);var first=read(a);var second=read(b);require(second.size()>first.size()&&second.subList(0,first.size()).equals(first),"restart journal is not original plus suffix");checkProjection(first);checkProjection(second);checkCommission(first);checkCommission(second);checkRent(first,false);checkRent(second,true);replay(a,false);replay(b,true);System.out.println("K3_FINAL_ROOM_JOURNAL_CONSISTENT; 2 original receipts, 2 world operations, 2 atomic commissions, 9 original rents; A2000/B5000; one original UNKNOWN at 80000; no retroactive money; G-U0 NOT_PASSED");}finally{Files.deleteIfExists(a);Files.deleteIfExists(b);}
    }
}
