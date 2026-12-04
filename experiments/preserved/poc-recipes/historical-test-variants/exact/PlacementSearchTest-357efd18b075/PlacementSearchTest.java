import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;
public final class PlacementSearchTest {
    private static int assertions;
    private static void yes(boolean b,String explanation){assertions++;if(!b)throw new AssertionError(explanation);}
    public static void main(String[] args)throws Exception{
        Universe u=new Universe();Tower t=u.create(UUID.randomUUID(),"Test",new Pos(0,70,0),-64,1088);
        var p=PlacementSearch.inspect(u,t,Kind.OFFICE,0,12,1);
        yes(p.verdict()==PlacementSearch.Verdict.LAND_REQUIRED,"lobby extension must be possible without a purchase");
        yes(p.extraColumns()==15&&p.landCoins()==180,"physical coin quote");
        yes(t.minX==-5&&t.maxX==5,"pure search cannot claim land");
        var upper=PlacementSearch.inspect(u,t,Kind.OFFICE,1,12,1);
        yes(upper.verdict()==PlacementSearch.Verdict.NO_SUPPORT,"upper floor outside support must be blocked");
        Room r=PlacementSearch.reserve(u,t,p);
        yes(r.leftX==12,"reserve outside bought area without altering its bounds");
        yes(PlacementSearch.inspect(u,t,Kind.OFFICE,0,12,1).verdict()==PlacementSearch.Verdict.OCCUPIED,
            "an unpaid or unfinished room reservation blocks overlapping purchases");
        // Both unfinished and commissioned rooms own their registered X span.
        r.status=Status.ACTIVE;
        yes(PlacementSearch.inspect(u,t,Kind.OFFICE,0,12,1).verdict()==PlacementSearch.Verdict.OCCUPIED,
            "active room reserves its X span");
        r.status=Status.INVALID;
        yes(PlacementSearch.inspect(u,t,Kind.OFFICE,0,12,1).verdict()==PlacementSearch.Verdict.OCCUPIED,
            "invalid but still registered room cannot be overwritten by an unrelated job");
        t.rooms.remove(r.id);
        yes(PlacementSearch.inspect(u,t,Kind.OFFICE,0,12,1).verdict()==PlacementSearch.Verdict.LAND_REQUIRED,
            "removing the room reservation reopens the previously reserved X range");
        t.rooms.put(r.id,r);
                Tower other=u.create(UUID.randomUUID(),"Other",new Pos(50,70,0),-64,1088);
        yes(other!=null,"another tower created");
        yes(PlacementSearch.inspect(u,t,Kind.RESTAURANT,0,24,1).verdict()==PlacementSearch.Verdict.OTHER_TOWER,"cannot plan into another claim");
        var q=LandPolicy.quoteForRoom(t,12,20);
        yes(q.addedColumns()==15 && q.physicalCoins()==180,"one-time room claim quote");
        yes(t.maxX==5,"quote never buys land");
        var markerPos=new Pos(6,71,t.frontZ()+7);
        t.roomMarkers.put(markerPos,new Tower.Marker(markerPos,Kind.OFFICE,r.id));
        var temporary=java.nio.file.Files.createTempFile("sbt-r4-marker", ".dat");
        BinaryStore.save(temporary,u);
        var restored=BinaryStore.load(temporary);
        Tower copy=restored.towers.get(t.id);
        yes(copy.centeredCore && copy.roomMarkers.size()==1,"marker and geometry persist");
        yes(copy.rooms.get(r.id)!=null && copy.roomMarkers.get(markerPos).roomId.equals(r.id),"marker reservation remains linked");
        java.nio.file.Files.deleteIfExists(temporary);
        java.nio.file.Files.deleteIfExists(temporary.resolveSibling(temporary.getFileName()+".bak"));
        System.out.println("PASS "+assertions+" search/expansion checks");
    }
}
