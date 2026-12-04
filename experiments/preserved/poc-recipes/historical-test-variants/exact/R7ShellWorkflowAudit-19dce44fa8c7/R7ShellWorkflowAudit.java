import java.nio.file.*;
import java.util.*;

/** Source regression for R7.1 shell menu and build/clear transaction wiring.
 * This never claims to replace actual NeoForge compilation or an in-game test.
 */
public final class R7ShellWorkflowAudit {
    private static int checks;
    private static void check(boolean yes,String reason){checks++;if(!yes)throw new AssertionError(reason);}
    public static void main(String[] args)throws Exception{
        var root=Path.of("src/main/resources/data/simblocktower/dialog");
        String shell=Files.readString(root.resolve("shell_r73_side_edge_build.json"));
        String adapter=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        check(shell.contains("Buy Wall"),"context menu must show single wall");
        check(shell.contains("Buy Land"),"edge-wall menu must support land expansion");
        check(!shell.contains("Build All"),"old bulk action must not appear in context menu");
        check(!shell.contains("Buy Ceiling"),"unrelated ceiling must not appear for a wall");
        check(adapter.contains("ShellPlacement.locate"),"shell must resolve nearest face from block position");
        check(adapter.contains("showContextShell(player,t,(ServerLevel)player.level())"),"right click must open context menu");
        check(adapter.contains("private int buyContextShell"),"conditional shell builder missing");
        check(adapter.contains("private int destroyContextWall"),"local partition demolish handler missing");
        check(adapter.contains("recycleStoneBricks(player,salvage.size())"),"recycling disappeared");
        check(adapter.contains("selectedShellBlock.put(player.getUUID(),clicked)"),"physically selected shell tool lost");
        check(adapter.contains("previewSelectedShell(player,t,level,view)"),"preview must target selected face");
        System.out.println("PASS "+checks+" R7.1 shell workflow source safeguards (not a NeoForge build)");
    }
}
