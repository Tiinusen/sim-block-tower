import java.nio.file.*;
import java.util.*;

/** R7.19 guards the two REAL compile errors from the R7.18 Windows NeoForge log.
 * This uses the actual adapter sources, but is explicitly NOT a NeoForge compile.
 */
public final class R719NeoForgeCompileErrorsTest {
    static int assertions;
    static void ok(boolean condition,String reason){
        assertions++;
        if(!condition)throw new AssertionError(reason);
    }
    static String section(String source,String start,String end){
        int i=source.indexOf(start);
        int j=source.indexOf(end,i+start.length());
        ok(i>=0&&j>i,"Source section exists: "+start);
        return source.substring(i,j);
    }
    /** Compile-time smoke check: these exact types are required by the repair API. */
    static void consumesExactMapType(Map<Integer,String> wanted,
                                     LinkedHashMap<String,Integer> salvage){
        if(!salvage.isEmpty())throw new AssertionError("Unexpected salvage");
    }
    /** Compile-time smoke check: local flag is distinct from this object's field. */
    private final Set<Integer> disabledStops=new HashSet<>(Set.of(2));
    boolean safeCell(int station){
        boolean shaft=true;
        return shaft && this.disabledStops.contains(station);
    }
    public static void main(String[] args)throws Exception {
        String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        String runtime=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java"));
        String repair=section(mod,"private int repairLiftStation(","private int repairLiftButton(");
        ok(mod.contains("LinkedHashMap<BlockPos,BlockState> salvage)"),
            "The purchaseComponent salvage overload requires LinkedHashMap<BlockPos,BlockState>");
        ok(repair.contains("LinkedHashMap<Pos,Material> missing=new LinkedHashMap<>()"),
            "The physical repair blueprint must retain the Pos->Material mapping");
        ok(repair.contains("\"physical elevator fixed-station repair\",new LinkedHashMap<>()"),
            "Pass a real LinkedHashMap as salvage (Windows compile error 1)");
        ok(!repair.contains("\"physical elevator fixed-station repair\",Map.of()"),
            "Map.of() is not a valid LinkedHashMap argument to purchaseComponent");
        String protection=section(runtime,"public boolean protects(BlockPos p)","public boolean ready()");
        ok(protection.contains("boolean shaft="),"Presence of local shaft collision flag");
        ok(protection.contains("this.shaft.disabledStops.contains(station)"),
            "Refer to shaft object, not boolean shaft (Windows compile error 2)");
        ok(!protection.contains("\n                shaft.disabledStops.contains(station),approaching,"),
            "Do not dereference the local boolean as a Shaft object");
        consumesExactMapType(Map.of(1,"wall"),new LinkedHashMap<>());
        ok(new R719NeoForgeCompileErrorsTest().safeCell(2),"Field is referenced explicitly under shadowing");
        ok(!new R719NeoForgeCompileErrorsTest().safeCell(3),"Non-disabled floor remains untouched");
        System.out.println("PASS "+assertions+" R7.19 Windows NeoForge error regressions (source-level only)");
    }
}
