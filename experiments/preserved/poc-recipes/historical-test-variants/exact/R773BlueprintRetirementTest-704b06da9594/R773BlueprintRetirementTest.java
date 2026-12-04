import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.Tower;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/** Invariants of the tablet-only alpha workflow. This is a pure-core and
 * source/resource test; the Minecraft 26.3 client still needs playtesting. */
public final class R773BlueprintRetirementTest {
    static int count;
    static void ok(boolean c,String message){count++;if(!c)throw new AssertionError(message);}
    public static void main(String[] args) throws Exception {
        Tower t=new Tower(UUID.randomUUID(),UUID.randomUUID(),"Retirement",new Pos(7,72,8),5000,50);
        var fixtures=ReceptionPlan.fixtures(t);
        ok(fixtures.stream().noneMatch(c->c.kind().name().contains("BLUEPRINT")),"no upper blueprint barrel fixtures");
        for(int dx=-1;dx<=1;dx++)for(int dz:new int[]{-2,2}){
            Pos at=t.core.plus(dx,3,dz);
            ok(fixtures.stream().filter(c->c.pos().equals(at)).count()==1,"old tray cell unique");
            ok(fixtures.stream().anyMatch(c->c.pos().equals(at)&&c.kind()==ReceptionPlan.Cell.OAK_WALL),"old tray is structural wall");
        }
        ok(fixtures.stream().filter(c->c.kind()==ReceptionPlan.Cell.AVAILABLE_KEYS).count()==1,"available keys barrel preserved");
        ok(fixtures.stream().filter(c->c.kind()==ReceptionPlan.Cell.RETURNED_KEYS).count()==1,"returned keys barrel preserved");
        ok(fixtures.stream().filter(c->c.kind()==ReceptionPlan.Cell.REGISTER).count()==4,"desk bells preserved");
        ok(fixtures.stream().noneMatch(c->c.pos().equals(ReceptionPlan.treasury(t))),"treasury protected");
        String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        String layout=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/ReceptionLayout.java"));
        ok(mod.contains("ROOM_DESIGN_TABLET=ITEMS.registerSimpleItem"),"Room Design Tablet remains registered");
        ok(mod.contains("CONSTRUCTION_TABLET=ITEMS.registerSimpleItem"),"Construction Tablet remains registered");
        ok(mod.contains("virtualRoomMarkers")&&mod.contains("ConstructionOrders.enqueue"),"tablet and paid order pipeline retained");
        ok(!mod.contains("ROOM_ITEMS=")&&!mod.contains("ROOM_BLOCKS=")&&!mod.contains("ROOM_TOKEN="),"physical room-block items not registered");
        ok(!Files.exists(Path.of("src/main/java/com/simblocktower/minecraft/RoomAnchorBlock.java")),"old anchor class retired");
        ok(!mod.contains("refillRoomCatalogue(")&&!layout.contains("static void refill("),"automatic old stock removed");
        ok(!layout.contains("ReceptionPlan.barrel"),"reception no tier barrel inventory");
        ok(mod.contains("RECEPTION_BELL=BLOCKS.registerBlock")&&mod.contains("ManualLeasing.enable(t)"),"bell and leasing retained");
        ok(mod.contains("t.receptionBuilt?0:DesignCatalogue.TREASURY_FIRST"),"legacy treasury denomination offsets unchanged");
        var assets=Path.of("src/main/resources");
        try(Stream<Path> paths=Files.walk(assets)){
            ok(paths.filter(Files::isRegularFile).noneMatch(p->p.getFileName().toString().contains("_room_block")),
                "no orphaned per-room models, items, blocks, textures or loot tables");
        }
        System.out.println("PASS "+count+" retired upper barrels / removed Room Blocks / preserved tablets and money checks");
    }
}
