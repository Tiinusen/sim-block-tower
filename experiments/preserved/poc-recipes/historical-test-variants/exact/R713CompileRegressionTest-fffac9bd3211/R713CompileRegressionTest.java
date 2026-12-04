import java.nio.file.*;
/** Guard against the two errors caught by a real NeoForge javac build in R7.12. */
public final class R713CompileRegressionTest {
    static void ok(boolean result,String message){if(!result)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception {
        String source=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        int start=source.indexOf("private int buildLiftBatch(");
        int end=source.indexOf("/** Every commissioned elevator",start);
        ok(start>=0&&end>start,"lift batch source exists");
        String batch=source.substring(start,end);
        ok(batch.contains("boolean isPhysicalLift=marker.kind==Kind.ELEVATOR_PHYSICAL;"),
            "lift type boolean has unique name");
        ok(batch.contains("boolean supportedLift=isPhysicalLift&&"),
            "support check uses renamed boolean");
        ok(!batch.contains("boolean physical="),
            "the outer 'physical' boolean must not shadow a BlockState local");
        ok(batch.contains("BlockState physical=src.getLevel().getBlockState(b);"),
            "physical block-state access still uses the real block");
        ok(batch.contains("previousPilot.shutdown(src.getLevel().getServer());"),
            "runtime shuts down through the available ServerLevel's MinecraftServer");
        ok(!batch.contains("player.getServer()"),
            "ServerPlayer.getServer() was rejected by actual NeoForge compile");
        System.out.println("PASS R7.13 NeoForge adapter compilation regressions");
    }
}
