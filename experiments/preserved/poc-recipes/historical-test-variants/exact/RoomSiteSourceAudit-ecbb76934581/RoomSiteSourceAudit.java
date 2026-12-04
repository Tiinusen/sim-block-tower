import java.nio.file.*;
public class RoomSiteSourceAudit {
 public static void main(String[] args)throws Exception {
  String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
  String view=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/MinecraftWorldView.java"));
  String debris=Files.readString(Path.of("src/main/resources/data/simblocktower/dialog/room_debris.json"));
  String protect=Files.readString(Path.of("src/main/resources/data/simblocktower/dialog/room_protected.json"));
  if(!mod.contains("inspectRoomDebris")||!mod.contains("room_debris")||!mod.contains("Clear Debris before building"))throw new AssertionError("Debris UI / preflight absent");
  if(!mod.contains("ShellSystem.correctCell(tower,at,found)"))throw new AssertionError("Shared valid shell skipped");
  if(!mod.contains("materialPhase?view.previewMaterialState(expected,p):view.previewState(expected,p)"))throw new AssertionError("material ghost absent");
  if(!view.contains("previewMaterialState"))throw new AssertionError("material state helper absent");
  if(!debris.contains("\"Clear Debris\"") || !protect.contains("minecraft:notice"))throw new AssertionError("Wrong dialog setup");
  System.out.println("PASS R7.2 room debris / ghost / component source contract");
 }
}
