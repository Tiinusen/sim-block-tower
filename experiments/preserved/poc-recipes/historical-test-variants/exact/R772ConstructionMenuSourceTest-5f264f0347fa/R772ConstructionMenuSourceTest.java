import java.nio.file.*;
/** Guard the actual UI selection glue, not only the pure ShellPlacement helper. */
public final class R772ConstructionMenuSourceTest {
 static int assertions=0;
 static void ok(boolean result,String why){assertions++;if(!result)throw new AssertionError(why);}
 static String method(String s,String begin,String end){
   int a=s.indexOf(begin),b=s.indexOf(end,a+1);
   if(a<0||b<=a)throw new AssertionError("Missing source method "+begin);
   return s.substring(a,b);
 }
 public static void main(String[] args)throws Exception {
  String s=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
  String commands=method(s,"    private List<String> constructionCommands(","    private boolean constructionPlanAt(");
  ok(commands.contains("ConstructionOfferPolicy.available("),
      "tablet consumes shared typed construction decision rather than reimplementing it");
  String policy=Files.readString(Path.of("src/main/java/com/simblocktower/core/ConstructionOfferPolicy.java"));
  ok(policy.contains("ShellPlacement.tabletSide(")&&policy.contains("Offer.WALL"),
      "policy controls interior wall choices");
  ok(policy.contains("ShellPlacement.enclosed(")&&policy.contains("Offer.CEILING")
      &&policy.contains("Offer.FLOOR"),"policy controls enclosed roof/deck choices");
  ok(policy.contains("facadeHasEnds(")&&policy.contains("Offer.GLASS"),
      "policy validates both-end glass geometry");
  String menu=method(s,"    private void openTabletMenu(ServerPlayer player,Tower tower,boolean showChoices)",
      "    private void runConstructionChoice(");
  ok(menu.contains("available.stream()")&&menu.contains("tabletLandSlider(player,tower,max,"),
      "lobby land selector accepts the same shell alternatives");
  String slider=method(s,"    private void tabletLandSlider(ServerPlayer player,Tower tower,int maxColumns,List<String> alternatives)",
      "    /** One contextual construction menu");
  ok(slider.contains("for(String alternative:alternatives)")
      &&slider.contains("constructionLabel(alternative)"),
      "glass, wall, floor and roof survive when land slider is available");
  ok(slider.contains("new NumberRangeInput.RangeInfo(1f,maxColumns")
      &&slider.contains("Project land"),"lobby range slider is preserved");
  String receptionBat=Files.readString(Path.of("scripts/test-reception-world.bat"));
  ok(receptionBat.lastIndexOf("ExpressShaftConstructionWorldTest")
       <receptionBat.lastIndexOf("exit /b %errorlevel%"),
       "Windows world runner executes Express and does not exit prematurely");
  String expressBat=Files.readString(Path.of("scripts/test-express15.bat"));
  ok(expressBat.contains("FullExpressBuildWorldTest.java")
       &&expressBat.contains("com.simblocktower.minecraft.FullExpressBuildWorldTest"),
       "Windows has the full 2595-cell Express stress runner too");
  System.out.println("PASS "+assertions+" Construction Tablet UI, Windows Express runner assertions");
 }
}
