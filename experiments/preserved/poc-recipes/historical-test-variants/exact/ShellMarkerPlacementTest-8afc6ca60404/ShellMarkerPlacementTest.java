import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.TowerWorld.*;
public class ShellMarkerPlacementTest {
 static int n;
 static void ok(boolean condition,String message){n++;if(!condition)throw new AssertionError(message);}
 public static void main(String[] args){
  Tower t=new Universe().create(UUID.randomUUID(),"shell",new Pos(15,70,20),-64,2048);
  int z=t.frontZ();
  Pos roof=ShellMarkerPlacement.snap(t,new Pos(t.minX,75,z+8));
  ok(roof.y()==76,"Clicked lower roof must anchor shell at upper corridor height");
  ok(roof.x()==t.minX+1,"Marker on left boundary must shift inward 1 X");
  ok(ShellMarkerPlacement.snap(t,new Pos(t.maxX,75,z+8)).x()==t.maxX-1,"Right boundary shift");
  ok(ShellMarkerPlacement.snap(t,new Pos(t.minX,75,z)).x()==t.minX,"Glass wall position must not shift X");
  ok(ShellMarkerPlacement.snap(t,new Pos(t.core.x(),76,z+8)).y()==76,"No support required at unbuilt floor");
  ok(ShellMarkerPlacement.snap(t,new Pos(t.core.x(),80,z+8)).y()==81,"Third floor anchored to correct height");
  for(int i=0;i<10;i++)ok(ShellMarkerPlacement.snap(t,new Pos(t.core.x(),70+i*5,z+4)).y()==71+i*5,"Multi-storey snapping drift");
  t.minX-=15;t.maxX+=15;
  for(var kind:List.of(RoomTemplate.Kind.ELEVATOR_SERVICE,RoomTemplate.Kind.ELEVATOR_STANDARD,RoomTemplate.Kind.ELEVATOR_EXPRESS)){
   int f=kind==RoomTemplate.Kind.ELEVATOR_EXPRESS?15:2, left=t.core.x()-3;
   Room r=new Room(UUID.randomUUID(),kind,left,f);r.status=Status.ACTIVE;r.everActive=true;t.rooms.put(r.id,r);
   for(int row:List.of(14,15))for(int x=left+1;x<left+kind.width-1;x++){
    boolean blocked=false;try{ShellMarkerPlacement.snap(t,new Pos(x,Geometry.floorY(t.core.y(),f)+1,z+row));}catch(IllegalArgumentException ex){blocked=ex.getMessage().contains("Reserved lift entrance");}
    ok(blocked,"Shell Block cannot obstruct "+kind+" corridor "+row);
   }
   ok(ShellMarkerPlacement.snap(t,new Pos(left,Geometry.floorY(t.core.y(),f)+1,z+14)).x()==left,"side Shell marker allowed");t.rooms.remove(r.id);
  }
  System.out.println("PASS "+n+" shell marker height/side snaps");
 }
}
