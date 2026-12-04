package com.simblocktower.core;

import java.util.*;
import com.simblocktower.core.TowerWorld.Tower;
import com.simblocktower.core.Geometry.Pos;

/** A five-by-five, four-block-tall reception around the saved logical tower
 * core coordinate. Style 3's physical treasury is recessed at that coordinate,
 * whereas all legacy styles keep their original chest at Y+1. The new builder
 * also owns the two entrance arches. The logical tower origin NEVER moves.
 */
public final class ReceptionPlan {
    private ReceptionPlan(){}
    public enum Cell { OAK_WALL, CORNER_POST, ENTRANCE_POST, ENTRANCE_BEAM, LOWER_COUNTER, GATE_OPEN, REGISTER,
        AVAILABLE_KEYS, RETURNED_KEYS, ROOF, LAMP }
    public record Fixture(Pos pos, Cell kind, int index) {}
    public static List<Fixture> fixtures(Tower t){
        ArrayList<Fixture> result=new ArrayList<>();
        int cx=t.core.x(),cy=t.core.y(),cz=t.core.z();
        // R7.54: new towers build both real lobby entrance arches FIRST, rather
        // than magically materializing them during terrain preparation.
        // The open center three columns remain a physically traversable door.
        if(t.receptionStyle>=3)for(int z:new int[]{t.frontZ(),t.frontZ()+Geometry.DEPTH-1}){
            for(int dx:new int[]{-2,2})for(int dy=1;dy<=3;dy++)
                result.add(new Fixture(new Pos(cx+dx,cy+dy,z),Cell.ENTRANCE_POST,-1));
            for(int dx=-2;dx<=2;dx++)
                result.add(new Fixture(new Pos(cx+dx,cy+4,z),Cell.ENTRANCE_BEAM,-1));
        }
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
            int x=cx+dx,z=cz+dz;
            if(Math.abs(dx)==2||Math.abs(dz)==2){
                Cell wall;
                if(dx==0&&dz==-2)wall=Cell.AVAILABLE_KEYS;
                else if(dx==0&&dz==2)wall=Cell.RETURNED_KEYS;
                else if(Math.abs(dx)==2&&dz==0)wall=Cell.GATE_OPEN;
                else if(Math.abs(dx)==2&&Math.abs(dz)==1)wall=Cell.LOWER_COUNTER;
                else wall=Cell.OAK_WALL;
                result.add(new Fixture(new Pos(x,cy+1,z),wall,-1));
                // One spruce-fence segment at counter/head height. Solid
                // spruce above and below supports the canopy without a
                // three-block fence post obscuring the lobby view.
                if(Math.abs(dx)==2&&Math.abs(dz)==2)
                    result.add(new Fixture(new Pos(x,cy+2,z),Cell.CORNER_POST,-1));
                // The former upper blueprint trays are retired. Keep the six
                // structural wall cells; never leave holes in the reception.
                result.add(new Fixture(new Pos(x,cy+3,z),Cell.OAK_WALL,-1));
            }
            result.add(new Fixture(new Pos(x,cy+4,z),dx==0&&dz==0?Cell.LAMP:Cell.ROOF,-1));
        }
        // Four custom compact desk bells on the counters: one each for Cashier,
        // Foreman, Maintenance and player-run Check-in. Station ownership
        // and interaction belong to ReceptionBellService, not vanilla BELL.
        for(int dx:new int[]{-2,2})for(int dz:new int[]{-1,1})
            result.add(new Fixture(new Pos(cx+dx,cy+2,cz+dz),Cell.REGISTER,-1));
        return List.copyOf(result);
    }
    /** New receptions recess the real chest one floor block lower, into the
     * logical core cell. The core remains an immutable coordinate in the save,
     * not a physical collision block. Existing worlds retain the old chest. */
    public static Pos treasury(Tower t){return t.receptionStyle>=3?t.core:t.core.plus(0,1,0);}
    public static Pos keys(Tower t,boolean returned){return t.core.plus(0,1,returned?2:-2);}
    public static Pos station(Tower t,String role){return switch(role){
        case "cashier"->t.core.plus(-1,1,-1);
        case "builder"->t.core.plus(1,1,-1);
        case "maintenance"->t.core.plus(-1,1,1);
        case "checkin"->t.core.plus(1,1,1);
        default->throw new IllegalArgumentException("Unknown reception role "+role);
    };}
}
