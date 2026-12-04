package com.simblocktower.k3;

import static com.simblocktower.k3.RejoinMutationTrace.*;

/** Ordering and refusal oracles for the diagnostic trace, not hook coverage. */
public final class RejoinTraceCheck {
    private static int checks;
    private static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
    private static RejoinMutationTrace trace(){var t=new RejoinMutationTrace("air",32);t.post(0);t.signal(false);t.absent();t.post(1);return t;}
    private static void write(RejoinMutationTrace t,String before,String next){t.begin(before,next);t.end(next);}
    public static void main(String[] args)throws Exception{
        var t=trace();write(t,"air","sand");t.signal(true);ok(t.finish("sand")==Verdict.WRITE_BEFORE_READBACK,"write BEFORE load notification is still observed");
        ok(t.rows().get(2).kind()==Kind.BEGIN&&t.rows().get(4).kind()==Kind.LOAD,"actual order preserved");
        var a=trace();a.signal(true);write(a,"air","sand");ok(a.finish("sand")==Verdict.WRITE_BEFORE_READBACK,"write after load, before Post readback observed");
        var b=trace();b.signal(true);ok(b.finish("sand")==Verdict.UNEXPLAINED_REJOIN_STATE,"changed persisted/replaced state without witnessed write not accepted");
        var c=trace();c.signal(true);ok(c.finish("air")==Verdict.UNCHANGED_NO_WRITE_OBSERVED,"unchanged is only diagnostic");
        var d=trace();d.signal(true);write(d,"air","sand");write(d,"sand","air");ok(d.finish("air")==Verdict.UNCHANGED_AFTER_ATTEMPT,"ABA not no-write interval");
        var e=new RejoinMutationTrace("air",32);e.post(0);write(e,"air","sand");e.signal(false);e.absent();e.post(1);e.signal(true);ok(e.finish("sand")==Verdict.PRE_ABSENCE_WRITE,"separate pre-absence input");
        var f=trace();f.signal(true);f.begin("air","sand");ok(f.finish("sand")==Verdict.INCOMPLETE,"unbalanced attempt");
        var g=trace();g.signal(true);g.post(3);ok(g.finish("air")==Verdict.INCOMPLETE,"missing Post");
        var h=trace();ok(h.finish("air")==Verdict.INCOMPLETE,"missing load marker");
        var i=trace();i.signal(true);var worker=new Thread(()->write(i,"air","sand"));worker.start();worker.join();ok(i.finish("sand")==Verdict.INCOMPLETE,"off-owner taint");
        var j=new RejoinMutationTrace("air",8);j.post(0);j.signal(false);j.absent();j.post(1);j.signal(true);for(int k=0;k<8;k++)write(j,"air","air");ok(j.finish("air")==Verdict.INCOMPLETE&&j.rows().size()==8,"bounded overflow cannot be mistaken for clean");
        var noUnload=new RejoinMutationTrace("air",32);noUnload.post(0);noUnload.absent();noUnload.post(1);noUnload.signal(true);ok(noUnload.finish("air")==Verdict.INCOMPLETE,"missing unload marker");
        var live=trace();write(live,"air","sand");write(live,"sand","sand");ok(live.observedChangeTo("sand"),"real change followed by no-op still witnessed");write(live,"sand","stone");ok(!live.observedChangeTo("sand"),"old matching mutation cannot witness different latest state");
        var same=new RejoinMutationTrace("air",32);same.post(415);same.absent();same.signal(false);for(long post=416;post<=1669;post++){same.post(post);if(post==1056)same.signal(true);}
        write(same,"air","sand");same.post(1670);ok(same.finish("sand")==Verdict.WRITE_BEFORE_READBACK,"actual r2 same-Post order reproduced without rewriting raw evidence");
        ok(same.rows().get(0).kind()==Kind.ACTUAL_ABSENCE&&same.rows().get(1).kind()==Kind.UNLOAD,"raw reverse order kept");
        var late=new RejoinMutationTrace("air",32);late.post(0);late.absent();late.post(1);late.signal(false);late.signal(true);ok(late.finish("air")==Verdict.INCOMPLETE,"later Post notification not equivalent");
        var ambiguous=new RejoinMutationTrace("air",32);ambiguous.post(0);ambiguous.absent();write(ambiguous,"air","sand");ambiguous.signal(false);ambiguous.signal(true);ok(ambiguous.finish("sand")==Verdict.INCOMPLETE,"ambiguous write between reversed markers");
        var duplicate=trace();duplicate.signal(true);duplicate.signal(false);duplicate.signal(true);ok(duplicate.finish("air")==Verdict.INCOMPLETE,"second lifecycle outside single-absence scope");
        var reversed=new RejoinMutationTrace("air",32);reversed.post(0);reversed.absent();reversed.signal(true);reversed.signal(false);ok(reversed.finish("air")==Verdict.INCOMPLETE,"load before unload invalid");
        System.out.println("K3_REJOIN_TRACE_MODEL_PASS checks="+checks+"; order diagnostic only; physical coverage NOT_RUN");
    }
}
