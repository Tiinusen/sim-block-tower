package com.simblocktower.k3;

import com.simblocktower.foundation.world.ChunkObservationGate;
import java.util.*;

/** Non-authorizing candidate observer. One finite reviewed profile's required chunks and vertical
 * storage sections. It does NOT implement Qualification or PeriodProof, create an operational
 * receipt, allow writes, or certify G-U0. Even a clean absent interval still requires physical
 * mutation-coverage and input-closure evidence and explicit acceptance under A1.12 section 15. */
public final class RegionContinuity {
    public enum BaselineCondition { FUNCTIONAL, BLOCKED }
    public enum Presence { ENTITY_TICKING, BLOCK_DATA, ABSENT, UNKNOWN }
    public enum Status { NO_BASELINE, LIVE_BASELINE, PARTIAL_PENDING, UNOBSERVED, MUTATION_OR_TAINT,
        LIFECYCLE_GAP, REJOIN_REQUIRES_READBACK, CLEAN_ABSENT_CANDIDATE }
    public record Section(ChunkObservationGate.Key chunk,int sectionY) {}
    public record Lifecycle(long loads,long unloads,long untyped) {
        public Lifecycle(long loads,long unloads){this(loads,unloads,0);}
        public Lifecycle{if(loads<0||unloads<0||untyped<0)throw new IllegalArgumentException("lifecycle overflow");}
    }
    /** Identity is the independent counter (not a chunk reference), kept while evaluating absence. */
    public record Palette(MutationEpoch identity,MutationEpoch.Mark mark) {
        public Palette{Objects.requireNonNull(identity);Objects.requireNonNull(mark);}
        public static Palette capture(MutationEpoch clock){return new Palette(clock,clock.mark());}
    }
    public record Observation(UUID session,long post,Map<ChunkObservationGate.Key,Presence> presence,
                              Map<ChunkObservationGate.Key,Lifecycle> lifecycle,Map<Section,Palette> palettes){
        public Observation{Objects.requireNonNull(session);if(post<0)throw new IllegalArgumentException("post");presence=Map.copyOf(presence);lifecycle=Map.copyOf(lifecycle);palettes=Map.copyOf(palettes);}
    }
    private final UUID session;
    private final Set<Section> sections;
    private final Set<ChunkObservationGate.Key> chunks;
    private Observation baseline;
    private BaselineCondition condition;private boolean stored;
    private Map<ChunkObservationGate.Key,Lifecycle> lastLifecycle=Map.of();
    private final Set<ChunkObservationGate.Key> seenAbsent=new HashSet<>();
    private Status status=Status.NO_BASELINE;
    private long observedThrough=-1,captureGeneration;
    public RegionContinuity(UUID session,Set<Section> sections){
        this.session=Objects.requireNonNull(session);this.sections=Set.copyOf(sections);
        if(sections.isEmpty()||sections.size()>512)throw new IllegalArgumentException("region section budget");
        var c=new HashSet<ChunkObservationGate.Key>();sections.forEach(s->c.add(s.chunk()));chunks=Set.copyOf(c);
        if(chunks.size()>64)throw new IllegalArgumentException("region chunk budget");
    }
    public Status status(){return status;}
    public boolean storedBaseline(){return baseline!=null&&stored;}
    public Optional<BaselineCondition> baselineCondition(){return baseline==null?Optional.empty():Optional.of(condition);}
    public long observedThrough(){return observedThrough;}
    public long captureGeneration(){return captureGeneration;}
    public boolean covers(Set<Section> required){return sections.equals(required);}
    public void invalidate(){captureGeneration=Math.addExact(captureGeneration,1);baseline=null;condition=null;stored=false;lastLifecycle=Map.of();seenAbsent.clear();status=Status.NO_BASELINE;observedThrough=-1;}
    /** Requires two equal complete live observations surrounding a genuinely successful readback.
     * The same server Post, no substituted profile or stale prior session. No cached current readback. */
    public boolean capture(Observation before,boolean fullReadback,Observation after){
        return capture(before,fullReadback?BaselineCondition.FUNCTIONAL:null,after);
    }
    /** Complete verified observations may establish a known blocked state as well as a functional one. */
    public boolean capture(Observation before,BaselineCondition observed,Observation after){
        invalidate();
        if(observed==null||!validShape(before)||!before.equals(after)||before.presence().values().stream().anyMatch(p->p!=Presence.ENTITY_TICKING))return false;
        if(!balanced(before))return false;
        baseline=after;condition=observed;lastLifecycle=after.lifecycle();observedThrough=after.post();status=Status.LIVE_BASELINE;return true;
    }
    /** A fresh native absent observation (not a restored palette identity). The acquisition
     * owner has separately validated save provenance and the retained scope lease. Same
     * Post/interval model; no continuation through any load, partial presence or untyped event. */
    public boolean captureStored(Observation before,BaselineCondition observed,Observation after){
        invalidate();if(observed==null||!storedShape(before)||!before.equals(after))return false;
        baseline=after;condition=observed;lastLifecycle=after.lifecycle();observedThrough=after.post();stored=true;status=Status.CLEAN_ABSENT_CANDIDATE;return true;
    }
    private boolean storedShape(Observation o){return session.equals(o.session())&&o.presence().keySet().equals(chunks)&&o.lifecycle().keySet().equals(chunks)&&o.palettes().isEmpty()&&allAbsent(o);}
    private Status sampleStored(Observation now){
        if(now.post()!=observedThrough+1)return lose(Status.LIFECYCLE_GAP);
        if(!storedShape(now)||!baseline.lifecycle().equals(now.lifecycle()))return lose(Status.REJOIN_REQUIRES_READBACK);
        observedThrough=now.post();lastLifecycle=now.lifecycle();return status;
    }
    public Status sample(Observation now){
        if(baseline==null)return status;
        if(stored)return sampleStored(now);
        if(!validShape(now)||now.post()!=observedThrough+1)return lose(Status.LIFECYCLE_GAP);
        if(now.presence().containsValue(Presence.UNKNOWN))return lose(Status.UNOBSERVED);
        for(var s:sections){var old=baseline.palettes().get(s);var current=now.palettes().get(s);
            if(old.identity()!=current.identity())return lose(Status.REJOIN_REQUIRES_READBACK);
            if(!old.mark().equals(current.mark())||!current.mark().quiescent())return lose(Status.MUTATION_OR_TAINT);
        }
        var next=checkLifecycle(now);if(next!=null)return lose(next);
        // An early unload event can precede actual absence. During that gap, observe but grant nothing.
        lastLifecycle=now.lifecycle();observedThrough=now.post();status=allAbsent(now)?Status.CLEAN_ABSENT_CANDIDATE:
            stillFullyLive(now)?Status.LIVE_BASELINE:Status.PARTIAL_PENDING;
        return status;
    }
    private Status checkLifecycle(Observation now){
        for(var c:chunks){var old=baseline.lifecycle().get(c);var cur=now.lifecycle().get(c);var presence=now.presence().get(c);
            if(cur.untyped()!=old.untyped())return Status.LIFECYCLE_GAP;
            if(cur.loads()!=old.loads())return Status.REJOIN_REQUIRES_READBACK;
            long delta=cur.unloads()-old.unloads();if(cur.unloads()<lastLifecycle.get(c).unloads()||delta<0||delta>1)return Status.LIFECYCLE_GAP;
            if(presence==Presence.ABSENT&&delta!=1)return Status.LIFECYCLE_GAP;
            if(seenAbsent.contains(c)&&presence!=Presence.ABSENT)return Status.REJOIN_REQUIRES_READBACK;
            if(presence==Presence.ABSENT)seenAbsent.add(c);
        }return null;
    }
    private boolean stillFullyLive(Observation now){return now.presence().values().stream().allMatch(p->p==Presence.ENTITY_TICKING)&&now.lifecycle().equals(baseline.lifecycle());}
    private boolean validShape(Observation o){return session.equals(o.session())&&o.presence().keySet().equals(chunks)&&o.lifecycle().keySet().equals(chunks)&&o.palettes().keySet().equals(sections);}
    private static boolean balanced(Observation o){return o.palettes().values().stream().allMatch(p->p.mark().quiescent());}
    private static boolean allAbsent(Observation o){return o.presence().values().stream().allMatch(p->p==Presence.ABSENT);}
    private Status lose(Status reason){baseline=null;status=reason;return status;}
}
