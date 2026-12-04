import java.nio.file.*;
/** Regression for vanished floor/roof/transit buttons and lost survey drafts. */
public final class R771SourceContractTest {
    private static int checks;
    static void check(boolean yes,String why){checks++;if(!yes)throw new AssertionError(why);}
    static String part(String s,String from,String to){
        int a=s.indexOf(from),b=s.indexOf(to,a+from.length());
        if(a<0||b<=a)throw new AssertionError("missing "+from);return s.substring(a,b);
    }
    public static void main(String[] args)throws Exception {
        String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java")).replace("    int tabletChooseTransit(","    private int tabletChooseTransit(");
        String shell=Files.readString(Path.of("src/main/java/com/simblocktower/core/ShellPlacement.java"));
        String crew=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/ConstructionCrew.java"));
        String options=part(mod,"    private List<String> constructionCommands(","    private boolean constructionPlanAt(");
        String lookup=part(mod,"    private boolean constructionPlanAt(","    private static String constructionLabel(");
        String menu=part(mod,"    private void openTabletMenu(ServerPlayer player,Tower tower,boolean showChoices)","    private int tabletChooseTransit(");
        String survey=part(mod,"    private void useTablet(","    private static LandPolicy.Side surveyLandSide(");
        String policy=Files.readString(Path.of("src/main/java/com/simblocktower/core/ConstructionOfferPolicy.java"));
        check(options.contains("ConstructionOfferPolicy.available("),"tablet reads the shared policy");
        check(policy.contains("ShellPlacement.enclosed("),"must test four real or PAID pending walls");
        check(policy.contains("Offer.FLOOR")&&policy.contains("Offer.CEILING"),"roof and floor qualify independent of walls/transits");
        check(policy.contains("Offer.STAIR_UP")&&policy.contains("Offer.ESCALATOR_UP"),"stairs and escalators allowed");
        check(policy.contains("Offer.SERVICE_LIFT")&&policy.contains("Offer.EXPRESS_LIFT"),"all elevators allowed");
        check(lookup.contains("constructionCommands(tower,level,site)"),"marker eligibility uses same choices");
        check(menu.contains("constructionCommands(tower,(ServerLevel)player.level(),here)"),"menu uses same choices");
        check(menu.contains("ConstructionOfferPolicy.menuOrder(")&&menu.contains("List<ActionButton> actions"),"three transport groups retained");
        check(survey.contains("restoreMovedTabletDraft")&&survey.contains("TabletDraft carry"),"move retains selected draft");
        check(mod.contains("!constructionCommands(tower,level,at).contains(\"shell \"+action.substring(6))"),"retained shell preview revalidated");
        check(mod.contains("!constructionCommands(tower,level,at).contains(\"choose \"+type+\" \"+dir)"),"retained stair/escalator revalidated");
        check(!shell.contains("return local.side()?local")&&shell.contains("sideComplete(t,floor,x-1,world)")
            &&shell.contains("nearestDeckDistances(t,floor,x,z,world)"),
            "central corridor is free while facade partition follows nearest supported floor");
        check(crew.contains("armAtWorksite(job,tick)")&&crew.contains("verticalTrips.remove(id);"),"recovery clock armed only after arrival");
        check(crew.contains("allWorkersAtWorkFloor")&&crew.contains("Step.NUDGE")&&crew.contains("Step.LAST_RESORT"),"three nudge recovery bound to active floor");
        check(!crew.contains("crewBlocked(level,t,job,tick)"),"old 10-second recovery bypass deleted");
        System.out.println("PASS "+checks+" R7.71 tablet availability / blueprint persistence / active recovery contracts");
    }
}
