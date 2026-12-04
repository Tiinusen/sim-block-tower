import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.*;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

public class LandPolicyTest {
    private static int checks;
    private static void check(boolean v,String reason){checks++;if(!v)throw new AssertionError(reason);}
    public static void main(String[] args){
        Universe u=new Universe();UUID owner=UUID.randomUUID();Tower t=u.create(owner,"Proposed",new Pos(0,70,0),-64,1088);
        check(t.minX==-5 && t.maxX==5,"eleven-column initial width");
        // Starter plot only contains the three-block entrance with two frame columns.
        try{t.blueprint(RoomTemplate.Kind.OFFICE,0,3,true);throw new AssertionError("unpaid office allowed");}
        catch(IllegalStateException expected){checks++;}
        try{t.blueprint(RoomTemplate.Kind.OFFICE,0,0,true);throw new AssertionError("core overlap allowed");}
        catch(IllegalStateException expected){checks++;}
        LandPolicy.Quote left=LandPolicy.quote(t,LandPolicy.Side.LEFT,3);
        check(left.physicalCoins()==36,"price 3 columns");
        check(left.fromX()==-8&&left.toX()==-6,"left footprint");
        check(u.canExpand(t,0,50),"no other tower yet");
        LandPolicy.applyPaidClaim(t,left);
        check(t.minX==-8&&t.maxX==5,"left boundary changed");
        try{LandPolicy.applyPaidClaim(t,left);throw new AssertionError("stale quote accepted");}
        catch(IllegalStateException ok){checks++;}
        LandPolicy.Quote right=LandPolicy.quote(t,LandPolicy.Side.RIGHT,8);
        check(right.physicalCoins()==96,"8 column price");
        LandPolicy.applyPaidClaim(t,right);
        check(t.maxX==13,"right boundary changed");
        try{LandPolicy.quote(t,LandPolicy.Side.LEFT,21);throw new AssertionError("too many columns");}
        catch(IllegalArgumentException ok){checks++;}
        check(LandPolicy.quote(t,LandPolicy.Side.LEFT,20).addedColumns()==20,"slider supports twenty columns");
        Tower neighbor=u.create(UUID.randomUUID(),"Neighbor",new Pos(52,70,0),-64,1088);
        check(neighbor!=null,"neighbor created");
        // Towers have fixed global lobby height, and cannot overlap in X/Z.
        try{u.create(UUID.randomUUID(),"High Intruder",new Pos(5,125,1),-64,1088);
            throw new AssertionError("vertical offset allowed an intersecting tower");}
        catch(IllegalStateException expected){checks++;}
        // Different Z strips are legal as long as their rectangles keep a two-block gap.
        Tower northSouth=u.create(UUID.randomUUID(),"Parallel Neighbor",new Pos(0,70,Geometry.DEPTH+2),-64,1088);
        check(northSouth.core.z()==19,"aligned parallel X, separate Z strip");
        check(!u.canExpand(t,t.minX,62),"cannot expand into neighbor regardless of Y");
        check(!u.canExpand(t,t.minX,62),"cannot buy zone overlapping neighbor");
        System.out.println("PASS "+checks+" land-policy assertions.");
    }
}
