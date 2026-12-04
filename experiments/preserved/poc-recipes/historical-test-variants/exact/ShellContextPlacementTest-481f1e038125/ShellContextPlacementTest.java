import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.ShellPlacement.*;
import com.simblocktower.core.TowerWorld.*;

/** Context walls and partial shells, including two transparent outer facades. */
public class ShellContextPlacementTest {
  static int checks;
  static void yes(boolean p,String msg){checks++;if(!p)throw new AssertionError(msg);}
  static class Fake implements WorldView {
    Map<Pos,Material> data=new HashMap<>();
    public Material read(Pos p){return data.getOrDefault(p,Material.AIR);}
    public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
    public void put(Pos p,Material m){data.put(p,m);}
    void place(Map<Pos,Material> blocks){blocks.forEach(this::put);}
  }
  public static void main(String[] args){
    var universe=new Universe();Tower tower=universe.create(UUID.randomUUID(),"Context",new Pos(10,80,25),-64,2048);
    Fake world=new Fake();int z=tower.frontZ();
    Selection left=ShellPlacement.locate(tower,0,new Pos(tower.minX+1,81,z+8),world);
    Selection right=ShellPlacement.locate(tower,0,new Pos(tower.maxX-1,81,z+8),world);
    yes(left.face()==Face.LEFT&&left.wallX()==tower.minX,"left wall must follow marker position");
    yes(right.face()==Face.RIGHT&&right.wallX()==tower.maxX,"right wall must follow marker position");
    Selection front=ShellPlacement.locate(tower,0,new Pos(10,81,z+1),world);
    Selection back=ShellPlacement.locate(tower,0,new Pos(10,81,z+15),world);
    yes(front.face()==Face.FRONT&&back.face()==Face.REAR,"glass facade selection");
    var leftWall=ShellPlacement.wall(tower,0,left);
    yes(leftWall.size()==3*15,"end-wall height/depth mismatch");
    world.place(leftWall);world.place(ShellPlacement.wall(tower,0,right));
    yes(ShellPlacement.sideComplete(tower,0,tower.minX,world),"left wall not recognized as built");
    yes(ShellPlacement.sideComplete(tower,0,tower.maxX,world),"right wall not recognized as built");
    var frontGlass=ShellPlacement.wall(tower,0,front);
    var backGlass=ShellPlacement.wall(tower,0,back);
    yes(frontGlass.values().stream().allMatch(m->m==Material.GLASS||m==Material.ENTRANCE_POST),"front is glass and oak posts");
    yes(backGlass.values().stream().allMatch(m->m==Material.GLASS||m==Material.ENTRANCE_POST),"rear is glass and oak posts");
    yes(frontGlass.keySet().stream().noneMatch(pos->Math.abs(pos.x()-tower.core.x())<=1),"front lobby arch 3-wide");
    yes(backGlass.keySet().stream().noneMatch(pos->Math.abs(pos.x()-tower.core.x())<=1),"rear lobby arch 3-wide");
    world.place(frontGlass);world.place(backGlass);
    yes(ShellPlacement.enclosed(tower,0,front,world),"four built walls must enclose section");
    var centerSegment=ShellPlacement.section(tower,0,tower.core.x(),world);
    yes(centerSegment.leftX()==tower.minX&&centerSegment.rightX()==tower.maxX,
        "Central tool must find BOTH side walls for floor/ceiling");
    var cornerSegment=ShellPlacement.section(tower,0,tower.maxX,world);
    yes(cornerSegment.leftX()==tower.minX&&cornerSegment.rightX()==tower.maxX,
        "Marker on completed end wall must not produce an empty 0-width section");
    var sideSegment=ShellPlacement.section(tower,0,tower.minX+1,world);
    yes(ShellPlacement.enclosed(tower,0,sideSegment,world),
        "Side marker should unlock floor and ceiling when facades are complete");
    var deck=ShellPlacement.deck(tower,0,front,false);
    var roof=ShellPlacement.deck(tower,0,front,true);
    yes(deck.size()<roof.size(),"lobby core should be excluded from floor");
    yes(!ShellPlacement.complete(roof,world),"roof must not be silently marked built");
    world.place(roof);
    yes(ShellPlacement.complete(roof,world),"roof must become complete after placement");
    yes(ShellPlacement.locate(tower,0,new Pos(tower.maxX+100,81,z+5),world).face()==Face.NONE,
         "out-of-bounds marker must not project");
    // Asymmetric plot, local room wall and corner-adjacent tool.
    Tower edge=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Offset",new Pos(30,80,25),1000,100);
    edge.minX=27;edge.maxX=75;Fake expanded=new Fake();z=edge.frontZ();
    for(int dy=1;dy<=3;dy++)for(int dz=1;dz<=13;dz++)expanded.put(new Pos(28,81+5+dy-1,z+dz),Material.WALL);
    Pos outside=new Pos(27,86,z+13);
    Pos snapped=ShellMarkerPlacement.snap(edge,outside,expanded);
    yes(snapped.equals(outside),"marker outside room wall on bought edge must not snap through wall");
    Selection outsideSide=ShellPlacement.locate(edge,1,snapped,expanded);
    yes(outsideSide.face()==Face.RIGHT&&outsideSide.wallX()==28,"outside left of room targets actual wall, not core-relative direction");
    Selection insideSide=ShellPlacement.locate(edge,1,new Pos(29,86,z+13),expanded);
    yes(insideSide.face()==Face.LEFT&&insideSide.wallX()==28,"inside right of same wall targets identical wall");
    yes(ShellPlacement.locate(edge,1,new Pos(27,86,z+1),expanded).wallX()==28,"side wall at front corner wins when present");
    yes(ShellPlacement.locate(edge,1,new Pos(27,86,z+15),expanded).face()==Face.REAR,"room side ending at Z13 does not steal rear facade");
    for(int dy=1;dy<=3;dy++)for(int dz=1;dz<=13;dz++)expanded.put(new Pos(74,85+dy,z+dz),Material.WALL);
    Pos rightOutside=new Pos(75,86,z+12);
    yes(ShellMarkerPlacement.snap(edge,rightOutside,expanded).equals(rightOutside),"right side also keeps actual approach");
    yes(ShellPlacement.locate(edge,1,rightOutside,expanded).wallX()==74,"right outside selects interior wall");
    yes(ShellPlacement.locate(edge,1,new Pos(73,86,z+12),expanded).wallX()==74,"right inside selects same wall");
    yes(ShellPlacement.locate(edge,2,new Pos(35,91,z+8),expanded).face()==Face.LEFT,"empty asymmetric plot chooses nearer actual edge instead of original core");
    System.out.println("PASS "+checks+" conditional shell/transparent facade tests");
  }
}
