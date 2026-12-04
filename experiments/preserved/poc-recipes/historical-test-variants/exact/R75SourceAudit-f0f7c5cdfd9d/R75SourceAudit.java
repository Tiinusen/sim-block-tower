import java.nio.file.*;
import java.util.*;
/** The MC bridge must match the core models. Does not simulate NeoForge API. */
public class R75SourceAudit {
 public static void main(String[] args)throws Exception{
  String adapter=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
  String shell=Files.readString(Path.of("src/main/java/com/simblocktower/core/ShellPlacement.java"));
  for(String part:List.of("ShellMarkerPlacement.snap(t,at,worldView(level,t))",
      "onShellAirPlacement(PlayerInteractEvent.RightClickItem e)",
      "ShellMarkerPlacement.snap(t,new Pos(x,look.getY(),z),worldView(level,t))",
      "showContextShell(player,t,(ServerLevel)player.level())",
      "ShellPlacement.section(t,context.floor(),context.marker().getX(),view)",
      "showDialog(player,finishedShellPiece(t,ceiling,view)",
      "StairwayBlueprint.plan(tower,lower,x)",
      "Staircase built – walk to the next floor"))
    if(!adapter.contains(part))throw new AssertionError("Missing R7.5 adapter: "+part);
  if(!shell.contains("public static Selection section"))throw new AssertionError("Missing wall-section detection");
  for(String old:List.of("player.teleportTo(arrival.getX()+.5,arrival.getY(),arrival.getZ()+.5)",
       "showDialog(player,\"stair_panel\")"))
    if(adapter.contains(old))throw new AssertionError("Old teleport controls still connected");
  System.out.println("PASS R7.5 shell air placement and straight stair adapter audits");
 }
}
