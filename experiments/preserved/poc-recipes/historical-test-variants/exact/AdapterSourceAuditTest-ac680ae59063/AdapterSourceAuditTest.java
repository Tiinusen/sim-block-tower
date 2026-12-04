import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

/** Narrow, dependency-free source preflight; complements (never replaces) Gradle/NeoForge compilation. */
public final class AdapterSourceAuditTest {
    public static void main(String[] args) throws Exception {
        Path mod = Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java");
        String source = Files.readString(mod);
        if (!Pattern.compile("\\b(?:static\\s+)?long\\s+physicalCoins\\s*\\(").matcher(source).find()) {
            throw new AssertionError("Expected physicalCoins() to return long");
        }
        Pattern narrowing = Pattern.compile(
            "\\b(?:int|Integer)\\s+\\w+\\s*=\\s*(?:physicalCoins|PhysicalCoins\\.(?:playerTotal|total|stackValue))\\s*\\("
        );
        if (narrowing.matcher(source).find()) {
            throw new AssertionError("Narrowing long coin value into int in Minecraft adapter. Use long.");
        }
        for(String expected : new String[]{"SHELL_BLOCK=BLOCKS.registerSimpleBlock", "SHELL_ITEM=ITEMS.registerSimpleBlockItem",
                "ShellSystem.build(t,floor,batch[0],batch[1],worldView(level,t),simulation.simDay(),false)",
                "showContextShell(player,t,(ServerLevel)player.level())", "showDialog(c.getSource().getPlayerOrException(),\"land_actions\")",
                "RoomMarkerPlacement.snap(t,request,taken)", "ShellSystem.repairRange(t,room.floor,room.leftX,room.rightX()",
                "selectedRoomMarker.put(p.getUUID(),snapped)"}){
            if(!source.contains(expected)) throw new AssertionError("Shell UI source preflight missing: "+expected);
        }
        if(source.contains("new ItemStack(COIN_1000.get(),5)"))
            throw new AssertionError("New treasury would duplicate physical startup money independently of the starting ledger");
        int begin=source.indexOf("    private void previews(MinecraftServer server){");
        int end=source.indexOf("    private void cleanup(MinecraftServer server){",begin);
        if(begin<0||end<begin)throw new AssertionError("Missing server preview method");
        String preview=source.substring(begin,end);
        if(preview.contains("for(Room r:t.rooms.values())")||!preview.contains("for(Tower.Marker marker:t.roomMarkers.values())"))
            throw new AssertionError("A persisted invalid room must not resurrect projections after tool removal");
        if(!source.contains("fundTreasuryFromChest(t,level,quote)")||!source.contains("PhysicalCoins.adjust(chest,first,chest.getContainerSize(),-missing)"))
            throw new AssertionError("Paid shell repair must have verified physical treasury funding");
        if(source.contains("\"chest deposit\""))
            throw new AssertionError("Chest right-click must not silently swallow physical money");
        System.out.println("PASS Minecraft adapter coin/shell/land/projection source preflight (not full NeoForge compilation).");
    }
}
