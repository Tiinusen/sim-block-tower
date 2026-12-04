import java.nio.file.*;
/** Regression for the live Minecraft wiring (not a replacement for NeoForge compilation). */
public class R76SourceAudit {
  public static void main(String[] args)throws Exception{
    String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
    String shell=Files.readString(Path.of("src/main/java/com/simblocktower/core/ShellPlacement.java"));
    for(String required:new String[]{
      "wanted=ShellPlacement.wallWithFooting(t,ctx.floor(),sel)",
      "var wall=ShellPlacement.wallWithFooting(t,context.floor(),sel)",
      "Map<Pos,Material> projected=ShellPlacement.wallWithFooting(t,floor,sel)",
      "purchaseComponent(player,t,src.getLevel(),wanted,2,\"shell \"+operation)",
      "if(!built){"})
      if(!mod.contains(required))throw new AssertionError("Missing R7.6 implementation: "+required);
    if(!shell.contains("if(at.y()==base+1)") || !shell.contains("Material.FLOOR"))
      throw new AssertionError("Wall foundation geometry missing");
    System.out.println("PASS R7.6 live adapter wall-footing source contract");
  }
}
