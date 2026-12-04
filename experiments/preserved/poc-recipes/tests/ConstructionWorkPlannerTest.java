import com.simblocktower.core.*;
import com.simblocktower.core.ConstructionOrders.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import java.util.*;
public class ConstructionWorkPlannerTest{
 static void ok(boolean pass,String text){if(!pass)throw new AssertionError(text);}
 public static void main(String[]args){
  Pos here=new Pos(0,65,0),near=new Pos(0,66,0),far=new Pos(6,65,0);
  ok(ConstructionWorkPlanner.overlappingReach(here,near),"one working column reserved as one zone");
  ok(!ConstructionWorkPlanner.overlappingReach(here,far),"remote builder can work independently");
  UUID first=UUID.randomUUID(),second=UUID.randomUUID();
  ok(!ConstructionWorkPlanner.freeOfCrew(near,second,Map.of(first,here)),"no competing builder in 5x5x5");
  ok(ConstructionWorkPlanner.freeOfCrew(far,second,Map.of(first,here)),"remote target can be chosen");
  List<Cell> choices=List.of(new Cell(far,Material.WALL,Phase.LEFT_WALL),
   new Cell(near,Material.WALL,Phase.LEFT_WALL));
  ok(ConstructionWorkPlanner.select(choices,here,false,new Random(3)).pos().equals(near),"continue at nearest unfinished block");
  ok(ConstructionWorkPlanner.select(choices,here,true,new Random(3))!=null,"random fallback always offers candidate");
  List<Cell> columnOrRow=List.of(new Cell(new Pos(1,65,0),Material.WALL,Phase.FACADES),
      new Cell(new Pos(0,67,0),Material.WALL,Phase.FACADES));
  ok(ConstructionWorkPlanner.select(columnOrRow,here,false,new Random(2)).pos().equals(new Pos(0,67,0)),
      "finish an existing vertical wall column before moving to adjacent row");
  Job room=new Job(UUID.randomUUID(),Type.ROOM,null,0,120,List.of(
   new Cell(here,Material.FLOOR,Phase.FLOOR),new Cell(near,Material.WALL,Phase.LEFT_WALL),
   new Cell(far,Material.CEILING,Phase.CEILING)));
  ok(ConstructionWorkPlanner.rank(room,room.cells.getFirst())==0,"room floor first");
  ok(ConstructionWorkPlanner.rank(room,room.cells.get(1))==1&&ConstructionWorkPlanner.rank(room,room.cells.get(2))==1,
   "wall and attached roof are one structural phase");
  System.out.println("PASS smart crew target allocation, floor priority, distance, separation");
 }
}
