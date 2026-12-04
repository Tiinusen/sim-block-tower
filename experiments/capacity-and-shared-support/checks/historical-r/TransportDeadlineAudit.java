package com.simblocktower.transportprobe;
public final class TransportDeadlineAudit {
 static int checks;static void ok(boolean b){checks++;if(!b)throw new AssertionError("deadline check "+checks);}
 public static void main(String[] args){long s=TransportDeadline.SECOND;var d=new TransportDeadline();d.start(0);d.progress(0,"RESERVED");d.progress(20*s,"RESERVED");ok(d.expired(24*s,120*s,25*s)==null);ok("NO_PROGRESS".equals(d.expired(25*s,120*s,25*s)));d.progress(24*s,"ACTIVE");ok(d.expired(48*s,120*s,25*s)==null);ok("NO_PROGRESS".equals(d.expired(49*s,120*s,25*s)));for(int i=30;i<120;i+=10)d.progress(i*s,"phase "+i);ok("STEP_DEADLINE".equals(d.expired(120*s,120*s,25*s)));d.start(120*s);ok(d.expired(121*s,60*s,60*s)==null);ok("STEP_DEADLINE".equals(d.expired(180*s,60*s,60*s)));System.out.println("TRANSPORT_DEADLINE_PASS checks="+checks);}
}
