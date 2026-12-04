import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.TowerWorld.*;
import java.nio.file.*;
import java.util.*;
/** Both adjoining real rooms keep exactly their own X selection footprint;
 * particle heights may NEVER depend on an individual column's obstruction. */
public final class R779SelectionHighlightContractTest {
    private static int n;
    static void ok(boolean condition,String msg){n++;if(!condition)throw new AssertionError(msg);}
    public static void main(String[] args)throws Exception{
        Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Adjacent",new Pos(0,64,8),10000,16);
        t.centeredCore=true;t.minX=-12;t.maxX=12;
        Room left=new Room(UUID.randomUUID(),Kind.HOTEL_SINGLE,-5,0);
        Room right=new Room(UUID.randomUUID(),Kind.HOTEL_SINGLE,left.rightX()+1,0);
        left.everActive=true;right.everActive=true;left.status=Status.ACTIVE;right.status=Status.ACTIVE;
        t.rooms.put(left.id,left);t.rooms.put(right.id,right);
        for(int x=left.leftX;x<=left.rightX();x++)ok(ExistingStructureSelection.room(t,
            new Pos(x,t.core.y()+1,t.frontZ()+Geometry.CORRIDOR_START_Z))==left,"left room exact selection at "+x);
        for(int x=right.leftX;x<=right.rightX();x++)ok(ExistingStructureSelection.room(t,
            new Pos(x,t.core.y()+1,t.frontZ()+Geometry.CORRIDOR_START_Z))==right,"right room exact selection at "+x);
        ok(ExistingStructureSelection.room(t,new Pos(left.leftX-1,65,t.frontZ()+14))==null,
            "one tile before left room unselected");
        ok(ExistingStructureSelection.room(t,new Pos(right.rightX()+1,65,t.frontZ()+14))==null,
            "one tile after right room unselected");
        String src=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/TabletSelectionHighlighter.java"));
        ok(src.contains("for(int x=left;x<=right;x++)"),"both inclusive edge columns must be emitted");
        ok(src.contains("double height=y+(elevated?2.15:.13)"),"one shared particle Y over room span");
        ok(src.contains("x+.22+sample*.28"),"edge samples stay within X column");
        ok(src.contains("clearSpan(level,left,right,y,corridorB)"),"entire span may shift to alternate corridor row");
        ok(src.contains("level.sendParticles(player,ParticleTypes.SNOWFLAKE,false,false"),
            "viewer-only snow visualization retained");
        System.out.println("PASS "+n+" adjacent room selection and uniform column-highlighting contracts");
    }
}
