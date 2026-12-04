import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.TowerWorld.*;
import java.nio.file.*;
import java.util.*;

/** Regression for R7.16: permitted manual roof and server-owned hall fixture.
 * Source checks are NOT a substitute for Java25/NeoForge type compilation.
 */
public final class R716HallSignAndMaintenanceTest {
    static int assertions;
    static void ok(boolean yes,String message){assertions++;if(!yes)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception {
        Universe u=new Universe();
        Tower t=u.create(UUID.randomUUID(),"Fixture QA",new Pos(0,80,0),-64,1024);
        t.minX=-32;t.maxX=32;
        Room room=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,7,1);
        room.status=Status.ACTIVE;room.everActive=true;t.rooms.put(room.id,room);
        Pos button=LiftHallLayout.callButton(t,room);
        Pos sign=LiftHallLayout.statusSign(t,room);
        ok(sign.y()==button.y()+1&&sign.z()==button.z()&&sign.x()==button.x(),
            "status board must be mounted one block above call button");
        ok(button.y()==t.core.y()+Geometry.FLOOR_PITCH+2,"physical button must occupy Y2");
        ok(sign.y()==t.core.y()+Geometry.FLOOR_PITCH+3,"physical sign must occupy Y3");
        ok(RoomTemplate.layout(room.kind,room.leftX,t.core.y(),room.floor)
            .get(new Pos(sign.x(),sign.y(),sign.z()-1-t.frontZ()))==Material.WALL,
            "wall sign needs a solid backing wall on the purchased lift floor");
        for(int floor=-3;floor<=5;floor++) {
            String formatted=LiftDisplayText.cabinLabel('A',floor);
            ok(formatted.equals(floor<0?"AB"+Math.abs(floor):floor==0?"AL":"A"+floor),
                "floor label follows lobby=L, first basement=B1 convention");
        }
        ok(LiftDisplayText.cabinLabel('B',2).equals("B2"),"letters identify cars, not floors");
        ok(LiftDisplayText.hallTitle(0).equals("Lobby"),"local lobby title");
        ok(LiftDisplayText.hallTitle(-1).equals("Floor B1"),"local basement title");
        ok(LiftDisplayText.hallTitle(15).equals("Floor 15"),"local express title");
        ok(LiftDisplayText.recognizedTitle("SimTower",15),"legacy waxed title migration");
        ok(LiftDisplayText.recognizedTitle("Floor 15",15)&&!LiftDisplayText.recognizedTitle("Floor 14",15),"recognize only correct local title");
        ok(LiftDisplayText.hallLines(15,Map.of('A',0,'B',15),true,false,2).get(0).equals("Floor 15"),"hall title describes hall, not car");
        ok(LiftDisplayText.hallLines(false,true,0,"STANDBY",0).get(1).equals("NO CABIN"),
            "empty shaft must not pretend a car is installed");
        ok(LiftDisplayText.hallLines(true,false,1,"MOVING",4).get(3).equals("STOP OFF"),
            "disabled stop must win over moving-car mode");
        ok(LiftDisplayText.hallLines(true,true,1,"MOVING",4).get(3).equals("Queue 4"),
            "show actual waiting count");
        int x=room.leftX+1,z=t.frontZ()+GridLiftCabin.TRAVEL_Z+GridLiftCabin.DEPTH+1;
        int base=t.core.y();int floor=1;
        for(int dy=0;dy<=GridLiftCabin.ROOF_DY;dy++){
            ok(LiftMaintenanceGeometry.editableDockCell(x,base+floor*Geometry.FLOOR_PITCH+dy,z,
                room.leftX,t.frontZ(),base,floor,true,false,false),
                "disabled, empty dock permits Y0-Y4 including manual roof");
            ok(!LiftMaintenanceGeometry.editableDockCell(x,base+floor*Geometry.FLOOR_PITCH+dy,z,
                room.leftX,t.frontZ(),base,floor,false,false,false),
                "active floor may never be manually altered");
            ok(!LiftMaintenanceGeometry.editableDockCell(x,base+floor*Geometry.FLOOR_PITCH+dy,z,
                room.leftX,t.frontZ(),base,floor,true,true,false),
                "do not release dock while car is approaching or present");
            ok(!LiftMaintenanceGeometry.editableDockCell(x,base+floor*Geometry.FLOOR_PITCH+dy,z,
                room.leftX,t.frontZ(),base,floor,true,false,true),
                "do not release dock while final-stop shutdown is pending");
        }
        for(int zBack=t.frontZ()+GridLiftCabin.TRAVEL_Z;
            zBack<t.frontZ()+GridLiftCabin.TRAVEL_Z+GridLiftCabin.DEPTH;zBack++)
            ok(!LiftMaintenanceGeometry.editableDockCell(x,base+floor*Geometry.FLOOR_PITCH+4,zBack,
                room.leftX,t.frontZ(),base,floor,true,false,false),
                "rear vertical travel lanes are never manually editable");
        ok(!LiftMaintenanceGeometry.editableDockCell(room.leftX,base+5,z,
            room.leftX,t.frontZ(),base,floor,true,false,false),
            "side wall must not be editable from dock allowance");
        ok(!LiftMaintenanceGeometry.editableDockCell(x,base+10,z,
            room.leftX,t.frontZ(),base,floor,true,false,false),
            "station XZ footprint cannot alter an adjacent floor");
        String runtime=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/PhysicalLiftRuntime.java"));
        ok(runtime.contains("LiftMaintenanceGeometry.editableDockCell("),
            "real Minecraft block protection must use tested spatial policy");
        String mod=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        String view=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/MinecraftWorldView.java"));
        ok(mod.contains("updateLiftHallSign(level,tower,room,shaft,"),
            "server periodically updates installed hall sign");
        ok(mod.contains("if(at.isAir())")&&mod.contains("LiftDisplayText.recognizedTitle(title,room.floor)"),
            "only empty sites or a recognized sign can receive status text");
        ok(mod.contains("boolean changed=created||!sign.isWaxed();"),
            "recognized sign must be re-waxed before treating it as a legal fixture");
        ok(view.contains("sign.isWaxed()")&&view.contains("LiftHallLayout.statusSign(tower,room).equals(p)"),
            "only waxed, registered hall signs may be treated as legal FREE fixtures");
        ok(mod.contains("(expected==Material.FREE && found==Material.AIR)"),
            "builder must recognize a known signed fixture in its FREE corridor");
        ok(mod.contains("private boolean protectsPhysicalShaftCell(BlockPos block)"),
            "all commissioned shafts remain protected even with zero cars");
        ok(mod.contains("if(shaft.cars.isEmpty()&&shaft.disabledStops.contains(floor)"),
            "only a zero-car disabled dock permits manual cabin placement");
        ok(mod.contains("if(protectsPhysicalShaftCell(b))")
            &&mod.contains("if(protectsPhysicalShaftCell(e.getPos()))"),
            "placement AND breaking use the same reserved-shaft guard");
        ok(mod.contains("(required==Material.FREE && found==Material.AIR)"),
            "room debris inspection must recognize a known signed fixture");
        System.out.println("PASS "+assertions+" R7.16 maintenance dock, Y4 handmade roof and live status sign");
    }
}
