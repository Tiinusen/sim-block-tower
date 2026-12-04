import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;
import java.util.*;
/** Contract for both future tablets. The selector never touches world blocks. */
public final class TabletMarkerPlacementTest {
    static int n=0;
    static void ok(boolean b,String msg){n++;if(!b)throw new AssertionError(msg);}
    public static void main(String[]a){
        Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Virtual tablet",new Pos(0,64,8),5000,32);
        int lo=t.minX+1,hi=t.maxX-1,front=t.frontZ()+1,rear=t.frontZ()+Geometry.DEPTH-2;
        var pick=TabletMarkerPlacement.resolve(t,new Pos(0,65,t.frontZ()+14),TabletMarkerPlacement.Tool.ROOM,p->true);
        ok(pick.marker().equals(new Pos(0,65,t.frontZ()+14)),"exact cross-room target not in front of player");
        ok(!pick.clamped()&&!pick.nudged(),"no movement when safe");
        var insideRoom=TabletMarkerPlacement.resolve(t,new Pos(t.maxX-1,65,t.frontZ()+4),
            TabletMarkerPlacement.Tool.ROOM,p->true);
        ok(insideRoom.marker().x()==t.maxX-1
           &&insideRoom.marker().z()>=t.frontZ()+Geometry.CORRIDOR_START_Z,
           "room survey stays at same X on the shared corridor");
        var a1=TabletMarkerPlacement.resolve(t,new Pos(-500,65,t.frontZ()-200),TabletMarkerPlacement.Tool.CONSTRUCTION,p->true);
        ok(a1.marker().x()==lo&&a1.marker().z()==t.frontZ()+Geometry.CORRIDOR_START_Z,"boundary clamps X while avoiding lobby entrance on Z");
        ok(a1.clamped(),"clamp visibly reported");
        var a2=TabletMarkerPlacement.resolve(t,new Pos(500,65,t.frontZ()+500),TabletMarkerPlacement.Tool.CONSTRUCTION,p->true);
        ok(a2.marker().x()==hi&&a2.marker().z()==rear,"far side is also interior");
        Set<Pos> occupied=new HashSet<>();Pos target=new Pos(0,65,t.frontZ()+11);occupied.add(target);
        var a3=TabletMarkerPlacement.resolve(t,target,TabletMarkerPlacement.Tool.ROOM,p->!occupied.contains(p));
        ok(!a3.marker().equals(target)&&a3.nudged(),"occupied target never overwritten");
        ok(!occupied.contains(a3.marker()),"nearest alternate must be empty");
        ok(a3.marker().x()==target.x()&&a3.marker().z()==t.frontZ()+Geometry.CORRIDOR_START_Z,
            "invalid target only moves along Z to the shared corridor");
        var lobby=TabletMarkerPlacement.resolve(t,new Pos(0,65,t.core.z()),TabletMarkerPlacement.Tool.ROOM,p->true);
        ok(lobby.marker().z()==t.frontZ()+Geometry.CORRIDOR_START_Z,
            "the reserved 5x5 lobby must never hold a survey marker");
        ok(!TabletMarkerPlacement.reserved(t,lobby.floor(),lobby.marker().x(),lobby.marker().z()),
            "chosen survey position is not a registered reception/entrance");
        var upper=TabletMarkerPlacement.resolve(t,new Pos(2,70,t.frontZ()+13),TabletMarkerPlacement.Tool.ROOM,p->true);
        ok(upper.marker().y()==70&&upper.floor()==1,"same intended floor, canonical foot Y");
        try{TabletMarkerPlacement.resolve(t,target,TabletMarkerPlacement.Tool.ROOM,p->false);throw new AssertionError("occupied should fail");}
        catch(IllegalStateException expected){ok(expected.getMessage().contains("no blocks changed"),"blocked never mutates");}
        try{TabletMarkerPlacement.resolve(t,new Pos(0,30,t.frontZ()),TabletMarkerPlacement.Tool.ROOM,p->true);throw new AssertionError("below should fail");}
        catch(IllegalArgumentException expected){n++;}
        System.out.println("PASS "+n+" non-destructive, boundary-inset virtual tablet marker checks");
    }
}
