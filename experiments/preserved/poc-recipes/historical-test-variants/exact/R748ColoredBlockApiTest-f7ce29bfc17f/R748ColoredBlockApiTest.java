import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Catch 26.3 colored-block API regressions before a Windows NeoForge build.
 * The full Mod class still must be compiled with the real Java25 mod loader. */
public final class R748ColoredBlockApiTest {
    private static void check(boolean valid,String message){if(!valid)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception {
        String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"),StandardCharsets.UTF_8);
        String classifier=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/RoomFunctionAudit.java"),StandardCharsets.UTF_8);
        String fakeBlocks=Files.readString(Path.of("tests/fleet-world-stubs/net/minecraft/world/level/block/Blocks.java"),StandardCharsets.UTF_8);
        for(String invalid:new String[]{"Blocks.RED_BED", "Blocks.WHITE_BED", "Blocks.BLUE_BED", "Blocks.LIGHT_BLUE_STAINED_GLASS"}) {
            check(!mod.contains(invalid),"Outdated Minecraft 26.3 colored block in mod: "+invalid);
            check(!classifier.contains(invalid),"Outdated Minecraft 26.3 colored block in room classifier: "+invalid);
        }
        check(mod.contains("Blocks.STAINED_GLASS.pick(DyeColor.LIGHT_BLUE).asItem()"),"Reception glass must use 26.3 color collection");
        check(mod.contains("Blocks.BED.pick(DyeColor.RED).asItem()"),"Reception bed must use 26.3 color collection");
        check(classifier.contains("block.getBlock() instanceof BedBlock"),"Room minimum should accept any dyed bed");
        check(fakeBlocks.contains("ColorCollection<Block> BED") && fakeBlocks.contains("ColorCollection<Block> STAINED_GLASS")
            && !fakeBlocks.contains("RED_BED=new"),"Physical-world test stubs still expose forbidden legacy block constants");
        System.out.println("PASS Minecraft 26.3 colored block references and restrictive API stubs");
    }
}
