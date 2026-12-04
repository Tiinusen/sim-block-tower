import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Source contract for Minecraft 26.3 Brigadier's checked player accessor.
 * This is NOT a substitute for building against the actual Java 25 loader. */
public final class R749CommandExceptionApiTest {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private static String method(String source,String name){
        int start=source.indexOf("private int "+name+"(");
        if(start<0)start=source.indexOf("    int "+name+"(");
        check(start>=0,"missing command handler "+name);
        int open=source.indexOf('{',start),nest=0;
        for(int i=open;i<source.length();i++){
            char c=source.charAt(i);
            if(c=='{')nest++;
            if(c=='}'&&--nest==0)return source.substring(start,i+1);
        }
        throw new AssertionError("unclosed handler "+name);
    }
    public static void main(String[] args)throws Exception {
        String file="src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java";
        String src=Files.readString(Path.of(file),StandardCharsets.UTF_8);
        String maintenance=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/MaintenanceDeskService.java"),StandardCharsets.UTF_8);
        String[] handlers={"maintenanceFund","maintenanceTake","receptionMaterials",
            "receptionRooms","receptionDesk"};
        for(String handler:handlers){
            String body=method(src,handler);
            check(body.contains("requireTower("),handler+" must check membership first");
            if(handler.startsWith("maintenance")){
                check(body.contains("MaintenanceDeskService."),handler+" must delegate to maintenance owner");
                check(maintenance.contains("SimBlockTowerMod.getPlayerForTowerAction(source)"),
                    "maintenance donor must use checked-safe player accessor");
            }else check(body.contains("getPlayerForTowerAction("),handler+" must use checked-safe player accessor");
            check(!body.contains("getPlayerOrException("),handler+" uses checked Brigadier accessor without throws");
        }
        check(src.contains("static ServerPlayer getPlayerForTowerAction(CommandSourceStack source)"),
            "the safe source-to-player helper is absent");
        int helper=src.indexOf("static ServerPlayer getPlayerForTowerAction(CommandSourceStack source)");
        int end=src.indexOf("/** Player-success",helper);
        check(helper>=0&&end>helper,"cannot isolate safe accessor");
        String body=src.substring(helper,end);
        check(body.contains("source.getPlayer()")&&body.contains("if(player==null)throw new IllegalStateException"),
            "helper must reject console calls using the non-throwing accessor");
        check(!body.contains("source.getPlayerOrException()"),"helper still throws Brigadier's checked exception");
        check(src.contains("@FunctionalInterface interface Run {int run()throws Exception;}"),
            "command dispatch must keep checked exception handling for existing actions");
        System.out.println("PASS five active R7.49 reception/maintenance command exception paths + safe console rejection");
    }
}
