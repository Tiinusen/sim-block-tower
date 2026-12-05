package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.core.Ids.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import static com.simblocktower.foundation.lift.ShaftSpaceIndex.*;

/** v52 physical two-half iron station door recipe at the registered DOCK front.
 * Derived geometry only. No door owner or durable open flag apart from cell revisions. */
public final class StationDoor {
    private StationDoor(){}
    public static final String COMMAND="station-door-v1";
    public static String state(String facing,boolean left,boolean upper,boolean open){
        return "lift-door:"+facing+":"+(left?"left":"right")+":"+(upper?"upper":"lower")+":"+(open?"open":"closed");
    }
    public record Shape(Map<CellKey,String> leaves,Set<CellKey> supports){public Shape{leaves=Map.copyOf(leaves);supports=Set.copyOf(supports);}}
    public static Shape shape(Service s,Layout l,UUID station,boolean open){
        if(!CabinGeometry.matches(s,l))throw new IllegalArgumentException("door layout");
        int y=s.station(station).height(),width=l.width()-2;
        String facing=switch(l.axis()){case Z_POS->"north";case Z_NEG->"south";case X_POS->"west";case X_NEG->"east";};
        boolean forward=l.axis()==Axis.Z_POS||l.axis()==Axis.X_NEG;
        var leaves=new LinkedHashMap<CellKey,String>();var supports=new LinkedHashSet<CellKey>();
        for(int i=0;i<width;i++){
            int ordinal=forward?i:width-1-i;boolean left=ordinal==0||ordinal<width-1;
            supports.add(l.doorCell(i+1,y-1));
            for(int half=0;half<2;half++)leaves.put(l.doorCell(i+1,y+half),state(facing,left,half==1,open));
        }
        return new Shape(leaves,supports);
    }
    public static OperationId id(Action a){return new OperationId(UUID.nameUUIDFromBytes((COMMAND+":"+a.car()+":"+a.revision()).getBytes(StandardCharsets.UTF_8)));}
    public static boolean support(String value){return Set.of("stone","iron","obsidian").contains(value);}
}
