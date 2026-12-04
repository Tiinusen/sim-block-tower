import java.nio.file.*;
import java.util.*;
/** Source-level guards for R7.4 (not NeoForge API/type compilation). */
public class R73BasementAdapterAudit {
  public static void main(String[] args)throws Exception {
    String src=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
    for(String token:List.of("StairwayBlueprint.plan(tower,lower,x)",
      "naturalStairFill(previous)","level.getBlockEntity(at)!=null",
      "level.isInWorldBounds(at)","BlockStateProperties.HORIZONTAL_FACING",
      "balance.restore(player.getInventory())",
      "showTransitMenu(player,t,selectedTransit.get(player.getUUID()))")){
      if(!src.contains(token))throw new AssertionError("Missing physical-stair safety: "+token);
    }
    if(!src.contains("boolean natural=basement&&naturalStairFill(previous)"))
      throw new AssertionError("Natural excavation must be restricted to basement connections");
    if(src.contains("useTransit(c.getSource()")||src.contains("player.teleportTo(arrival.getX()+.5"))
      throw new AssertionError("Stair travel cannot use teleports");
    for(String action:List.of("stair_r74_build_build.json","stair_r74_built_build.json",
        "stair_r74_build_built.json","shell_r73_side_edge_build.json")) {
      String content=Files.readString(Path.of("src/main/resources/data/simblocktower/dialog",action));
      if(!content.contains("minecraft:multi_action")||content.contains("Go up")||content.contains("Go down"))
        throw new AssertionError("Stair controls must only offer construction: "+action);
    }
    System.out.println("PASS R7.4 physical stair / basement / no-teleport source checks");
  }
}
