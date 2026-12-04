import java.nio.file.*;
import java.util.*;
/** Release-level guardrails for the server-only reception build and UI paths.
 * The full NeoForge classes still need to be compiled on Minecraft 26.3. */
public final class R753ReceptionAuditTest {
    static int n;
    static void ok(boolean b,String message){n++;if(!b)throw new AssertionError(message);}
    static String source(String name)throws Exception{return Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/"+name+".java"));}
    public static void main(String[] args)throws Exception{
        String layout=source("ReceptionLayout"),mod=source("SimBlockTowerMod"),service=source("ReceptionServices"),traffic=source("OfficeManagerTraffic");
        ok(!layout.contains("ReceptionPlan.barrel")&&!layout.contains("static void refill("),"no magic blueprint-barrel refill or old catalogue");
        ok(layout.contains("t.receptionStyle=3;")&&layout.contains("t.receptionBuilt=true"),"new tower registers versioned build style");
        ok(layout.contains("!found.isAir()||level.getBlockEntity(p)!=null||occupied(level,p)"),"never overwrite foreign blocks or entities");
        ok(layout.contains("Blocks.SPRUCE_PLANKS")&&layout.contains("Blocks.SPRUCE_FENCE_GATE"),"spruce walls and gate");
        ok(layout.contains("case REGISTER->SimBlockTowerMod.RECEPTION_BELL.get().defaultBlockState()"),"custom desk bell registered for the four reception fixtures");
        ok(layout.contains("static void builderStep(")&&layout.contains("GuidedWalk.step"),"Builder physically installs one fixture at a time");
        ok(mod.contains("PendingTrade")&&mod.contains("deliverTradingMenus(e.getServer())"),"deferred vanilla trades");
        ok(mod.contains("RECEPTION_REGISTER=BLOCKS.registerBlock"),"registration of custom workstation");
        ok(service.contains("if(!t.receptionCommissioned&&!ReceptionLayout.complete(level,t))return;")
           &&layout.contains("t.receptionCommissioned=true;"),
           "Cashier waits for initial installation, but remains staffed after commissioned fixtures need repair");
        ok(traffic.contains("takeCompletedExit")&&traffic.contains("takeReturnedKey"),"retired manager exits and physically returns key");
        for(String res:List.of("assets/simblocktower/blockstates/reception_register.json",
            "assets/simblocktower/models/block/reception_register.json",
            "assets/simblocktower/models/item/reception_register.json",
            "assets/simblocktower/items/reception_register.json"))
            ok(Files.isRegularFile(Path.of("src/main/resources/"+res)),"registered client asset "+res);
        System.out.println("PASS "+n+" R7.53 reception, retired blueprints, trading, builder & manager source guardrails");
    }
}
