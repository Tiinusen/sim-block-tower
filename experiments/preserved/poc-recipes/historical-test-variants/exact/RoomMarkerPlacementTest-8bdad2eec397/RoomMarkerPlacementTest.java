import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

/** Room markers teleport to canonical Z/Y and stay INSIDE purchased X. */
public final class RoomMarkerPlacementTest {
    private static int checked=0;
    private static void check(boolean b,String message){checked++;if(!b)throw new AssertionError(message);}
    public static void main(String[] args){
        Universe u=new Universe();
        Tower t=u.create(UUID.randomUUID(),"Placement",new Pos(100,63,200),-64,1088);
        // centeredCore=true -> front=192, corridor at z=206, floors at 64,69,74.
        check(t.frontZ()==192,"centered depth");
        var front=RoomMarkerPlacement.snap(t,new Pos(102,64,181),Set.of());
        check(front.pos().equals(new Pos(102,64,206)),"placement ten blocks in front must teleport to corridor");
        check(front.moved(),"front placement moves");
        var rear=RoomMarkerPlacement.snap(t,new Pos(98,65,224),Set.of());
        check(rear.pos().equals(new Pos(98,64,206)),"behind tower should snap to same corridor row");
        var farRight=RoomMarkerPlacement.snap(t,new Pos(112,64,206),Set.of());
        check(farRight.pos().x()==105,"right-outside placement clamps to right X boundary");
        var farLeft=RoomMarkerPlacement.snap(t,new Pos(88,64,206),Set.of());
        check(farLeft.pos().x()==95,"left-outside placement clamps to left X boundary");
        var upper=RoomMarkerPlacement.snap(t,new Pos(100,71,191),Set.of());
        check(upper.floor()==1&&upper.pos().y()==69,"snap on same floor, not lobby");
        check(upper.pos().z()==206,"upper markers share the same corridor Z");
        var used=RoomMarkerPlacement.snap(t,new Pos(103,64,206),Set.of(new Pos(103,64,206)));
        check(used.pos().x()==104,"a used right corridor slot should search inward");
        var usedLeft=RoomMarkerPlacement.snap(t,new Pos(97,64,206),Set.of(new Pos(97,64,206)));
        check(usedLeft.pos().x()==96,"a used left corridor slot should search inward");
        Set<Pos> full=new HashSet<>();for(int x=t.minX;x<=t.maxX;x++)full.add(new Pos(x,64,206));
        try{RoomMarkerPlacement.snap(t,new Pos(100,64,206),full);throw new AssertionError("should reject full corridor");}
        catch(IllegalStateException expected){checked++;}
        check(!RoomMarkerPlacement.nearby(t,new Pos(100,64,100)),"placement very far from tower is disallowed");
        System.out.println("PASS "+checked+" corridor anchor snapping tests");
    }
}
