package com.simblocktower.transportprobe;

import com.simblocktower.foundation.lift.LiftTypes.*;
import com.simblocktower.neoforge.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.villager.Villager;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;


/** Test-only owner-thread observation of actual model grants and one bounded
 * delay of the real journal executor. No manufactured ACK or product change. */
final class BoardingNativeObservation {
    private static final UUID CAR=new UUID(0x5342544d3132L,5);
    private static final UUID P13=new UUID(0x5342544d3132L,0x6f);
    private static final UUID P14=new UUID(0x5342544d3132L,0x70);
    private static final int DELAY=Integer.getInteger("sbt.diagnostic.diskHoldPosts",0);
    private static final StringBuilder rows=new StringBuilder("post\traw\tseq\tpending\tqueued\tcompleted\tfresh\tcursor\tdue\tphase\tleadDeep\triders\torder\tstate\tdeep\tposX\tposZ\tground\tnoAI\tgrantKind\tgrantStatus\twaypoint\tpathIndex\tpathNodes\tdriver\tgate\n");
    private static long cursor=-1,due=-1,gateStart=-1;
    private static String phase="-",leadDeep="-",riders="-";
    private static boolean recording,finished;
    private static CountDownLatch gate;
    private static volatile boolean gateTimedOut;
    private static final Map<UUID,String> states=new HashMap<>();
    private static final Map<UUID,String> depths=new HashMap<>();
    private static final Map<UUID,Long> orders=Map.of(P13,13L,P14,14L);

    private static Object field(Object owner,String name)throws ReflectiveOperationException {
        var f=owner.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(owner);
    }
    static void before(ServerLevel level,ServerFoundationRuntime rt,TransportProbe probe)throws Exception {
        if(TransportScenario.current()!=TransportScenario.CAPACITY)return;
        if(gate!=null && rt.posts()-gateStart>=DELAY){gate.countDown();gate=null;System.out.println("DIAG_GATE_RELEASE post="+rt.posts());}
        if(finished||rt.lane.metrics().inFlight()||!rt.root.healthy())return;
        var c=rt.root.lifts.car(CAR).orElse(null);
        if(c==null)return;
        if(recording&&c.phase()!=Phase.BOARD){finished=true;return;}
        if(c.phase()!=Phase.BOARD)return;
        var lift=(NativeLiftAccess)field(probe,"lift");
        if(lift==null)return;
        var deep=NativeLiftAccess.class.getDeclaredMethod("deep",Ticket.class,Car.class,boolean.class);
        deep.setAccessible(true);
        var a=rt.root.lifts.ticket(P13).orElse(null);
        var b=rt.root.lifts.ticket(P14).orElse(null);
        var manifest=rt.root.lifts.manifest(CAR);
        recording=true;cursor=rt.root.calendar.state().orElseThrow().cursor();due=c.due();phase=c.phase().toString();
        leadDeep=manifest.stream().filter(Ticket::player).findFirst().isPresent()?
          deep.invoke(lift,manifest.stream().filter(Ticket::player).findFirst().orElseThrow(),c,false).toString():"none";
        riders=Long.toString(manifest.stream().filter(t->t.state()==TicketState.RIDING).count());
        for(var t:new Ticket[]{a,b})if(t!=null){
            states.put(t.person(),t.state().toString());
            depths.put(t.person(),deep.invoke(lift,t,c,false).toString());
        }
        // Start only once, after the leading player's actual deep condition and
        // while order13 is still offered, not yet deep. Delay the next genuine
        // disk task on its existing executor, rather than delaying bodies or
        // advancing the calendar manually.
        if(DELAY>0&&gateStart<0&&a!=null&&a.state()==TicketState.OFFERED&&"true".equals(leadDeep)&&"false".equals(depths.get(P13))){
            gateStart=rt.posts();gate=new CountDownLatch(1);
            final var hold=gate;
            ((ExecutorService)field(rt.lane,"disk")).execute(()->{
                try{if(!hold.await(30,TimeUnit.SECONDS))gateTimedOut=true;}
                catch(InterruptedException e){Thread.currentThread().interrupt();gateTimedOut=true;}
            });
            System.out.println("DIAG_GATE_START post="+gateStart+" cursor="+cursor+" due="+due+" holdPosts="+DELAY);
        }
    }

    static void after(ServerLevel level,ServerFoundationRuntime rt,TransportProbe probe)throws Exception {
        long raw=ServerFoundationRuntime.ordinaryDayTime(level);
        if(TransportScenario.current()!=TransportScenario.CAPACITY||!recording||finished)return;
        var m=rt.lane.metrics();var cap=field(probe,"capacity");
        if(cap==null)return;
        var bodies=(Map<UUID,UUID>)field(cap,"bodies");
        var presence=field(rt,"stationPresence");
        var movement=field(presence,"movement");
        var grants=(Map<UUID,?>)field(movement,"grants");
        var journal=(com.simblocktower.foundation.journal.JournalEngine)field(rt.root,"journal");
        for(var person:List.of(P13,P14)){
            var id=bodies.get(person);
            if(id==null||!(level.getEntity(id) instanceof Villager v))continue;
            var bb=v.getBoundingBox();
            var g=grants.get(id);
            Object kind="-",status="-",waypoint="-";
            if(g!=null){
                status=field(g,"status");waypoint=field(g,"waypoint");
                var target=field(field(g,"goal"),"lift");
                if(target!=null)kind=field(target,"kind");
            }
            var p=v.getNavigation().getPath();
            rows.append(String.join("\t",
                Long.toString(rt.posts()),Long.toString(raw),Long.toString(journal.sequence()),
                Boolean.toString(m.inFlight()),Integer.toString(m.queued()),Long.toString(m.completed()),
                Boolean.toString(!m.inFlight()),Long.toString(cursor),Long.toString(due),phase,leadDeep,riders,
                Long.toString(orders.get(person)),states.getOrDefault(person,"-"),depths.getOrDefault(person,"-"),
                Double.toString((bb.minX+bb.maxX)/2),Double.toString((bb.minZ+bb.maxZ)/2),
                Boolean.toString(v.onGround()),Boolean.toString(v.isNoAi()),String.valueOf(kind),
                String.valueOf(status),String.valueOf(waypoint),p==null?"-":Integer.toString(p.getNextNodeIndex()),
                p==null?"-":Integer.toString(p.getNodeCount()),
                rt.lastDriverResult().map(Object::toString).orElse("-"),Boolean.toString(gate!=null))).append('\n');
        }
    }

    static void finish()throws Exception{
        if(TransportScenario.current()!=TransportScenario.CAPACITY)return;
        Path path=Path.of("sbt-k3-evidence","boarding-schedule.tsv");
        Files.createDirectories(path.getParent());
        if(gate!=null){gate.countDown();gate=null;}
        Files.writeString(path,rows);
        System.out.println("DIAG_GATE_RESULT requested="+DELAY+" start="+gateStart+" timedOut="+gateTimedOut);
        // Gate applicability is separately recorded even when the unchanged
        // composition oracle already failed; do not turn that failure into PASS.
    }
}
