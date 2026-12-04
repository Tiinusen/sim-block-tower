import java.nio.file.*;
/** Source adapter safety until the actual NeoForge 26.3 compiler is available. */
public final class R770SourceContractTest {
 static int checks;
 static void ok(boolean yes,String msg){checks++;if(!yes)throw new AssertionError(msg);}
 public static void main(String[] args)throws Exception{
  String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
  String crew=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/ConstructionCrew.java"));
  String planner=Files.readString(Path.of("src/main/java/com/simblocktower/core/ConstructionWorkPlanner.java"));
  ok(mod.contains("tabletShellFace(t,ctx.floor(),pos(ctx.marker()),operation,view)"),"shell payment verifies original tablet geometry");
  String policy=Files.readString(Path.of("src/main/java/com/simblocktower/core/ConstructionOfferPolicy.java"));
  ok(mod.contains("ConstructionOfferPolicy.available("),"tablet must use a shared decision engine");
  ok(policy.contains("ShellPlacement.tabletSide(")&&policy.contains("ShellPlacement.tabletFacade("),"separate corner side/facade offers");
  ok(policy.contains("wallMissing(tower,floor,side")&&policy.contains("wallMissing(tower,floor,facade"),
    "no repeat paid side/glass despite walkway changes");
  ok(policy.contains("&&!side.side()"),"side boundary never offers overlapping transit menu at Z14");
  ok(policy.contains("ShellPlacement.enclosed("),"four actual or previously PAID side/facade walls required for floor/roof");
  ok(mod.contains("return physicalCoins(player)>=liftBatchWalletQuote(player,t,marker,offset)"),"build extension menu bound to player's inventory");
  ok(mod.contains("&&physicalCoins(player)>=500"),"cabin purchase hidden without cash");
  ok(crew.contains("int destination=liftStagingFloor(level,tower,job,cell)"),"lift workers use reachable scaffold when possible");
  ok(crew.contains("hasVerticalLanding(t,below)"),"cannot route to unsupported unserved F1");
  ok(crew.contains("finalClosuresOnly(job)")&&planner.contains("ELEVATOR_DOOR,DOOR->5"),"door sealing deferred");
  ok(Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/TabletSelectionHighlighter.java")).contains("for(int x=left;x<=right;x++)"),"room selection includes both X endpoints");
  ok(!mod.contains("&&Math.addExact(physicalCoins(player),tower.money.balance())>=500"),"treasury cannot bypass cash-only menu condition");
  System.out.println("PASS "+checks+" R7.70 core/tablet/elevator source safety contracts");
 }
}
