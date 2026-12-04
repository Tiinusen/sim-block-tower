import java.nio.file.*;
import java.nio.charset.StandardCharsets;
public final class R747DemoSourceAuditTest {
 static void ok(boolean valid,String detail){if(!valid)throw new AssertionError(detail);}
 static String file(String name)throws Exception{return Files.readString(Path.of(name),StandardCharsets.UTF_8);}
 public static void main(String[] args)throws Exception{
  String mod=file("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java");
  String registrar=file("src/main/java/com/simblocktower/minecraft/TowerCommandRegistrar.java");
  String receptionist=file("src/main/java/com/simblocktower/minecraft/ReceptionServices.java");
  String classifier=file("src/main/java/com/simblocktower/minecraft/RoomFunctionAudit.java");
  String maintenance=file("src/main/java/com/simblocktower/minecraft/MaintenanceCrew.java");
  String traffic=file("src/main/java/com/simblocktower/minecraft/TowerVisitorTraffic.java");
  ok(registrar.contains("Commands.literal(\"simblocktower-reception\")"),"missing physical reception command");
  ok(mod.contains("requireReceptionCounter(player,t)"),"materials must be bought at real receptionist");
  ok(mod.contains("consumePhysicalCoins(player,t,total)"),"material sale must debit the new 1,000-Coin tender without creating small denominations");
  ok(mod.contains("ReceptionServices.ensure(visitorLevel,t)"),"missing in-world receptionist");
  ok(mod.contains("RoomFunctionAudit.inspect(level,tower,room)"),"readiness must inspect live room");
  ok(receptionist.contains("npc.setPersistenceRequired()")&&receptionist.contains("npc.addTag(tag)"),"resident receptionist identity not durable");
  ok(receptionist.contains("!level.getBlockState(p).isAir()"),"counter would overwrite user furniture");
  ok(classifier.contains("Builder")||classifier.contains("r.status!=Status.ACTIVE"),"room equipment must never certify unfinished structure");
  ok(classifier.contains("reachableRegisters"),"cashier sides not checked");
  ok(maintenance.contains("readback=view.read(work.at())")&&maintenance.contains("s.funds=Math.addExact(s.funds,work.coins())"),"maintenance must verify after writing and refund");
  ok(maintenance.contains("now-s.deferredAt>=1200"),"blocked jobs would be permanently forgotten");
  ok(traffic.contains("roomApproach(level,t,a.blockPosition(),here.floor())"),"visitors cannot leave physical room interior");
  ok(traffic.contains("if(entry.isEmpty())")&&traffic.contains("Room has no physically walkable corridor access"),
      "sealed rooms must remain controlled rather than teleport visitors");
  String en=file("src/main/resources/assets/simblocktower/lang/en_us.json");
  ok(en.contains("Room Design Tablet")&&en.contains("Construction Tablet")&&en.contains("Debug Tool"),"tablet and debug names missing");
  System.out.println("PASS 14 R7.47 demo source/reception/safety checks (not a NeoForge compile)");
 }
}
