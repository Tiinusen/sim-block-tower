import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;
import java.util.*;
/** Paid lobby roof must never overwrite the reception's one special lantern. */
public final class ShellRoofReceptionOwnershipTest{
 static int n;static void ok(boolean b,String msg){n++;if(!b)throw new AssertionError(msg);}
 public static void main(String[] args){
  Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Reception ceiling",new Pos(0,64,8),10000,40);
  t.centeredCore=true;t.receptionStyle=3;t.receptionBuilt=true;
  var across=new ShellPlacement.Selection(ShellPlacement.Face.FRONT,0,t.minX,t.maxX);
  var roof=ShellPlacement.deck(t,0,across,true);
  var center=t.core.plus(0,4,0);
  ok(!roof.containsKey(center),"reception sea lantern is not a payable/replacable shell cell");
  ok(roof.get(center.plus(1,0,0))==Material.CEILING,"nearest ordinary roof segment remains in blueprint");
  ok(roof.get(center.plus(-1,0,0))==Material.CEILING,"other adjacent roof segment remains in blueprint");
  ok(roof.size()>60,"all other roof segments remain for paid construction");
  t.receptionStyle=1;
  ok(ShellPlacement.deck(t,0,across,true).containsKey(center),"only deployed reception fixture owns exemption");
  System.out.println("PASS "+n+" reception-safe physical roof blueprint tests");
 }
}
