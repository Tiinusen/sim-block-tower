import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.ShellPlacement.*;
import java.util.*;

/** Reproduces three client reports: a tablet beside GLASS must allow a
 *  partition; a rear glass facade must have BOTH real/paid side walls and
 *  span the exact plot boundary; four real/paid walls + paid/real floor must
 *  unlock an unbuilt ceiling without letting an unpaid ghost count. */
public final class R772FacadeAndCeilingTest {
    static int checks;
    static void ok(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
    static final class Cells implements WorldView {
        final Map<Pos,Material> data=new HashMap<>();
        @Override public Material read(Pos p){return data.getOrDefault(p,Material.AIR);}
        @Override public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
        @Override public void put(Pos p,Material m){data.put(p,m);}
        void install(Map<Pos,Material> m){data.putAll(m);}
    }
    public static void main(String[] args){
        Tower t=new Universe().create(UUID.randomUUID(),"Real facade eligibility",new Pos(0,64,8),-64,2048);
        Cells physical=new Cells();int f=1,y=Geometry.floorY(t.core.y(),f)+1;
        int rearZ=t.frontZ()+15,walkZ=t.frontZ()+Geometry.CORRIDOR_START_Z;
        int middle=t.core.x()+2;
        Pos glassSurvey=new Pos(middle,y,rearZ),walkSurvey=new Pos(middle,y,walkZ);
        Selection left=new Selection(Face.LEFT,t.minX,t.minX,t.maxX);
        Selection right=new Selection(Face.RIGHT,t.maxX,t.minX,t.maxX);
        Selection rear=ShellPlacement.tabletFacade(t,f,glassSurvey,physical);
        ok(ShellPlacement.tabletSide(t,f,glassSurvey,physical).wallX()==middle,
            "glass-side marker offers a NEW interior wall at own X without existing glass");
        ok(ShellPlacement.tabletSide(t,f,walkSurvey,physical).face()==Face.NONE,
            "walk row retains transit options away from real dividers");
        ok(!ShellPlacement.facadeHasEnds(t,f,rear,physical),"no glass if both side walls missing");
        physical.install(ShellPlacement.wall(t,f,left));
        ok(!ShellPlacement.facadeHasEnds(t,f,rear,physical),"left wall alone never permits glass");
        physical.install(ShellPlacement.wall(t,f,right));
        ok(ShellPlacement.facadeHasEnds(t,f,rear,physical),"two fully built sides permit glass");
        var pane=ShellPlacement.wall(t,f,rear);
        ok(pane.containsKey(new Pos(t.minX,y,t.frontZ()+16)),"front/rear footprint includes left border");
        ok(pane.containsKey(new Pos(t.maxX,y,t.frontZ()+16)),"front/rear footprint includes right border");
        physical.install(pane);
        ok(ShellPlacement.tabletSide(t,f,glassSurvey,physical).wallX()==middle,
            "already built glass must NOT hide interior partition");
        ok(!ShellPlacement.facadeHasEnds(t,f,ShellPlacement.tabletFacade(t,f,
            new Pos(middle,y,walkZ),physical),physical),"glass only at actual facade approach");
        // Once the outer end is built, the one-cell-inset marker means a NEW
        // divider rather than a duplicate work order for the end wall.
        Pos rightInset=new Pos(t.maxX-1,y,rearZ);
        ok(ShellPlacement.tabletSide(t,f,rightInset,physical).wallX()==t.maxX-1,
            "completed exterior end wall unlocks an adjacent interior wall");
        // At F2, where no actual walls exist, a paid work order is the sole
        // source of predicted geometry. Unpaid transient previews are NOT.
        Tower paid=new Universe().create(UUID.randomUUID(),"Paid projects",new Pos(0,64,8),-64,2048);
        int future=2,b=Geometry.floorY(paid.core.y(),future),mid=paid.core.x()+2;
        Cells actual=new Cells();
        actual.install(ShellPlacement.deck(paid,future,
            new Selection(Face.FRONT,0,paid.minX,paid.maxX),false));
        var ghost=ConstructionOrders.plannedShell(paid,actual);
        var section=ShellPlacement.section(paid,future,mid,ghost);
        ok(!ShellPlacement.enclosed(paid,future,section,ghost),
            "unpaid visual projection cannot unlock ceiling");
        List<Selection> four=List.of(
            new Selection(Face.LEFT,paid.minX,paid.minX,paid.maxX),
            new Selection(Face.RIGHT,paid.maxX,paid.minX,paid.maxX),
            new Selection(Face.FRONT,0,paid.minX,paid.maxX),
            new Selection(Face.REAR,0,paid.minX,paid.maxX));
        for(Selection side:four)
            ConstructionOrders.enqueue(paid,ConstructionOrders.Type.SHELL,null,future,200,
                ShellPlacement.wall(paid,future,side));
        ghost=ConstructionOrders.plannedShell(paid,actual);
        section=ShellPlacement.section(paid,future,mid,ghost);
        ok(ShellPlacement.enclosed(paid,future,section,ghost),
            "four PAID-but-unfinished walls may unlock a next paid project");
        ok(!ShellPlacement.enclosed(paid,future,section,actual),
            "paid walls cannot magically become physically built walls");
        ok(ShellPlacement.complete(ShellPlacement.deck(paid,future,section,false),ghost),
            "real floor is recognized while paid wall orders are queued");
        ok(!ShellPlacement.complete(ShellPlacement.deck(paid,future,section,true),ghost),
            "an unbuilt roof remains eligible at same glass-side marker");
        ok(ShellPlacement.tabletSide(paid,future,new Pos(mid,b+1,paid.frontZ()+15),ghost).wallX()==mid,
            "paid glass does not prevent a subsequent genuine interior divider");
        // A missing right-edge segment cannot count as a complete side wall.
        Cells almost=new Cells();almost.install(ShellPlacement.wall(t,f,left));
        Map<Pos,Material> broken=new LinkedHashMap<>(ShellPlacement.wall(t,f,right));
        broken.remove(new Pos(t.maxX,y+2,t.frontZ()+15));
        almost.install(broken);
        ok(!ShellPlacement.facadeHasEnds(t,f,rear,almost),
            "missing outermost edge segment makes full rear glass ineligible");
        System.out.println("PASS "+checks+" R7.72 facade, interior wall and ceiling cases");
    }
}
