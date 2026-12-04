package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.scheduler.DurableScheduler;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.io.IOException;

/** Actual filesystem, exclusive owner and child-JVM process termination at cutover boundaries.
 * Not a hardware power-loss test, and no Minecraft save is touched. */
public final class HeadlessSaveSuite {
    private static int checks,groups;
    private static final UUID SAVE=new UUID(710,1);
    private static final OperationId JOB=DurableScheduler.managedId(1);
    private static final DurableScheduler.Job PAYLOAD=new DurableScheduler.Job(JOB,new TowerId(new UUID(710,2)),0,"persisted-work");
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static void pass(String why){groups++;System.out.println("PASS_JVM_HEADLESS_SAVE "+why);}
    @FunctionalInterface interface Action{void run()throws Exception;}
    private static void reject(Action action,String why)throws Exception{
        boolean denied=false;try{action.run();}catch(IOException|IllegalStateException|IllegalArgumentException e){denied=true;}
        ok(denied,why);
    }
    private static void seed(Path dir)throws Exception{
        try(var save=new HeadlessSave(dir,SAVE)){
            var r=save.openRoot();ok(r.scheduler.scheduleManagedBatch(List.of(PAYLOAD))==1,"seed managed job");
            var claims=r.scheduler.claimBatch(0,1,16,10);ok(claims.size()==1,"claim");ok(r.scheduler.acknowledgeBatch(claims,0)==1,"ack");
            ok(r.scheduler.retireManagedBatch(List.of(JOB))==1,"retire");save.closeRoot();
        }
    }
    private static void retained(Path dir)throws Exception{
        try(var save=new HeadlessSave(dir,SAVE)){
            var r=save.openRoot();ok(r.scheduler.retired(JOB),"old work stays retired");ok(r.scheduler.scheduleManagedBatch(List.of(PAYLOAD))==0,"cannot resurrect");save.closeRoot();
        }
    }
    private static void actualProcessAbort(Path dir,HeadlessSave.Stage stage)throws Exception{
        seed(dir);Path old;
        try(var save=new HeadlessSave(dir,SAVE)){old=save.activePath();}
        String java=Path.of(System.getProperty("java.home"),"bin","java").toString();
        var child=new ProcessBuilder(java,"-cp",System.getProperty("java.class.path"),HeadlessSaveSuite.class.getName(),"child",dir.toString(),stage.name()).inheritIO().start();
        if(!child.waitFor(20,TimeUnit.SECONDS)){child.destroyForcibly();child.waitFor();throw new AssertionError("child deadline");}
        ok(child.exitValue()==77,"abrupt process termination at "+stage);
        try(var save=new HeadlessSave(dir,SAVE)){
            ok(save.activePath().equals(old)==(stage!=HeadlessSave.Stage.POINTER_REPLACED),"selected generation at "+stage);
            ok(Files.isRegularFile(old),"old archive retained");var root=save.openRoot();ok(root.scheduler.retired(JOB),"selected generation preserves retired ID");save.closeRoot();
            // Retrying the whole operation is safe; no deterministic filename reused from an orphan.
            var next=save.rotate();ok(next.verifiedSequence()==next.baseSequence()+1,"successful retry");
        }
        retained(dir);
    }
    private static void child(Path dir,HeadlessSave.Stage stage)throws Exception{
        try(var save=new HeadlessSave(dir,SAVE)){save.rotate(s->{if(s==stage)Runtime.getRuntime().halt(77);});}
        throw new AssertionError("fault stage not reached");
    }
    private static void rejectedSelection(Path base)throws Exception{
        Path dir=base.resolve("selected");seed(dir);Path active;
        try(var save=new HeadlessSave(dir,SAVE)){
            reject(()->{try(var ignored=new HeadlessSave(dir,SAVE)){}},"exclusive directory lock");
            var r=save.openRoot();reject(save::rotate,"no rotation during root lifetime");reject(save::openRoot,"no second root");
            save.closeRoot();save.rotate();active=save.activePath();
        }
        reject(()->{try(var ignored=new HeadlessSave(dir,new UUID(710,999))){}},"wrong save identity");
        Files.delete(active);reject(()->{try(var ignored=new HeadlessSave(dir,SAVE)){}},"no fallback when selected generation missing");
        Files.delete(dir.resolve("CURRENT"));reject(()->{try(var ignored=new HeadlessSave(dir,SAVE)){}},"no new save over orphaned generations");
        pass("exclusive managed owner, active root fence, identity and missing generation fail closed");
    }
    private static void corruptedCandidate(Path dir)throws Exception{
        seed(dir);Path old;
        try(var save=new HeadlessSave(dir,SAVE)){
            old=save.activePath();reject(()->save.rotate(stage->{
                if(stage!=HeadlessSave.Stage.CANDIDATE_WRITTEN)return;
                try(var files=Files.list(dir)){
                    Path candidate=files.filter(p->p.toString().endsWith(".journal")&&!p.equals(old)).findFirst().orElseThrow();
                    byte[] data=Files.readAllBytes(candidate);data[data.length/2]^=1;Files.write(candidate,data);
                }catch(IOException e){throw new IllegalStateException(e);}
            }),"candidate fails verification");
            reject(save::openRoot,"failed rotation handle cannot continue");
        }
        try(var save=new HeadlessSave(dir,SAVE)){ok(save.activePath().equals(old),"corrupt candidate never published");}
        retained(dir);pass("corrupt candidate rejected before pointer replacement");
    }
    private static SimulationRoot nativeRoot(Path path,UUID save,Optional<SaveIdentity.WorldBoundary> boundary,boolean fresh)throws IOException{
        return new SimulationRoot(new FileJournal(path),java.util.random.RandomGenerator.getDefault(),null,new SaveIdentity.WorldStartup(save,boundary,fresh));
    }
    private static void nativeBoundary(Path base)throws Exception{
        var path=base.resolve("native.journal");SaveIdentity.WorldBoundary boundary;
        try(var r=nativeRoot(path,SAVE,Optional.empty(),true)){
            ok(r.saveIdentity.matchedStartupBoundary().isEmpty(),"fresh save no authority");var lane=r.enableRuntime(16);
            ok(lane.sealWorldAfterDrain(r.saveIdentity,"a".repeat(64)).isEmpty(),"cannot seal during gameplay");lane.cancelQueuedForShutdown();
            var ticket=lane.sealWorldAfterDrain(r.saveIdentity,"a".repeat(64)).orElseThrow();ok(lane.submit(()->Transition.of(true)).isEmpty(),"no gameplay after stop");
            long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(10);while(!lane.idle()){lane.pump();if(System.nanoTime()>until)throw new AssertionError("seal deadline");Thread.sleep(1);}
            boundary=ticket.value();ok(lane.sealWorldAfterDrain(r.saveIdentity,"b".repeat(64)).isEmpty(),"one final seal");
        }
        try(var store=new FileJournal(path)){var tx=store.readAll().getLast();ok(tx.sequence()==boundary.sequence()&&tx.events().size()==1&&tx.events().getFirst().kind().equals("save.world.seal.v1"),"seal exact final sequence");}
        var copy=base.resolve("native-copy.journal");Files.copy(path,copy);
        try(var r=nativeRoot(copy,SAVE,Optional.of(boundary),false)){ok(r.saveIdentity.matchedStartupBoundary().orElseThrow().equals(boundary),"exact native marker matches");}
        try(var r=nativeRoot(copy,SAVE,Optional.of(boundary),false)){ok(r.saveIdentity.matchedStartupBoundary().isEmpty(),"consumed marker never reused");}
        reject(()->{try(var ignored=nativeRoot(path,new UUID(710,999),Optional.empty(),false)){ }},"wrong native identity");
        reject(()->{try(var ignored=nativeRoot(path,SAVE,Optional.empty(),true)){ }},"missing marker cannot claim old journal");
        reject(()->{try(var ignored=nativeRoot(base.resolve("empty-native.journal"),SAVE,Optional.of(boundary),false)){ }},"native marker cannot claim empty journal");
        var legacy=base.resolve("legacy.journal");try(var ignored=new SimulationRoot(new FileJournal(legacy))){}
        reject(()->{try(var ignored=nativeRoot(legacy,SAVE,Optional.empty(),true)){ }},"legacy journal needs explicit migration");
        pass("native save identity, exact final ACK seal, one-use boundary and wrong/missing identity refusal");
    }
    public static void main(String[] args)throws Exception{
        if(args.length>0&&args[0].equals("child")){child(Path.of(args[1]),HeadlessSave.Stage.valueOf(args[2]));return;}
        Path dir=Files.createTempDirectory("sbt-cutover-");
        try{
            for(var stage:HeadlessSave.Stage.values())actualProcessAbort(dir.resolve(stage.name()),stage);
            pass("three actual child JVM terminations before/after pointer publish; retained state, no resurrection, retry");
            rejectedSelection(dir);corruptedCandidate(dir.resolve("corrupt"));nativeBoundary(dir);
        }finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
        System.out.printf("HEADLESS_SAVE_JVM_PASS %d checks / %d groups%n",checks,groups);
    }
}
