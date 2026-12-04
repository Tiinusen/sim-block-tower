package com.simblocktower.core;

/** Test ticket/epoch identity, replay, out-of-order, spoof and spatial error.
 * A PASS is only protocol math, not Minecraft client movement proof. */
public final class PlayerSyncPolicyContract {
    private static void yes(boolean value,String error){if(!value)throw new AssertionError(error);}
    private static boolean ack(long ticket,long seq,long done,double x,double y,double z){
        return PlayerSyncPolicy.accepts(ticket,seq,done,15,10,25,ticket,seq,x,y,z);
    }
    public static void main(String[]args){
        int n=0;
        yes(ack(1056,31,30,15.1,10.01,24.95),"valid client pose");n++;
        yes(!ack(1056,31,31,15,10,25),"duplicate ack");n++;
        yes(!PlayerSyncPolicy.accepts(1056,31,30,15,10,25,1055,31,15,10,25),"wrong ticket");n++;
        yes(!PlayerSyncPolicy.accepts(1056,31,30,15,10,25,1056,30,15,10,25),"stale seq");n++;
        yes(!PlayerSyncPolicy.accepts(1056,31,30,15,10,25,1056,32,15,10,25),"future seq");n++;
        yes(!ack(1056,31,30,15.3,10,25),"large drift");n++;
        yes(!ack(1056,31,30,Double.NaN,10,25),"NaN spoof");n++;
        yes(!PlayerSyncPolicy.accepts(-1,31,30,15,10,25,1056,31,15,10,25),"released ticket");n++;
        System.out.println("PASS player sync policy assertions="+n);
    }
}
