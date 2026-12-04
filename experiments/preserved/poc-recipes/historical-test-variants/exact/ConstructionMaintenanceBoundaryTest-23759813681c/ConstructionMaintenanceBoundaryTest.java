import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;
/** Optional intentional 2x3 corridor opening away from true X end boundaries
 * must never be mistaken for missing structural wall at midnight. */
public final class ConstructionMaintenanceBoundaryTest{
 static int checks;
 static void ok(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 public static void main(String[] args){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Expandable",new Pos(0,64,8),2000,20);
  t.centeredCore=true;t.shellColumns.computeIfAbsent(0,unused->new HashSet<>()).addAll(List.of(t.minX,0,t.maxX));
  class World implements WorldView{
   public Material read(Pos p){return Material.AIR;}
   public boolean canPlace(Pos p,Material m){return true;}
   public void put(Pos p,Material m){}
  }
  int start=t.frontZ();
  List<MaintenancePlanner.Task> repairs=MaintenancePlanner.structure(t,new World(),0,0,1,2000);
  for(int dy=1;dy<=3;dy++)for(int z=14;z<=15;z++){
   Pos opening=new Pos(0,t.core.y()+dy,start+z);
   ok(repairs.stream().noneMatch(j->j.at().equals(opening)),"interior 2x3 corridor opening stays open "+opening);
  }
  Pos trueBoundary=new Pos(t.maxX,t.core.y()+1,start+14);
  var boundary=MaintenancePlanner.structure(t,new World(),0,t.maxX,1,2000);
  ok(boundary.stream().anyMatch(j->j.at().equals(trueBoundary)),"real outer shell boundary repair remains valid");
  System.out.println("PASS "+checks+" protected expandable corridor opening and real shell boundary");
 }
}
