import com.simblocktower.core.*;
import com.simblocktower.core.Geometry.Pos;
import com.simblocktower.core.RoomTemplate.Kind;
import com.simblocktower.core.TowerWorld.*;
import java.util.*;
import java.nio.file.*;
public class LiftHallLayoutTest {
    static int checks;
    static void check(boolean x,String name){checks++;if(!x)throw new AssertionError(name);}
    public static void main(String[] args)throws Exception {
        Universe u=new Universe();Tower t=u.create(UUID.randomUUID(),"Hall",new Pos(0,75,0),-64,2048);
        int front=t.frontZ();
        for(Kind type:List.of(Kind.ELEVATOR_STANDARD,Kind.ELEVATOR_SERVICE,Kind.ELEVATOR_EXPRESS)){
            Room r=new Room(UUID.randomUUID(),type,t.minX,0);
            Pos button=LiftHallLayout.callButton(t,r);
            Pos wall=LiftHallLayout.backingWall(t,r);
            check(button.z()==front+Geometry.CORRIDOR_START_Z,"button must be in corridor");
            check(wall.z()==front+Geometry.CORRIDOR_START_Z-1,"backing must be wall, not facade");
            check(button.z()!=front+Geometry.REAR_WALL_Z,"button touches rear glass");
            check(button.x()==r.leftX,"legacy button must stay on left backing wall");
            check(button.y()==t.core.y()+2,"incorrect call height");
            check(com.simblocktower.core.RoomTemplate.layout(type,r.leftX,t.core.y(),0)
                .get(new Pos(wall.x(),wall.y(),wall.z()-front))==
                com.simblocktower.core.RoomTemplate.Material.WALL,
                "hall button backing is not actually a wall in elevator blueprint");
        }
        Room physical=new Room(UUID.randomUUID(),Kind.ELEVATOR_PHYSICAL,t.minX,0);
        Pos closer=LiftHallLayout.callButton(t,physical);
        check(closer.x()==physical.leftX+1,"physical call button should be one block closer to the doors");
        Pos sign=LiftHallLayout.statusSign(t,physical);
        check(sign.x()==closer.x()&&sign.z()==closer.z()&&sign.y()==closer.y()+1,
            "hall status board must be directly above its call button");
        check(RoomTemplate.layout(Kind.ELEVATOR_PHYSICAL,physical.leftX,t.core.y(),0)
            .get(new Pos(closer.x(),closer.y(),closer.z()-1-front))==RoomTemplate.Material.WALL,
            "closer button requires a real backing wall");
        ElevatorSystem.Shaft old=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,0,10,1);
        old.anchorX=t.minX+1;
        check(LiftHallLayout.legacyRearPanel(t,old,0).z()==front+Geometry.REAR_WALL_Z,
            "legacy glass migration address changed");
        String view=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/MinecraftWorldView.java"));
        check(view.contains("LiftHallLayout.callButton(tower,room).equals(p)"),
            "valid call buttons would break elevator room validation");
        String source=Files.readString(Path.of("src/main/java/com/simblocktower/minecraft/SimBlockTowerMod.java"));
        check(source.contains("Blocks.OAK_BUTTON.defaultBlockState()"),"visible oak hall button missing");
        check(source.contains("hallCallButton(level.getBlockState(obsolete))")&&source.contains("fixtureBackingIntact(level,button)"),"registered wall fixtures are not periodically restored or upgraded");
        check(source.contains("LiftHallLayout.callButton(tower,room)"),"not deriving control from correct room");
        check(source.contains("LiftHallLayout.legacyRearPanel(tower,shaft,floor)"),"old glass corruption not migrated");
        check(source.contains("(existing.isAir()||oldButton)&&fixtureBackingIntact(level,button)"),
            "hall button could overwrite existing room debris");
        check(source.contains("if(at.isAir())")&&source.contains("!fixtureBackingIntact(level,pos)"),"hall sign could overwrite unrelated player blocks");
        check(source.contains("LiftDisplayText.hallLines(room.floor,LiftDisplayText.carPositions(shaft)"),"sign must show the hall floor and actual fleet");
        check(view.contains("LiftDisplayText.recognizedTitle("),"world validation must recognize the new title");
        check(LiftDisplayText.recognizedTitle("SimTower",1),"legacy sign migration");
        check(LiftDisplayText.recognizedTitle("Floor 1",1)&&!LiftDisplayText.recognizedTitle("Floor 1",2),"registered floor title only");
        check(!LiftDisplayText.recognizedTitle("Player sign",1),"unrelated sign must not be accepted");
        check(LiftDisplayText.hallTitle(0).equals("Lobby")&&LiftDisplayText.hallTitle(-1).equals("Floor B1")&&LiftDisplayText.hallTitle(15).equals("Floor 15"),"matching destination labels");
        var fleet=new ElevatorSystem.Shaft(UUID.randomUUID(),Kind.ELEVATOR_STANDARD,0,3,2);
        fleet.cars.getFirst().fleetMaterialized=true;fleet.cars.getFirst().floor=2;
        var lines=LiftDisplayText.hallLines(1,LiftDisplayText.carPositions(fleet),true,false,3);
        check(lines.equals(List.of("Floor 1","A2 B-","","Queue 3")),"hall floor independent from active and dormant cars");
        check(LiftDisplayText.hallLines(3,LiftDisplayText.carPositions(fleet),false,true,0).get(3).equals("STOP OFF"),"disabled stop remains visible");
        check(view.contains("LiftHallLayout.statusSign(tower,room).equals(p)"),
            "a mod-owned status board would invalidate the elevator room");
        check(source.contains("!LiftRoomContext.established(room)||!room.kind.isElevator()"),"registered damaged hall remains owned; unbuilt blueprint is not a panel");
        String interaction=source.substring(source.indexOf("if(hallCallButton(player.level().getBlockState(clicked)))"));
        check(interaction.indexOf("e.setCanceled(true)")<interaction.indexOf("showPhysicalDestinations(player,choice)"),"damaged hall click must be consumed before any UI or vanilla redstone");
        check(interaction.contains("showPhysicalElevatorMenu(player,tower,new Tower.Marker(pos(clicked),room.kind,room.id))"),"damaged hall routes to maintenance without requiring a marker");
        check(source.contains("if(stopped.hasStoppedWrecks())options.add(liftMenuAction(\"Remove empty wrecks\",\"liftwrecks\"))"),"explicit empty wreck removal is offered");
        System.out.println("PASS "+checks+" lift hall button and facade separation guards");
    }
}
