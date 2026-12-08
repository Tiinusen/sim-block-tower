package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.core.Ids.CellKey;
import java.util.UUID;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import static com.simblocktower.foundation.lift.ShaftSpaceIndex.*;

/** A single wall-integrated call control beside the two STANDARD door columns.
 * Fixed construction, never part of the cabin or moving-cell transfer. */
public record StationCallButton(CellKey cell,String target){
    public static StationCallButton at(Service s,Layout l,UUID station){
        if(s.profile()!=Profile.STANDARD||!CabinGeometry.matches(s,l))throw new IllegalArgumentException("standard call geometry required");
        return new StationCallButton(l.doorCell(l.width()-1,Math.addExact(s.station(station).height(),1)),"lift-call-"+switch(l.axis()){
            case Z_POS->"south";case Z_NEG->"north";case X_POS->"east";case X_NEG->"west";
        });
    }
}
