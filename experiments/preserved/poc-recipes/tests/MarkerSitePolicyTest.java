import com.simblocktower.core.MarkerSitePolicy;
import com.simblocktower.core.Geometry.Pos;
import java.util.*;

/** Regression for the R7.74 Windows NeoForge failure and physical marker
 * placement: an already placed block is allowed to stay at its source,
 * while a relocated destination must be vacant. */
public final class MarkerSitePolicyTest {
    private static int checks;
    private static void ok(boolean result,String message){checks++;if(!result)throw new AssertionError(message);}
    public static void main(String[] args){
        Pos original=new Pos(5,66,4),away=new Pos(6,66,4),occupied=new Pos(7,66,4);
        Set<Pos> occupiedCells=new HashSet<>(List.of(original,occupied));
        var vacant=(MarkerSitePolicy.Vacancy<Pos>)p->!occupiedCells.contains(p);
        ok(MarkerSitePolicy.mayUse(original,original,vacant),"original source is already filled by our marker");
        ok(MarkerSitePolicy.mayUse(original,away,vacant),"snapped marker can move into open block");
        ok(!MarkerSitePolicy.mayUse(original,occupied,vacant),"snapped marker cannot replace a player block");
        ok(!MarkerSitePolicy.mayUse(original,new Pos(9,66,9),p->false),"unloaded or guarded cells are forbidden");
        ok(MarkerSitePolicy.mayUse(original,away,p->true),"clear world permits safe relocation");
        System.out.println("PASS "+checks+" physical Shell-marker occupancy semantics");
    }
}
