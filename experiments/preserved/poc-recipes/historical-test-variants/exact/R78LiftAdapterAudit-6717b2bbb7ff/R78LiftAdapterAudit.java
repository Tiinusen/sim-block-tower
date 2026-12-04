import java.nio.file.*;
public class R78LiftAdapterAudit {
    static int assertions;
    static void check(boolean x,String m){assertions++;if(!x)throw new AssertionError(m);}
    public static void main(String[] args)throws Exception{
        var java=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        check(java.contains("if(marker.kind.isElevator()){"),"right click must bypass wrong generic protected-menu");
        check(java.contains("LiftConstruction.hatch(tower,room,at)"),"lift batch cannot classify only its own exact hatch");
        check(java.contains("boolean linked=serving.contains("),"lift batch lacks connected vs terminal logic");
        check(java.contains("if(!openShaft){"),"terminal caps absent; physical bottom must be open");
        check(java.contains("cutouts.put(b,physical)"),"linked-shaft salvage missing");
        check(java.contains("purchaseComponent(player,tower,src.getLevel(),desired,coinsPerBlock,\"elevator construction\",cutouts)"),"hatches need same atomic purchase as building");
        check(java.contains("if(selectedShellFloor(src)!=0)"),"land server must reject non-lobby floors");
        check(java.contains("edge&&context.floor()==0"),"land option visible above lobby");
        check(java.contains("wanted.entrySet().removeIf(e->LiftConstruction.connectedHatch"),"shell rebuild must never close linked shaft");
        check(java.contains("if(room.status==Status.BLUEPRINT)room.status=Status.PARTIAL"),"new linked pair must pre-register before validation");
        check(!java.contains("player.teleportTo("),"legacy elevator teleport reintroduced");
        System.out.println("PASS "+assertions+" R7.8 Minecraft adapter source guards (not NeoForge compile)");
    }
}
