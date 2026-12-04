package com.simblocktower.k3;

import com.simblocktower.foundation.world.ChunkObservationGate.Key;
import static com.simblocktower.k3.RegionContinuity.*;
import java.util.*;

/** A targeted test of the observer's refusal/continuity logic, not vanilla or certificate acceptance. */
public final class ContinuityModelCheck {
    private static final Key A=new Key("world",3,4),B=new Key("world",4,4);
    private static final Section SA=new Section(A,5),SB=new Section(B,5);
    private static int checks;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static final class Fixture {
        final UUID session=UUID.randomUUID();final MutationEpoch a=new MutationEpoch(Thread.currentThread()),b=new MutationEpoch(Thread.currentThread());
        final RegionContinuity c=new RegionContinuity(session,Set.of(SA,SB));
        Observation obs(long post,Presence pa,Presence pb,long la,long ua,long lb,long ub){return new Observation(session,post,Map.of(A,pa,B,pb),Map.of(A,new Lifecycle(la,ua),B,new Lifecycle(lb,ub)),Map.of(SA,Palette.capture(a),SB,Palette.capture(b)));}
        Observation live(long post){return obs(post,Presence.ENTITY_TICKING,Presence.ENTITY_TICKING,0,0,0,0);}
        void capture(){var o=live(0);ok(c.capture(o,true,o),"current complete baseline");}
        Observation absent(long post){return obs(post,Presence.ABSENT,Presence.ABSENT,0,1,0,1);}
    }
    private static void normalAndRejoin(){
        var f=new Fixture();f.capture();
        ok(f.c.sample(f.obs(1,Presence.BLOCK_DATA,Presence.ENTITY_TICKING,0,1,0,0))==Status.PARTIAL_PENDING,"known early unload event never counts as absence");
        ok(f.c.sample(f.obs(2,Presence.ABSENT,Presence.BLOCK_DATA,0,1,0,0))==Status.PARTIAL_PENDING,"one absent plus data-only is not eligible");
        ok(f.c.sample(f.absent(3))==Status.CLEAN_ABSENT_CANDIDATE,"both actually absent, matched unload events, unchanged palettes");
        for(int i=4;i<104;i++)ok(f.c.sample(f.absent(i))==Status.CLEAN_ABSENT_CANDIDATE,"consecutive observed absent Post "+i);
        ok(f.c.observedThrough()==103,"observation horizon is a Post, not a calendar tick");
        ok(f.c.sample(f.obs(104,Presence.BLOCK_DATA,Presence.ABSENT,1,1,0,1))==Status.REJOIN_REQUIRES_READBACK,"rejoin invalidates old baseline immediately");
        ok(f.c.sample(f.absent(105))==Status.REJOIN_REQUIRES_READBACK,"old witness cannot revive after rejoin");
    }
    private static void negative(){
        var f=new Fixture();var before=f.live(0);f.a.begin();f.a.end();ok(!f.c.capture(before,true,f.live(0)),"attempt between readbacks invalidates capture even if restored");
        var dirty=new Fixture();dirty.capture();dirty.a.begin();dirty.a.end();ok(dirty.c.sample(dirty.absent(1))==Status.MUTATION_OR_TAINT,"edit after last live sample, before absence");
        var nested=new Fixture();nested.capture();nested.a.begin();nested.a.begin();nested.a.end();ok(nested.c.sample(nested.absent(1))==Status.MUTATION_OR_TAINT,"unbalanced storage write");
        var missing=new Fixture();missing.capture();ok(missing.c.sample(missing.obs(1,Presence.ABSENT,Presence.ABSENT,0,0,0,1))==Status.LIFECYCLE_GAP,"missing unload notification");
        var invisible=new Fixture();invisible.capture();ok(invisible.c.sample(invisible.obs(1,Presence.ABSENT,Presence.ABSENT,1,2,0,1))==Status.REJOIN_REQUIRES_READBACK,"reload and unload between Posts not invisible");
        var partial=new Fixture();partial.capture();ok(partial.c.sample(partial.obs(1,Presence.ABSENT,Presence.ENTITY_TICKING,0,1,0,0))==Status.PARTIAL_PENDING,"partial first absence");ok(partial.c.sample(partial.obs(2,Presence.ENTITY_TICKING,Presence.ENTITY_TICKING,0,1,0,0))==Status.REJOIN_REQUIRES_READBACK,"missing load callback but presence reappears");
        var unknown=new Fixture();unknown.capture();ok(unknown.c.sample(unknown.obs(1,Presence.UNKNOWN,Presence.ENTITY_TICKING,0,1,0,0))==Status.UNOBSERVED,"unknown presence breaks continuity, no old palette substitution");ok(unknown.c.sample(unknown.absent(2))==Status.UNOBSERVED,"unknown interval cannot regain clean status without fresh readback");
        var rollback=new Fixture();rollback.capture();ok(rollback.c.sample(rollback.obs(1,Presence.BLOCK_DATA,Presence.ENTITY_TICKING,0,1,0,0))==Status.PARTIAL_PENDING,"early unload observed");ok(rollback.c.sample(rollback.live(2))==Status.LIFECYCLE_GAP,"unload counter regression invalidates even before actual absence");
        var gap=new Fixture();gap.capture();ok(gap.c.sample(gap.absent(2))==Status.LIFECYCLE_GAP,"skipped observer Post");
        var replaced=new Fixture();replaced.capture();var now=replaced.absent(1);var map=new HashMap<>(now.palettes());map.put(SA,Palette.capture(new MutationEpoch(Thread.currentThread())));ok(replaced.c.sample(new Observation(now.session(),now.post(),now.presence(),now.lifecycle(),map))==Status.REJOIN_REQUIRES_READBACK,"replacement palette never inherits old stamp");
        var old=new Fixture();old.capture();var n=old.absent(1);ok(old.c.sample(new Observation(UUID.randomUUID(),n.post(),n.presence(),n.lifecycle(),n.palettes()))==Status.LIFECYCLE_GAP,"session mismatch");
        var wrong=new Fixture();var live=wrong.live(0);ok(!wrong.c.capture(live,false,live),"no baseline from denied readback");
        var off=new Fixture();off.capture();var worker=new Thread(()->{off.a.begin();off.a.end();});worker.start();try{worker.join();}catch(InterruptedException ex){throw new AssertionError(ex);}ok(off.c.sample(off.absent(1))==Status.MUTATION_OR_TAINT&&!off.a.mark().quiescent(),"off-owner mutation explicitly tainted");
    }
    private static void untypedSignals(){
        var f=new Fixture();f.capture();var absent=f.absent(1);var events=new HashMap<>(absent.lifecycle());events.put(A,new Lifecycle(0,1,1));
        ok(f.c.sample(new Observation(absent.session(),absent.post(),absent.presence(),events,absent.palettes()))==Status.LIFECYCLE_GAP,"unclassified event never proves absent continuity");
        var live=f.live(2);var next=new Observation(live.session(),live.post(),live.presence(),Map.of(A,new Lifecycle(1,1,1),B,new Lifecycle(1,1)),live.palettes());
        ok(f.c.capture(next,true,next),"fresh complete baseline can recover after earlier unclassified event");
        var second=f.absent(3);var after=new Observation(second.session(),second.post(),second.presence(),Map.of(A,new Lifecycle(1,2,1),B,new Lifecycle(1,2)),second.palettes());
        ok(f.c.sample(after)==Status.CLEAN_ABSENT_CANDIDATE,"later typed unload after fresh baseline");
    }
    private static void isolation(){var a=new Fixture();var b=new Fixture();a.capture();b.capture();a.a.begin();a.a.end();ok(a.c.sample(a.absent(1))==Status.MUTATION_OR_TAINT&&b.c.sample(b.absent(1))==Status.CLEAN_ABSENT_CANDIDATE,"independent region witnesses");}
    private static void exactCell(){var e=new MutationEpoch(Thread.currentThread());var w=new CellMutationWatch(1,2,3,e);var before=e.mark();w.begin(1,2,4);w.end(1,2,4);ok(before.equals(e.mark()),"unrelated cell not counted");w.begin(1,2,3);ok(!e.mark().quiescent(),"target begin visible");w.end(1,2,3);ok(e.mark().quiescent()&&!before.equals(e.mark()),"target mutation counted");}
    public static void main(String[] args){normalAndRejoin();negative();untypedSignals();isolation();exactCell();System.out.println("K3_CONTINUITY_MODEL_PASS checks="+checks+"; diagnostic only, no mutation coverage, certificate or parity proof");}
}
