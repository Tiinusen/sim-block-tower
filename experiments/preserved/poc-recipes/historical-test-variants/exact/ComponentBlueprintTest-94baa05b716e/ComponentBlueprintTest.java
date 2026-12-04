import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

/** R6 UX: every purchasable shell category is a subset of the same complete blueprint. */
public final class ComponentBlueprintTest {
    private static int checks;
    private static void check(boolean b, String reason){checks++; if(!b)throw new AssertionError(reason);}
    public static void main(String[] args){
        Tower t=new Universe().create(UUID.randomUUID(),"R6",new Pos(10,70,30),-64,1088);
        int front=t.frontZ();int rear=front+16;
        var owned=new LinkedHashMap<Pos,Material>();
        for(int x=t.minX;x<=t.maxX;x++)owned.putAll(ShellSystem.column(t,0,x));
        var pieces=new LinkedHashMap<Pos,Material>();
        for(String name:List.of("floor","ceiling","glass","backwall","left","right")){
            var part=ShellSystem.component(t,0,name);
            check(!part.isEmpty(),name+" contains physical cells");
            for(var e:part.entrySet()){
                check(e.getValue()==owned.get(e.getKey()),"part does not match real shell blueprint");
                pieces.put(e.getKey(),e.getValue());
            }
        }
        check(pieces.equals(owned),"component purchases collectively cover every physical shell cell");
        check(!owned.containsKey(new Pos(t.core.x(),t.core.y()+1,front)),"front arch center free");
        check(!owned.containsKey(new Pos(t.core.x()-1,t.core.y()+2,rear)),"rear arch left free");
        check(!owned.containsKey(new Pos(t.core.x()+1,t.core.y()+3,front)),"front arch right free");
        check(owned.get(new Pos(t.core.x()+2,t.core.y()+2,front))==Material.ENTRANCE_POST,"front arch has oak posts");
        check(owned.get(new Pos(t.minX,t.core.y()+2,front+8))==Material.WALL,"left end wall present");
        check(owned.get(new Pos(t.maxX,t.core.y()+2,front+8))==Material.WALL,"right end wall present");
        check(owned.get(new Pos(t.core.x(),t.core.y()+4,front))==Material.ENTRANCE_BEAM,"front arch has oak beam");
        check(t.minX==t.core.x()-5&&t.maxX==t.core.x()+5,"reception-ready starter width five columns each side");
        for(int z:new int[]{front,rear})for(int dx=-2;dx<=2;dx++){
            check(owned.get(new Pos(t.core.x()+dx,t.core.y(),z))==Material.FLOOR,"arch floor remains stone");
            check(owned.get(new Pos(t.core.x()+dx,t.core.y()+4,z))==Material.ENTRANCE_BEAM,"continuous oak lintel");
        }
        System.out.println("PASS "+checks+" shell component / lobby arch checks");
    }
}
