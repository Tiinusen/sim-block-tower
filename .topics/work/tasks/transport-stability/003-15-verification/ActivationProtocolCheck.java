package com.simblocktower.activationtest;

/** The actual Java marker helper, exercised without Minecraft. All stimuli synthetic. */
public final class ActivationProtocolCheck {
    private static void need(boolean value,String what){if(!value)throw new AssertionError(what);}
    public static void main(String[] args)throws Exception{
        var r=ActivationSignals.request();need(r.phase()==Integer.parseInt(args[0]),"phase");
        need(ActivationSignals.ordinaryGate(r),"test profile");
        need(r.expectedWorld().equals(r.phase()==1?"-":ActivationSignals.GATE_WORLD),"world identity");
        if(r.phase()==1)ActivationSignals.publish("seed-requested",r.token(),ActivationSignals.GATE_WORLD);
        ActivationSignals.publish("client-ready",r.token(),"READY");
        ActivationSignals.publish("world-claimed",r.token(),ActivationSignals.GATE_WORLD);
        ActivationSignals.publish("command-negative",r.token(),ActivationSignals.COMMAND_RESULT);
        ActivationSignals.publish("client-input",r.token(),ActivationSignals.INPUT_RESULT);
        ActivationSignals.publish("terminal",r.token(),"READY_TO_STOP");
        need("READY_TO_STOP".equals(ActivationSignals.read("terminal",r.token())),"terminal readback");
        boolean denied=false;try{ActivationSignals.read("terminal",java.util.UUID.randomUUID().toString());}catch(java.io.IOException expected){denied=true;}
        need(denied,"stale marker read rejected");
        System.out.println("SYNTHETIC_JAVA_PROTOCOL_ONLY phase="+r.phase()+" token="+r.token());
    }
}
