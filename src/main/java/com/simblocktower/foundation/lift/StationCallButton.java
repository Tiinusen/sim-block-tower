package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.core.Ids.CellKey;
import java.util.*;
import java.util.stream.DoubleStream;
import static com.simblocktower.foundation.lift.LiftTypes.*;
import static com.simblocktower.foundation.lift.ShaftSpaceIndex.*;

/** A single wall-integrated call control beside the two STANDARD door columns.
 * Fixed construction, never part of the cabin or moving-cell transfer. */
public record StationCallButton(CellKey cell,String target){
    /** Only geometry for a nearby standing player. The native owner must freshly
     * verify every returned cell, support, actual body and collision; no queue grant. */
    public record Standing(double minX,double minY,double minZ,double maxX,double maxY,double maxZ){
        private boolean valid(int y){
            return DoubleStream.of(minX,minY,minZ,maxX,maxY,maxZ).allMatch(Double::isFinite)
                &&maxX>minX&&maxX-minX<=1&&maxZ>minZ&&maxZ-minZ<=1&&maxY>minY
                &&Math.abs(minY-y)<=.001&&maxY<=y+2.0;
        }
    }
    public Set<CellKey> standingScope(Standing b,Set<CellKey> walk){
        int y=Math.subtractExact(cell.y(),1);
        if(!b.valid(y)||Math.hypot((b.minX()+b.maxX())/2-cell.x()-.5,(b.minZ()+b.maxZ())/2-cell.z()-.5)>3.0)return Set.of();
        var feet=new HashSet<CellKey>();
        for(long x=(long)Math.floor(b.minX());x<=Math.floor(Math.nextDown(b.maxX()));x++)
            for(long z=(long)Math.floor(b.minZ());z<=Math.floor(Math.nextDown(b.maxZ()));z++){
                if(x<Integer.MIN_VALUE||x>Integer.MAX_VALUE||z<Integer.MIN_VALUE||z>Integer.MAX_VALUE)return Set.of();
                feet.add(new CellKey(cell.dimension(),(int)x,y,(int)z));
            }
        return walk.containsAll(feet)?Set.copyOf(feet):Set.of();
    }
    public static StationCallButton at(Service s,Layout l,UUID station){
        if(s.profile()!=Profile.STANDARD||!CabinGeometry.matches(s,l))throw new IllegalArgumentException("standard call geometry required");
        return new StationCallButton(l.doorCell(l.width()-1,Math.addExact(s.station(station).height(),1)),"lift-call-"+switch(l.axis()){
            case Z_POS->"south";case Z_NEG->"north";case X_POS->"east";case X_NEG->"west";
        });
    }
}
