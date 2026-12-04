import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

public final class ProjectionAndRepairTest {
    static int assertions;
    static void check(boolean value,String description){assertions++;if(!value)throw new AssertionError(description);}
    static class Fake implements WorldView {
        final Map<Pos,Material> data=new HashMap<>();
        public Material read(Pos p){return data.getOrDefault(p,Material.AIR);}
        public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
        public void put(Pos p,Material m){if(m==Material.AIR)data.remove(p);else data.put(p,m);}
    }
    public static void main(String... args){
        check(!ProjectionPolicy.roomGhostAllowed(false,false),"orphaned invalid room must not ghost");
        check(!ProjectionPolicy.roomGhostAllowed(false,true),"completed room without marker must not ghost");
        check(!ProjectionPolicy.roomGhostAllowed(true,true),"active room must not ghost");
        check(ProjectionPolicy.roomGhostAllowed(true,false),"placed blueprint must ghost");
        check(!ProjectionPolicy.shellGhostAllowed(false,true),"removed shell marker must not ghost");
        check(!ProjectionPolicy.shellGhostAllowed(true,false),"distant shell marker must not ghost");
        check(ProjectionPolicy.shellGhostAllowed(true,true),"nearby selected shell marker can ghost");
        Universe u=new Universe(); Tower t=u.create(UUID.randomUUID(),"Repair lab",new Pos(0,80,0),-64,1088);Fake w=new Fake();
        check(ShellSystem.quoteRepair(t,0,w)==0,"unbuilt shell is not a repairable registered shell");
        var built=ShellSystem.build(t,0,t.minX,t.maxX,w,0,false);
        check(built.columns()==2*LobbyEntrance.STARTER_HALF_WIDTH+1,"new wider shell built");
        Pos missing=ShellSystem.column(t,0,0).entrySet().stream().filter(e->e.getValue()==Material.CEILING).findFirst().orElseThrow().getKey();
        w.put(missing,Material.AIR);
        check(ShellSystem.quoteRepair(t,0,w)==1,"missing registered ceiling quoted exactly");
        long before=t.money.balance();var repair=ShellSystem.repair(t,0,w,1);
        check(repair.placed()==1&&repair.coins()==1,"repair actually placed one real block");
        check(t.money.balance()==before-1,"repair charge exactly one coin");
        check(w.read(missing)==Material.CEILING,"real ceiling restored in world");
        w.put(missing,Material.FURNITURE);
        try{ShellSystem.quoteRepair(t,0,w);throw new AssertionError("obstruction not detected");}
        catch(IllegalStateException expected){assertions++;}
        check(w.read(missing)==Material.FURNITURE,"unsafe obstruction left untouched");
        // Large registered decks are repaired in safe bounded batches.
        Tower large=u.create(UUID.randomUUID(),"Large repair",new Pos(150,80,100),-64,1088);
        Fake broad=new Fake();
        check(large.expandTo(130,170,0,0),"expanded large tower for repair test");
        ShellSystem.build(large,0,130,161,broad,0,false);
        check(ShellSystem.quoteRepair(large,0,broad)==0,"intact large shell has no repair bill");
        int deleted=0;
        for(int x=130;x<=161;x++)for(var cell:ShellSystem.column(large,0,x).entrySet()){
            if(deleted>=560)break;
            if(broad.read(cell.getKey())!=Material.AIR){broad.put(cell.getKey(),Material.AIR);deleted++;}
        }
        check(deleted>=512,"damaged at least one full bounded batch");
        check(ShellSystem.quoteRepair(large,0,broad)==512,"large repair quote capped to batch limit");
        large.money.credit(10000,0,"repair reserve");
        check(ShellSystem.repair(large,0,broad,1).placed()==512,"first repair batch completes");
        check(ShellSystem.quoteRepair(large,0,broad)==deleted-512,"remaining damage quoted");
        check(ShellSystem.repair(large,0,broad,1).placed()==deleted-512,"subsequent repair completes");
        System.out.println("PASS "+assertions+" projection-lifetime and shell-repair assertions.");
    }
}
