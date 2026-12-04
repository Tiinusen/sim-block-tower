import java.util.*;
import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.RoomTemplate.Material;
import com.simblocktower.core.TowerWorld.*;
import com.simblocktower.core.ConstructionOfferPolicy.Offer;
import com.simblocktower.core.ShellPlacement.*;

/** Behavioral contract: same server decision for marker, GUI and payment.
 * Avoid source-string tests which would force logic back into the god class. */
public final class ConstructionOfferPolicyTest {
    private static int checks=0;
    private static void ok(boolean yes,String note){
        checks++;if(!yes)throw new AssertionError(note);
    }
    static final class Cells implements WorldView {
        final Map<Pos,Material> blocks=new HashMap<>();
        public Material read(Pos p){return blocks.getOrDefault(p,Material.AIR);}
        public void put(Pos p,Material m){blocks.put(p,m);}
        public boolean canPlace(Pos p,Material m){return read(p)==Material.AIR;}
        void add(Map<Pos,Material> cells){blocks.putAll(cells);}
    }
    static ConstructionOfferPolicy.Transport transport(boolean ready,boolean lift){
        return new ConstructionOfferPolicy.Transport(){
            public boolean landingReady(int floor,int x){return ready;}
            public boolean connectionAlreadyBuilt(int floor,int x,boolean up,boolean escalator){return false;}
            public boolean liftPossible(Kind kind,Pos site){
                return lift&&kind==Kind.ELEVATOR_SERVICE;
            }
        };
    }
    static List<Offer> offers(Tower t,Pos site,WorldView view,boolean ready,boolean lift){
        return ConstructionOfferPolicy.available(t,site,view,transport(ready,lift));
    }
    public static void main(String[] args){
        Tower t=new Universe().create(UUID.randomUUID(),"Policy test",new Pos(0,64,8),-64,2048);
        Cells cells=new Cells();
        int f=1,y=Geometry.floorY(t.core.y(),f)+1;
        int z=t.frontZ(),middle=t.core.x()+2;
        // F1 wall tests have an actual completed F0 roof. A floating wall
        // must NOT be offered, even with its own proposed footing.
        for(int x=t.minX;x<=t.maxX;x++)for(int dz=0;dz<Geometry.DEPTH;dz++)
            cells.put(new Pos(x,y-1,z+dz),Material.CEILING);
        Pos facadeSurvey=new Pos(middle,y,z+15);
        List<Offer> initial=offers(t,facadeSurvey,cells,false,false);
        ok(initial.contains(Offer.WALL),"wall selectable at glass-side position");
        ok(!initial.contains(Offer.GLASS),"glass requires BOTH complete end walls");
        ok(!initial.contains(Offer.FLOOR)&&!initial.contains(Offer.CEILING),
            "no floor/ceiling until four sides really bound the region");
        cells.add(ShellPlacement.wall(t,f,new Selection(Face.LEFT,t.minX,t.minX,t.maxX)));
        ok(!offers(t,facadeSurvey,cells,false,false).contains(Offer.GLASS),
            "one end wall never unlocks glass");
        cells.add(ShellPlacement.wall(t,f,new Selection(Face.RIGHT,t.maxX,t.minX,t.maxX)));
        ok(offers(t,facadeSurvey,cells,false,false).contains(Offer.GLASS),
            "two ends unlock glass");
        cells.add(ShellPlacement.wall(t,f,new Selection(Face.FRONT,0,t.minX,t.maxX)));
        cells.add(ShellPlacement.wall(t,f,new Selection(Face.REAR,0,t.minX,t.maxX)));
        List<Offer> enclosed=offers(t,facadeSurvey,cells,false,false);
        ok(enclosed.contains(Offer.WALL),"interior divider remains a valid alternative");
        ok(!enclosed.contains(Offer.GLASS),"already completed glass not sold twice");
        ok(enclosed.contains(Offer.FLOOR),"enclosed section offers missing floor");
        ok(!enclosed.contains(Offer.CEILING),"ceiling only offered after floor paid or built");
        var region=ShellPlacement.section(t,f,middle,cells);
        cells.add(ShellPlacement.deck(t,f,region,false));
        List<Offer> floored=offers(t,facadeSurvey,cells,false,false);
        ok(!floored.contains(Offer.FLOOR),"floor cannot be ordered again");
        ok(floored.contains(Offer.CEILING),"missing roof offered beside finished glass");
        // The same position becomes paid as soon as the queued ceiling exists.
        ConstructionOrders.enqueue(t,ConstructionOrders.Type.SHELL,null,f,200,
            ShellPlacement.deck(t,f,region,true));
        WorldView projected=ConstructionOrders.plannedShell(t,cells);
        ok(!offers(t,facadeSurvey,projected,false,false).contains(Offer.CEILING),
            "paid/queued roof cannot be sold twice");
        Pos corridor=new Pos(t.core.x(),y,z+Geometry.CORRIDOR_START_Z);
        List<Offer> transit=offers(t,corridor,cells,true,true);
        ok(transit.contains(Offer.STAIR_UP),"center corridor allows staircase");
        ok(transit.contains(Offer.ESCALATOR_UP),"center corridor allows escalator");
        ok(transit.contains(Offer.SERVICE_LIFT),"center corridor allows fitting lift");
        ok(!transit.contains(Offer.STANDARD_LIFT),"transport eligibility is per variant");
        ok(!offers(t,corridor,cells,false,true).contains(Offer.STAIR_UP),
            "no staircase until a landing is usable");
        ok(!offers(t,facadeSurvey,cells,true,true).contains(Offer.STAIR_UP),
            "transport not offered at glass-facing Z row");
        ok(ConstructionOfferPolicy.Offer.fromCommand("shell ceiling").equals(Optional.of(Offer.CEILING)),
            "commands roundtrip via typed catalog");
        List<Offer> ordered=ConstructionOfferPolicy.menuOrder(List.of(Offer.ESCALATOR_DOWN,
            Offer.EXPRESS_LIFT,Offer.STAIR_DOWN,Offer.GLASS,Offer.STAIR_UP,Offer.SERVICE_LIFT,
            Offer.ESCALATOR_UP));
        ok(ordered.equals(List.of(Offer.GLASS,Offer.STAIR_UP,Offer.SERVICE_LIFT,
            Offer.ESCALATOR_UP,Offer.STAIR_DOWN,Offer.EXPRESS_LIFT,Offer.ESCALATOR_DOWN)),
            "native three-column menu order");
        ok(ConstructionOfferPolicy.menuOrder(ordered).equals(ordered),"ordering is idempotent");
        ok(ConstructionOfferPolicy.menuOrder(List.of()).isEmpty(),"empty catalog is safe");
        System.out.println("PASS "+checks+" core construction-offer decisions");
    }
}
