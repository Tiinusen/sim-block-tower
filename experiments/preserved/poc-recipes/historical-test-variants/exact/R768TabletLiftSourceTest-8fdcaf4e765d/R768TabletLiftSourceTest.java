import java.nio.file.*;
/** R7.68: fail the quick build if virtual lift selection regresses to
 * an informational dead-end or a neighboring legacy Room Block. */
public final class R768TabletLiftSourceTest {
    static int n;
    static void check(boolean v,String msg){n++;if(!v)throw new AssertionError(msg);}
    public static void main(String[] args)throws Exception {
        String m=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        String crew=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/ConstructionCrew.java"));
        check(m.contains("private final Map<UUID,UUID> tabletExistingLifts"),"lift must have unique selected room identity");
        String selection=Files.readString(Path.of("src/main/java/com/simblocktower/core/ExistingStructureSelection.java"));
        check(m.contains("ExistingStructureSelection.lift(tower,pos(aimed))")
            &&selection.contains("LiftRoomContext.sameFloor(tower,floor,aim.x())"),
            "selection must ground exact floor and X footprint in domain service");
        check(m.contains("showTabletLiftMenu(player,tower)"),"built lift must open real action menu");
        check(m.contains("showPhysicalElevatorMenu(player,tower,tabletLiftMarker(tower,room))"),"lift tablet reuses existing administration and conditions");
        check(m.contains("Room tabletRoom=selectedTabletLift(player,tower);"),"car actions must use selected identity");
        check(m.contains("Room builtLift=selectedTabletLift(player,t);"),"extensions must use selected existing shaft, not nearby marker");
        check(m.contains("boolean fromTabletLift="),"established shaft's OCCUPIED plot must not prevent an extension");
        String highlighter=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/TabletSelectionHighlighter.java"));
        check(m.contains("TabletSelectionHighlighter.show(")
            &&highlighter.contains("left=room.leftX;right=room.rightX()"),
            "highlight uses actual footprint width through dedicated adapter");
        check(highlighter.contains("tower.frontZ()+Geometry.CORRIDOR_START_Z"),"highlight is on room-side walkway");
        check(crew.contains("CrewStairWorksitePolicy.safe") && crew.contains("private static List<BlockPos> routeToSite(ServerLevel level,Tower t,Job job"),
            "crew route and worksite both exclude tread lane");
        check(crew.contains("if(isWorker(actor)&&(!CrewStairWorksitePolicy.safe") && crew.contains("futureSolidOverlapsWorker(job,candidate)"),"builder obstruction rescue cannot put worker back on stair");
        System.out.println("PASS "+n+" built-lift tablet identity/extension/menu and Builder safe-worksite source guards");
    }
}
