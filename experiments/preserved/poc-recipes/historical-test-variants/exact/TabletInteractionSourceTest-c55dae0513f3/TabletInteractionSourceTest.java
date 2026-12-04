import java.nio.file.*;
/** R7.65 guardrail: a menu may stage a blueprint but never spend money.
 * Existing core behavior tests cover actual CoinTender and ConstructionOrders. */
public final class TabletInteractionSourceTest {
    static int n;
    static void ok(boolean b,String msg){n++;if(!b)throw new AssertionError(msg);}
    static String between(String s,String from,String next){
        int a=s.indexOf(from),b=s.indexOf(next,a+1);
        if(a<0||b<=a)throw new AssertionError("Missing method: "+from);return s.substring(a,b);
    }
    public static void main(String[] args)throws Exception {
        String s=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java")).replace("    int tabletShell(","    private int tabletShell(")
            .replace("    int tabletTransit(","    private int tabletTransit(")
            .replace("    int tabletRoomKind(","    private int tabletRoomKind(")
            .replace("    int tabletLandMenu(","    private int tabletLandMenu(");
        String shell=between(s,"    private int tabletShell(","    private int tabletTransit(");
        String transit=between(s,"    private int tabletTransit(","    private int tabletLandMenu(");
        String menu=between(s,"    private void openTabletMenu(","    private void tabletRoomGroups(");
        String room=between(s,"    private int tabletRoomKind(","    private int tabletRoomMenu(");
        String payment=between(s,"    private boolean payTabletDraft(","    private boolean payAimedTabletDraft(");
        ok(shell.contains("stageTablet(")&&!shell.contains("buyContextShell("),"shell menu only stages");
        ok(transit.contains("stageTablet(")&&!transit.contains("buildTransit("),"transit menu only stages");
        ok(room.contains("stageTablet(")&&!room.contains("roomAction("),"room choice only stages");
        ok(!menu.contains("roomAction(")&&!menu.contains("purchaseComponent("),"context menu is read-only");
        ok(payment.contains("PhysicalCoins.unitValue")&&payment.contains("tabletPaymentActive.add"),"money required and payment scoped");
        ok(payment.contains("roomAction(source,\"claim\")")&&payment.contains("roomAction(source,\"auto\")"),"room has two-step claim/build");
        ok(payment.contains("ModSounds.BLUEPRINT_DEPLOYED")&&payment.contains("tabletLastPaymentTick"),"one click, one sound");
        ok(s.contains("TABLET_SURVEY.get().defaultBlockState()")&&s.contains("clearTabletPreview"),"render+remove virtual marker");
        ok(s.contains("tabletLandSlider(")&&s.contains("NumberRangeInput.RangeInfo(1f,maxColumns")
            &&s.contains("shell wall")&&s.contains("LandPolicy.MAX_COLUMNS_PER_PURCHASE"),
            "Lobby land has a 1..20 slider and a simultaneous wall projection choice");
        // Default land projection is 20 columns, not the older 8-column value.
        String choose=between(s,"    private void useTablet(","    private static LandPolicy.Side surveyLandSide(");
        String slider=between(s,"    private void tabletLandSlider(","    /** One contextual construction menu");
        ok(choose.contains("for(int columns=LandPolicy.MAX_COLUMNS_PER_PURCHASE;columns>=1;columns--)"),
            "new boundary surveys start at the maximum legal land width");
        ok(slider.contains("int initial=maxColumns;")
            &&slider.contains("Optional.of((float)initial)"),
            "land slider defaults to the maximum currently available width");
        String preview=between(s,"    private void projectTabletLand(","    private void previewSharedTabletInstruments(");
        ok(preview.contains("BlockPos snow=floor.above()")
            &&preview.contains("realAbove.is(Blocks.SNOW)")
            &&preview.contains("Blocks.AIR.defaultBlockState()"),
            "client-only masking of natural snow layers above land ghost");
        ok(preview.contains("restore?realAbove:")
            &&!preview.contains("level.setBlock(")
            &&!preview.contains("level.destroyBlock("),
            "snow masking restores current server state and never changes the world");
        String stage=between(s,"    private void stageTablet(","    private TabletSelection selectedTablet(");
        ok(stage.contains("level.getServer().getPlayerList().getPlayers()")
            &&stage.contains("projectTabletLand(viewer,t,level,previous,true)"),
            "switching width/plan also restores teammates' transient snow and floor");
        ok(s.contains("tabletExistingRooms")&&s.contains("tabletExistingTransits")
            &&s.contains("highlightBuiltTabletSelection")
            &&Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/TabletSelectionHighlighter.java")).contains("ParticleTypes.SNOWFLAKE,false,false"),
            "Existing rooms/transports use corridor particles and no construction marker");
                String block=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/TabletSurveyBlock.java"));
        ok(block.contains("Shapes.empty()")&&block.contains("noCollision"),"survey marker never obstructs a player");
        // Regression for R7.66 Windows compile failure.  ServerPlayer in
        // NeoForge 26.3 has no getServer(): use its ServerLevel instead.
        ok(!s.contains("player.getServer()"),"No invalid ServerPlayer.getServer() API call");
        ok(s.contains("tabletSurfaceCell(player,clicked)")
            &&s.contains("return block.above()"),"Roof click selects air above the deck");
        String crew=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/ConstructionCrew.java"));
        ok(crew.contains("workerOnTransport(existing)")
            &&crew.contains("verticalTrips.remove(existing)"),"Stalled vertical work requeues without interrupting a real stair/lift ride");
        System.out.println("PASS "+n+" tablet transaction, compilation, roof and input guards");
    }
}
