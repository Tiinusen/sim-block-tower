import java.nio.file.*;
import java.util.*;

/** Detects accidental regression of ergonomic menu actions and auto-removal. */
public final class UXSourceAuditTest {
    static void check(boolean yes,String reason){if(!yes)throw new AssertionError(reason);}
    public static void main(String[] a)throws Exception{
        Path root=Path.of("src/main/resources/data/simblocktower/dialog");
        String shell=Files.readString(root.resolve("shell_r73_side_edge_build.json"));
        String room=Files.readString(root.resolve("room_actions.json"));
        for(String x:List.of("Buy Wall","Buy Land"))check(shell.contains(x),"shell missing "+x);
        for(String x:List.of("Buy Floor","Buy Ceiling","Buy Wall")){
          boolean available=false;
          try(var files=Files.list(root)){ for(Path file:files.filter(v->v.getFileName().toString().startsWith("shell_r73_")).toList())
            if(Files.readString(file).contains(x))available=true; }
          check(available,"no conditional shell action for "+x);
        }
        for(String x:List.of("Buy Floor","Buy Ceiling","Buy Backwall","Buy Left Wall","Buy Right Wall","Buy Glass","Buy Interior","Buy required land","Build All"))check(room.contains(x),"room missing "+x);
        for(String button:List.of("Inspect","Clear obstructions","Cancel / return","Manage X land","Adopt manual shell","Tower balance")){
            check(!room.contains(button),"room debug bloat "+button);check(!shell.contains(button),"shell debug bloat "+button);
        }
        check(shell.contains("$(columns)"),"shell land must still offer column selector");
        check(!shell.contains("Build All"),"shell context menu must not show generic build-all");
        check(room.contains("simblocktower room claim")&&!room.contains("$(columns)"),
              "room land must buy only missing columns, without slider");
        String adapter=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        check(!adapter.contains("showDialog(p,\"room_actions\");return;"),"place automatically opens menu");
        check(adapter.contains("refreshMarker(level,t,marker);\n            }finally{worldMutation=false;}"),"auto removes constructed marker");
        System.out.println("PASS R6 one-screen UX source audits (not a NeoForge build)");
    }
}
