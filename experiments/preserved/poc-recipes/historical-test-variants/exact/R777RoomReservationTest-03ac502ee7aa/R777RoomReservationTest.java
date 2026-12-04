import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;

/** Rapid purchases cannot reserve the same X columns twice while a paid
 * room is still unbuilt; both tablets must honor the same ownership state. */
public final class R777RoomReservationTest {
    private static int checks;
    private static void ok(boolean valid,String reason){ checks++;if(!valid)throw new AssertionError(reason); }
    public static void main(String[] args) {
        Universe u=new Universe();Tower t=u.create(UUID.randomUUID(),"Reservation",new Pos(0,64,8),-64,2048);
        t.centeredCore=true;
        PlacementSearch.Plan first=PlacementSearch.inspect(u,t,Kind.OFFICE,0,9,1);
        ok(first.possible(),"first room can be projected");
        Room room=PlacementSearch.reserve(u,t,first);
        ok(!room.everActive,"reserved room still unfinished");
        ok(!RoomSurveyEligibility.available(t,0,9),"left room edge owned while unfinished");
        ok(!RoomSurveyEligibility.available(t,0,room.rightX()),"right room edge owned while unfinished");
        ok(RoomSurveyEligibility.available(t,0,room.rightX()+1),"adjacent X free");
        ok(PlacementSearch.inspect(u,t,Kind.HOTEL_SINGLE,0,room.rightX()-1,1).verdict()
            ==PlacementSearch.Verdict.OCCUPIED,"different kind cannot overlap a paid, unfinished room");
        ok(PlacementSearch.inspect(u,t,Kind.OFFICE,0,9,1).verdict()
            ==PlacementSearch.Verdict.OCCUPIED,"same kind cannot be purchased twice");
        boolean blocked=false;
        try{PlacementSearch.reserve(u,t,first);}catch(IllegalStateException correct){blocked=true;}
        ok(blocked,"a stale quote cannot bypass reservation at purchase");
        room.status=Status.ACTIVE;room.everActive=true;
        ok(RoomSurveyEligibility.available(t,0,9),"an existing finished room may be selected instead of rejected");
        ok(PlacementSearch.inspect(u,t,Kind.OFFICE,0,9,1).verdict()
            ==PlacementSearch.Verdict.OCCUPIED,"completed room still owns X span");
        System.out.println("PASS "+checks+" paid-room reservation, overlapping types and stale quotes");
    }
}
