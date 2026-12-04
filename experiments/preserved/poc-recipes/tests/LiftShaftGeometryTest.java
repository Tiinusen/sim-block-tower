import java.util.*;
import com.simblocktower.core.*;

/** Fixed walls must never enter a moving 4x2 footprint. */
public final class LiftShaftGeometryTest {
    private static int n;
    private static void check(boolean ok,String msg){n++;if(!ok)throw new AssertionError(msg);}
    public static void main(String[] args) {
        var e=LiftShaftGeometry.envelope();
        check(e.movingFloor().size()==8,"2 x 4 cabin floor has eight cells");
        check(e.movingRoof().size()==8,"cabin roof must be 2 x 4");
        check(LiftShaftGeometry.CABIN_HEIGHT==5,"pilot cabin must have Y0-Y4");
        check(e.movingFloor().stream().allMatch(c->c.y()==0),"deck is at local Y0");
        check(e.movingRoof().stream().allMatch(c->c.y()==4),"roof is at local Y4");
        check(e.rearGlass().stream().allMatch(c->c.y()>=1&&c.y()<=3),"three standing-height levels behind the cabin");
        check(e.rearGlass().size()==12,"one and only one rear glass face");
        check(e.frontDoors().size()==12,"front door face");
        check(e.leftStone().size()==6&&e.rightStone().size()==6,"two solid stone sides");
        check(e.movingFloor().stream().allMatch(c->c.x()>=0&&c.x()<4&&c.z()>=0&&c.z()<2),"platform footprint");
        check(e.rearGlass().stream().allMatch(c->c.z()==2),"glass ONLY opposite doors");
        check(e.frontDoors().stream().allMatch(c->c.z()==-1),"doors ONLY opposite glass");
        check(e.leftStone().stream().allMatch(c->c.x()==-1),"left wall outside platform");
        check(e.rightStone().stream().allMatch(c->c.x()==4),"right wall outside platform");
        check(Collections.disjoint(e.movingFloor(),e.leftStone()),"fixed stone intersects moving floor");
        check(Collections.disjoint(e.movingRoof(),e.rightStone()),"fixed stone intersects moving roof");
        check(LiftShaftGeometry.intermediateOpening().size()==8,"opening MUST fit whole cabin, not old 2x2 hatch");
        check(LiftShaftGeometry.terminalCap(true).isEmpty(),"intermediate cap must be absent");
        check(LiftShaftGeometry.terminalCap(false).size()==8,"stop cap must have exactly eight cells");
        check(BlockStepLift.movingCells().size()==16,"only cabin floor+roof move");
        System.out.println("PASS "+n+" static shaft + moving cabin geometry checks");
    }
}
