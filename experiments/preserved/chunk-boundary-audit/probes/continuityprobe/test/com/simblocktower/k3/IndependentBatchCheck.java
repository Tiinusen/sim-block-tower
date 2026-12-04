package com.simblocktower.k3;

import java.util.*;
import static com.simblocktower.k3.IndependentBatch.*;

public final class IndependentBatchCheck {
    private static int checks;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static final class F implements Fixture{
        final String id,mode;int setup,begin,poll,closed;F(String id,String mode){this.id=id;this.mode=mode;}
        public String id(){return id;}public boolean ready(){return !mode.equals("unavailable");}
        public void setup(){setup++;if(mode.equals("setupfail"))throw new IllegalStateException("partial setup");}
        public void begin(long post){begin++;}
        public Optional<Outcome> poll(long post){poll++;if(mode.equals("timeout"))return Optional.empty();if(mode.equals("pollfail"))throw new IllegalStateException("actual probe failure");return Optional.of(new Outcome(id,Status.PASS,"fixture",List.of("raw")));}
        public List<String> diagnostics(){return List.of("attempts="+poll);}public void close(){closed++;if(mode.equals("cleanupfail"))throw new IllegalStateException("cleanup");}
    }
    private static IndependentBatch batch(F... fixtures){return new IndependentBatch(Arrays.stream(fixtures).map(f->new Plan(f,3,2,3)).toList());}
    private static void run(IndependentBatch b){for(long i=0;i<100&&!b.done();i++)b.post(i,true);ok(b.done(),"bounded termination");}
    public static void main(String[] args){
        var a=new F("A","setupfail");var b=new F("B","pass");var c=new F("C","unavailable");var d=new F("D","timeout");var e=new F("E","pollfail");var f=new F("F","pass");var all=batch(a,b,c,d,e,f);run(all);
        ok(all.outcomes().stream().map(Outcome::status).toList().equals(List.of(Status.FAIL,Status.PASS,Status.INCONCLUSIVE,Status.INCONCLUSIVE,Status.FAIL,Status.PASS)),"independent cases continue");ok(!all.passed(),"not all green");
        for(var x:List.of(a,b,c,d,e,f))ok(x.closed==1&&x.setup<=1,"no reruns or lost cleanup "+x.id);ok(d.poll==3&&c.setup==0,"bounded wait and run");ok(all.outcomes().getFirst().detail().contains("partial setup"),"local error preserved");
        var x=new F("X","cleanupfail");var y=new F("Y","pass");var broken=batch(x,y);run(broken);ok(broken.outcomes().getFirst().status()==Status.FAIL&&broken.outcomes().getLast().status()==Status.NOT_RUN&&y.setup==0,"unsafe cleanup stops others");
        var p=new F("P","pass");var q=new F("Q","pass");var global=batch(p,q);global.post(0,true);global.post(1,false);ok(global.done()&&global.outcomes().stream().map(Outcome::status).toList().equals(List.of(Status.INCONCLUSIVE,Status.NOT_RUN))&&q.setup==0,"global integrity stops dependent work");
        var gap=batch(new F("gap","pass"));gap.post(0,true);gap.post(2,true);ok(gap.done()&&!gap.passed(),"missing Post invalidates batch");
        var success=batch(new F("one","pass"),new F("two","pass"));run(success);ok(success.passed(),"all independent successes");
        System.out.println("K3_INDEPENDENT_BATCH_MODEL_PASS checks="+checks+"; control flow only, physical cases NOT_RUN");
    }
}
