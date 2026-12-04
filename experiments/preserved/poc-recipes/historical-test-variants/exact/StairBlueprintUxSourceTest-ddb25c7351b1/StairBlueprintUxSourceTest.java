import java.nio.file.*;
import java.util.*;
/** Source/dialog contract until real NeoForge PlayerInteractEvent can run. */
public final class StairBlueprintUxSourceTest{
 public static void main(String[] args)throws Exception{
  String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
  if(!mod.contains("transitOrderReady(tower,(ServerLevel)player.level(),floor,x)"))
      throw new AssertionError("stair GUI still requires full Shell registration");
  if(!mod.contains("ConstructionOrders.plannedShell(t,worldView(level,t))"))
      throw new AssertionError("stair blueprint ignores purchased/unfinished source deck");
  if(!mod.contains("Stair Blueprint: floor not yet commissioned"))
      throw new AssertionError("unavailable stair interaction has no feedback");
  if(!mod.contains("Stair/Escalator Blueprint must be within a tower you own"))
      throw new AssertionError("stair right click can silently disappear when tower lookup fails");
  var dir=Path.of("src/main/resources/data/simblocktower/dialog");
  for(String prefix:List.of("stair","escalator"))
   for(String up:List.of("build","built","none"))
    for(String down:List.of("build","built","none")){
     if(!up.equals("build")&&!down.equals("build"))continue;
     String id=prefix+"_r74_"+up+"_"+down+".json";
     if(!Files.exists(dir.resolve(id)))throw new AssertionError("missing actual GUI dialog: "+id);
     if(!Files.readString(dir.resolve(id)).contains("minecraft:multi_action"))
         throw new AssertionError("stair GUI isn't a vanilla action dialog: "+id);
    }
  System.out.println("PASS Stair Blueprint purchase readiness, explicit right-click feedback, and 10 action dialogs");
 }
}
