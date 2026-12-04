import java.util.*;
import com.simblocktower.core.RoomCatalogue;
import com.simblocktower.core.RoomTemplate.Kind;

/** Data-driven catalogue contract, with IDs stable for existing GUI commands. */
public final class RoomCatalogueTest {
    static int tests;
    static void ok(boolean yes,String reason){
        tests++;if(!yes)throw new AssertionError(reason);
    }
    public static void main(String[] args){
        Set<Kind> seen=EnumSet.noneOf(Kind.class);
        Set<String> keys=new HashSet<>();
        for(RoomCatalogue.Category category:RoomCatalogue.categories()){
            ok(keys.add(category.id()),"duplicate category ID");
            ok(!category.title().isBlank(),"category has display title");
            ok(!category.kinds().isEmpty(),"category must not be empty");
            ok(RoomCatalogue.kinds(category.id()).equals(category.kinds()),"registry lookup");
            for(Kind kind:category.kinds()){
                ok(seen.add(kind),"room appears twice: "+kind);
                ok(RoomCatalogue.belongsTo(category.id(),kind),"reverse lookup");
                ok(!RoomCatalogue.title(kind).isBlank(),"room has title");
                ok(kind.availableToBuild(),"registered room is buildable");
            }
        }
        ok(keys.equals(Set.of("commercial","residential","hotel","leisure","services")),
            "stable UI categories");
        ok(RoomCatalogue.kinds("unknown").isEmpty(),"unknown category is safe");
        ok(!seen.contains(Kind.ELEVATOR_EXPRESS)&&!seen.contains(Kind.LOBBY),
            "lift/lobby managed by construction, not room design");
        System.out.println("PASS "+tests+" data-driven room catalog invariants");
    }
}
