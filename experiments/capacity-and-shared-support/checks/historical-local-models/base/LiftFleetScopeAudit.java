package com.simblocktower.foundation;

import java.nio.file.*;
import java.util.Comparator;

/** Select the existing functional LiftFleetSuite cases without re-running all six long traffic seeds. */
public final class LiftFleetScopeAudit {
    private static void invoke(String name,Class<?> type,Object value)throws Exception{
        var method=type==null?LiftFleetSuite.class.getDeclaredMethod(name):LiftFleetSuite.class.getDeclaredMethod(name,type);
        method.setAccessible(true);
        if(type==null)method.invoke(null);else method.invoke(null,value);
    }
    public static void main(String[] args)throws Exception{
        var dir=Files.createTempDirectory("sbt-fleet-scope-");
        try{
            invoke("directional",Path.class,dir);invoke("physicalAndCancel",null,null);
            invoke("expressAndIsolation",null,null);invoke("faultAndRepair",Path.class,dir);
            invoke("exitFailure",boolean.class,false);invoke("exitFailure",boolean.class,true);
            invoke("windowAndMigration",Path.class,dir);invoke("delayedAck",Path.class,dir);
            invoke("readyPrefix",null,null);invoke("mixedPlayerCustody",Path.class,dir);
            System.out.println("LIFT_FLEET_FUNCTIONAL_SCOPE_PASS 10 original groups; six traffic seeds NOT_RUN in this selected invocation");
        }finally{try(var files=Files.walk(dir)){for(var p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}}
    }
}
