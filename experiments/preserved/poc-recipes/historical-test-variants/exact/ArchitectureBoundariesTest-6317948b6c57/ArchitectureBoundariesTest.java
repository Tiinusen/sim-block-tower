import java.nio.file.*;
import java.util.*;

/** Durable architectural invariants instead of grepping implementation code.
 * The line budget is a temporary ratchet for the old integration class;
 * it must decrease as each responsibility moves into a tested service. */
public final class ArchitectureBoundariesTest {
    private static int tests=0;
    private static void ok(boolean yes,String what){
        tests++;if(!yes)throw new AssertionError(what);
    }
    public static void main(String[] args)throws Exception{
        Path core=Path.of("src/main/java/com/simblocktower/core");
        try(var files=Files.list(core)){
            for(Path file:files.filter(p->p.toString().endsWith(".java")).toList()){
                String text=Files.readString(file);
                ok(!text.contains("import net.minecraft.")&&!text.contains("import net.neoforged."),
                    "domain class imports Minecraft: "+file);
            }
        }
        String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        int lines=mod.split("\\R",-1).length;
        ok(lines<=5670,"The 5670-line integration budget was exceeded ("+lines+"). Extract a service instead.");
        ok(Files.isRegularFile(core.resolve("ConstructionOfferPolicy.java")),
            "Tablet choices belong to a core service");
        ok(Files.isRegularFile(core.resolve("RoomCatalogue.java")),
            "Room types belong to a data catalogue");
        ok(Files.isRegularFile(core.resolve("ExistingStructureSelection.java")),
            "Read-only finished room/stair/lift selections belong in core");
        ok(Files.isRegularFile(core.resolve("MarkerSitePolicy.java")),
            "Marker occupancy rules belong in a reusable pure domain policy");
        ok(Files.isRegularFile(Path.of("src/main/java/com/simblocktower/minecraft/TabletDialogView.java")),
            "Native Minecraft dialogue rendering belongs in a separate UI adapter");
        ok(Files.isRegularFile(Path.of("src/main/java/com/simblocktower/minecraft/MarkerSiteGuard.java")),
            "The physical Shell marker's Minecraft-world guard must exist");
        Path adapters=Path.of("src/main/java/com/simblocktower/minecraft");
        for(String service:List.of("TowerCommandRegistrar.java","OfficeLeasingService.java",
                "MaintenanceDeskService.java","RoomScanService.java","LiftStationInspection.java")){
            ok(Files.isRegularFile(adapters.resolve(service)),
                "Refactored owner missing: "+service);
            int serviceLines=Files.readString(adapters.resolve(service)).split("\\R").length;
            ok(serviceLines<400,"Newly extracted service too large: "+service+" "+serviceLines);
        }
        for(String name:List.of("test-focus.sh","test-focus.bat")){
            ok(Files.isRegularFile(Path.of("scripts",name)),
                "Focused tests required for rapid development: "+name);
        }
        System.out.println("PASS "+tests+" architecture boundaries, no Minecraft in core, integration line budget "+lines+"/5670");
    }
}
