package com.simblocktower.k3;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Finite diagnostic trace of one exact target across palette replacement. Records order of
 * LevelChunk attempts, lifecycle, actual absence and readback. Never fences/cancels vanilla.
 * Does not establish why a mutation occurred, full input closure or a certifiable interval. */
public final class RejoinMutationTrace {
    public enum Kind { LOAD, UNLOAD, ACTUAL_ABSENCE, BEGIN, END, READBACK }
    public enum Verdict { UNCHANGED_NO_WRITE_OBSERVED, UNCHANGED_AFTER_ATTEMPT, PRE_ABSENCE_WRITE,
        WRITE_BEFORE_READBACK, UNEXPLAINED_REJOIN_STATE, INCOMPLETE }
    public record Row(long ordinal,long post,Kind kind,String before,String after){}
    private record Attempt(String before,String intended){}
    private final Thread owner=Thread.currentThread();private final AtomicBoolean taint=new AtomicBoolean();
    private final String baseline;private final int limit;
    private final List<Row> rows=new ArrayList<>();private final Deque<Attempt> active=new ArrayDeque<>();
    private long post=-1,absence=-1,ordinal;private boolean finished;
    public RejoinMutationTrace(String baseline,int limit){this.baseline=Objects.requireNonNull(baseline);if(limit<8||limit>4096)throw new IllegalArgumentException("trace budget");this.limit=limit;}
    public void taint(){taint.set(true);}
    private boolean owner(){if(Thread.currentThread()==owner)return true;taint();return false;}
    public void post(long current){if(!owner()||finished)return;if(current<0||post>=0&&current!=post+1)taint();post=current;}
    public void signal(boolean load){if(owner()&&!finished)record(load?Kind.LOAD:Kind.UNLOAD,"","");}
    public void absent(){if(owner()&&!finished&&absence<0){record(Kind.ACTUAL_ABSENCE,"","");absence=ordinal;}}
    public void begin(String before,String intended){if(!owner()||finished||taint.get())return;if(active.size()>=limit){taint();return;}active.push(new Attempt(before,intended));record(Kind.BEGIN,before,intended);}
    public void end(String after){if(!owner()||finished||taint.get())return;if(active.isEmpty()){taint();return;}record(Kind.END,active.pop().before(),after);}
    private void record(Kind kind,String before,String after){if(rows.size()>=limit){taint();return;}rows.add(new Row(++ordinal,post,kind,before,after));}
    public boolean complete(){return owner()&&!taint.get()&&active.isEmpty();}
    /** Live ingress diagnostic: actual final state must also be read independently by caller. */
    public boolean observedChangeTo(String actual){return complete()&&rows.stream().filter(r->r.kind()==Kind.END).reduce((a,b)->b).filter(r->r.after().equals(actual)).isPresent()&&rows.stream().anyMatch(r->changed(r)&&r.after().equals(actual));}
    public List<Row> rows(){if(!owner())throw new IllegalStateException("trace owner");return List.copyOf(rows);}
    public Verdict finish(String current){
        if(!owner()||finished)return Verdict.INCOMPLETE;record(Kind.READBACK,"",current);finished=true;
        if(!complete()||!singleAbsenceLifecycle())return Verdict.INCOMPLETE;
        if(rows.stream().anyMatch(r->changed(r)&&r.ordinal()<absence))return Verdict.PRE_ABSENCE_WRITE;
        if(baseline.equals(current))return rows.stream().anyMatch(r->r.kind()==Kind.BEGIN)?Verdict.UNCHANGED_AFTER_ATTEMPT:Verdict.UNCHANGED_NO_WRITE_OBSERVED;
        // A matching final observed write is an ordering witness, not proof of no other input.
        var last=rows.stream().filter(r->r.kind()==Kind.END&&r.ordinal()>absence).reduce((a,b)->b);
        return last.filter(r->changed(r)&&r.after().equals(current)).isPresent()?Verdict.WRITE_BEFORE_READBACK:Verdict.UNEXPLAINED_REJOIN_STATE;
    }
    /** Real K3r2: actual absence and unload notification can be reported in either order
     * on one Post. Accept only that bounded ambiguity, not a missing or repeated lifecycle
     * or any world write between the reversed markers. Preserve raw ordinals. */
    private boolean singleAbsenceLifecycle(){
        if(absence<0)return false;
        var unloaded=rows.stream().filter(r->r.kind()==Kind.UNLOAD).toList();
        var loaded=rows.stream().filter(r->r.kind()==Kind.LOAD).toList();
        if(unloaded.size()!=1||loaded.size()!=1)return false;
        var u=unloaded.getFirst();var l=loaded.getFirst();
        if(l.ordinal()<=Math.max(absence,u.ordinal()))return false;
        if(u.ordinal()<absence)return true;
        var a=rows.stream().filter(r->r.kind()==Kind.ACTUAL_ABSENCE).findFirst().orElseThrow();
        return u.post()==a.post()&&u.ordinal()==a.ordinal()+1;
    }
    private static boolean changed(Row r){return r.kind()==Kind.END&&!Objects.equals(r.before(),r.after());}
}
