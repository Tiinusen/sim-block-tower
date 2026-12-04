import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

/** Paid autobuild repair tests; midnight never restores floor blocks. */
public final class RoomAutoFloorTest {
    private static int checked=0;
    static void check(boolean ok,String message){checked++;if(!ok)throw new AssertionError(message);}
    static final class FakeWorld implements WorldView {
        final Map<Pos,Material> blocks=new HashMap<>();
        public Material read(Pos p){return blocks.getOrDefault(p,Material.AIR);}
        public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
        public void put(Pos p,Material m){if(m==Material.AIR)blocks.remove(p);else blocks.put(p,m);}
    }
    public static void main(String[] args){
        Universe u=new Universe();Tower t=u.create(UUID.randomUUID(),"Repair",new Pos(0,63,0),-64,1088);
        t.minX=-12;t.maxX=16;
        int x=4;int floor=0;FakeWorld w=new FakeWorld();
        t.shellColumns.computeIfAbsent(floor,k->new TreeSet<>()).add(x);
        for(var e:ShellSystem.column(t,0,x).entrySet())w.put(e.getKey(),e.getValue());
        Pos floorCell=new Pos(x,63,t.frontZ()+11);
        check(w.read(floorCell)==Material.FLOOR,"initial structural floor");
        w.put(floorCell,Material.AIR);
        check(ShellSystem.quoteRepairRange(t,0,x,x,w)==1,"missing floor quoted as one coin");
        long before=t.money.balance();
        var fix=ShellSystem.repairRange(t,0,x,x,w,u.simDay());
        check(fix.placed()==1&&fix.coins()==1,"floor repaired by explicit paid action");
        check(w.read(floorCell)==Material.FLOOR,"floor built at original Y");
        check(t.money.balance()==before-1,"repair charges exact value");
        check(ShellSystem.repairRange(t,0,x,x,w,u.simDay()).coins()==0,"correct floor is free to reuse");
        w.put(floorCell,Material.CORE); // incorrect real block must be explicitly reclaimed first
        try{ShellSystem.repairRange(t,0,x,x,w,u.simDay());throw new AssertionError("would overwrite wrong floor");}
        catch(IllegalStateException expected){checked++;}
        check(w.read(floorCell)==Material.CORE,"wrong floor not silently overwritten");
        w.put(floorCell,Material.AIR); // confirmed clear in Minecraft adapter
        check(ShellSystem.repairRange(t,0,x,x,w,u.simDay()).coins()==1,"confirmed removal can be rebuilt for a coin");
        check(ShellSystem.builtColumns(t,0)==1,"shell remains separately registered");
        System.out.println("PASS "+checked+" paid room-floor repair tests");
    }
}
