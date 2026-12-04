import java.nio.file.*;
/** Source/API guard for Minecraft-only build paths (not full NeoForge compile).
 * The in-memory world suite validates movement; here we protect terrain core
 * placement, no overwrite and 26.3 profession API from accidental regression.
 */
public final class R754DeploySafetyAuditTest {
 static int count;
 static void ok(boolean b,String why){count++;if(!b)throw new AssertionError(why);}
 static String src(String c)throws Exception{return Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/"+c+".java"));}
 public static void main(String[] args)throws Exception {
  String ground=src("GroundWorks"),mod=src("SimBlockTowerMod"),trades=src("ReceptionTrades"),reg=src("ReceptionRegisterBlock"),layout=src("ReceptionLayout"),services=src("ReceptionServices");
  ok(ground.contains("relocatingCore==null&&free.equals(MinecraftWorldView.bp(tower.core).above())"),
     "unbuilt provisional core is removed, old world above-core inventories protected");
  ok(mod.contains("t.receptionStyle=3")&&mod.contains("level.setBlock(lobby,Blocks.CHEST.defaultBlockState()"),
     "new core stores treasury at existing Y0 without shifting floor coordinates");
  ok(mod.contains("ReceptionLayout.installOnNewTower(level,t)"),"new tower installs a durable fixture plan");
  ok(trades.contains("VillagerProfession.LIBRARIAN")&&trades.contains("setVillagerData"),
     "custom-offer merchants have an actual villager profession before trade screen opens");
  ok(reg.contains("noOcclusion()")&&reg.contains("getCollisionShape")&&reg.contains("Shapes.box"),
     "register is a small non-occluding collision shape");
  ok(layout.contains("next.getX()!=current.getX()")&&layout.contains("next.getZ()!=current.getZ()"),
     "Builder centers only perpendicular to current movement direction");
  ok(layout.contains("WALK_RETRY_STEPS")&&layout.contains("state.fixtureRetry.put(goal,state.step+WALK_RETRY_STEPS)"),
     "Builder may skip blocked work and retry without death");
  ok(services.contains("prepareExteriorLanding")&&services.contains("Blocks.SNOW"),
     "snowy-biome exterior landing allows walking without teleport");
  // R7.61: once commissioned, fixture damage is Maintenance's responsibility.
  // A damaged or temporarily incomplete reception must not prevent staffing.
  // But a brand-new reception still cannot staff Cashier before installation.
  ok(services.contains("if(!t.receptionCommissioned&&!ReceptionLayout.complete(level,t))return;")
       && layout.contains("t.receptionCommissioned=true;"),
     "Cashier waits for first completed reception, then survives later fixture damage");
  ok(!layout.contains("worker.teleportTo"),"Builder does not teleport to install a fixture");
  System.out.println("PASS "+count+" R7.54 deployment, merchant, anti-freeze, collision and snow-safe guards");
 }
}
