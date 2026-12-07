package com.simblocktower.transportprobe;

/** One immutable launcher selection for both physical client and server probe.
 * Default is the Windows capacity candidate; explicit legacy switches retain
 * their previous precedence for the two local regression compositions. */
enum TransportScenario {
    CAPACITY, TRANSPORT, SCAFFOLD, PLAYTEST;
    private static final TransportScenario SELECTED=select();
    private static TransportScenario select(){
        if("mobility-playtest".equals(System.getProperty("sbt.diagnostic.arm")))return PLAYTEST;
        if(System.getProperty("sbt.test.transport")==null||Boolean.getBoolean("sbt.test.capacity"))return CAPACITY;
        return Boolean.getBoolean("sbt.test.transport")?TRANSPORT:SCAFFOLD;
    }
    static TransportScenario current(){return SELECTED;}
    boolean playerCarrier(){return this!=SCAFFOLD;}
    boolean keyboardStress(){return this==TRANSPORT;}
}
