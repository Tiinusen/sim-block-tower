import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.ShellPlacement;
import com.simblocktower.core.TowerWorld.*;

/** Wall purchase must build only the missing directly supported floor strip. */
public class WallFootingTest {
    static int checks;
    static void check(boolean ok,String problem){checks++;if(!ok)throw new AssertionError(problem);}
    static class World implements WorldView {
        final Map<Pos,Material> blocks=new HashMap<>();
        public Material read(Pos pos){return blocks.getOrDefault(pos,Material.AIR);}
        public void put(Pos pos,Material material){blocks.put(pos,material);}
        public boolean canPlace(Pos pos,Material material){return read(pos)==Material.AIR;}
    }
    public static void main(String[] args){
        Tower t=new Universe().create(UUID.randomUUID(),"WallFooting",new Pos(20,80,40),-64,2048);
        for(int floor:new int[]{0,1,2}){
            int base=t.core.y()+floor*Geometry.FLOOR_PITCH;
            for(ShellPlacement.Face face:new ShellPlacement.Face[]{
                    ShellPlacement.Face.LEFT, ShellPlacement.Face.RIGHT,
                    ShellPlacement.Face.FRONT, ShellPlacement.Face.REAR}){
                int boundary=face==ShellPlacement.Face.LEFT?t.minX:t.maxX;
                var section=new ShellPlacement.Selection(face,boundary,t.minX,t.maxX);
                var wall=ShellPlacement.wall(t,floor,section);
                var full=ShellPlacement.wallWithFooting(t,floor,section);
                check(!wall.isEmpty(),"No wall geometry");
                check(full.entrySet().containsAll(wall.entrySet()),"Wall material changed");
                long count=0;
                for(var cell:full.entrySet()){
                    if(!wall.containsKey(cell.getKey())){
                        count++;
                        Pos pos=cell.getKey();
                        check(pos.y()==base,"Support outside floor plane");
                        check(cell.getValue()==Material.FLOOR,"Support is not floor material");
                        check(wall.containsKey(new Pos(pos.x(),base+1,pos.z())),
                              "Support is not DIRECTLY under a wall");
                    }
                }
                check(count==wall.keySet().stream().filter(pos->pos.y()==base+1).count(),
                      "Not exactly one support per bottom wall block");
                check(count<17L*(t.maxX-t.minX+1),"Bought entire floor without consent");
                World w=new World();
                wall.forEach(w::put); // Existing complete wall, missing footing
                long missing=full.entrySet().stream().filter(e->w.read(e.getKey())!=e.getValue()).count();
                check(missing==count,"Already built wall not reused during footing repair");
                full.forEach((pos,m)->{if(w.canPlace(pos,m))w.put(pos,m);});
                check(ShellPlacement.complete(full,w),"Footing repair failed");
                long payable=full.entrySet().stream().filter(e->w.read(e.getKey())!=e.getValue()).count();
                check(payable==0,"Correct blocks charged twice");
                if(floor==0&&!section.side())
                    for(int x=t.core.x()-1;x<=t.core.x()+1;x++)
                        check(!full.containsKey(new Pos(x,base,face==ShellPlacement.Face.FRONT?t.frontZ():t.frontZ()+16)),
                            "Entrance arch wrongly filled with support");
            }
        }
        System.out.println("PASS "+checks+" wall-footing, reuse, lobby-arch and no-free-floor assertions");
    }
}
