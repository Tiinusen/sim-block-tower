import java.nio.file.*;
import java.util.*;

public class R7AdapterSourceAudit {
    static void require(boolean b,String message){if(!b)throw new AssertionError(message);}
    public static void main(String[] ignored)throws Exception{
        String src=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        String view=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/MinecraftWorldView.java"));
        for(String needle:List.of("LIFT_PANEL=BLOCKS.registerSimpleBlock","STAIR_MARKER=BLOCKS.registerSimpleBlock",
            "ESCALATOR_MARKER=BLOCKS.registerSimpleBlock","ensureShaft(t,room)",
            "installLiftPanels(e.getServer())","shaft.request(player.getUUID()",
            "updatePhysicalCabins(e.getServer())","rideLift(c.getSource()",
            "showPhysicalDestinations(player,choice)","showTransitMenu(player,t,selectedTransit.get(player.getUUID()))",
            "TransitSystem.register(tower,", "sendOverlayMessage("))
            require(src.contains(needle),"Missing actual playable transport wireup: "+needle);
        require(!src.contains("displayClientMessage("),"26.3 uses sendOverlayMessage, not displayClientMessage");
        require(view.contains("SimBlockTowerMod.LIFT_PANEL.get()"),"Lift panel must validate as a rear wall");
        require(view.contains("SimBlockTowerMod.STAIR_MARKER.get()"),"Stair marker must map to transit material");
        String room=Files.readString(Path.of("src/main/resources/data/simblocktower/dialog/room_actions.json"));
        require(room.contains("simblocktower room claim"),"Room land must buy exact required columns");
        require(!room.contains("$(columns)"),"Room land must not ask user for arbitrary columns");
        for(String name:List.of("elevator_cabin","elevator_room_construction","stair_panel","escalator_panel")){
            String json=Files.readString(Path.of("src/main/resources/data/simblocktower/dialog/"+name+".json"));
            require(json.contains("multi_action")&&json.contains("run_command"),"Missing interactive dialog: "+name);
        }
        require(!src.contains("player.teleportTo("),"Elevator passenger must never teleport between floors");
        require(src.contains("player.getVehicle()!=cabin"),"Movement must require a real boarded cabin");
        require(src.contains("vehicle.setPos(shaft.anchorX+1.0"),"Lift car needs gradual real-world movement");
        System.out.println("PASS R7 physical elevator and transit source/API audits (not a full NeoForge compile)");
    }
}
