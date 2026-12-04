import com.simblocktower.core.PhysicalLiftMotion;
import com.simblocktower.core.PhysicalLiftMotion.*;
import java.util.*;

/** Fails if a phantom display or a coordinate-only arrival is treated as travel. */
public final class PhysicalLiftMotionTest {
    static int checks;
    static void ok(boolean value,String description){checks++;if(!value)throw new AssertionError(description);}
    static class Probe implements SafetyProbe {
        boolean loaded=true,clear=true,secured=true,door=true,actuator=true,physical=true;
        int physicalMoves,doorCommands;
        public boolean worldLoaded(Position a,Position b){return loaded;}
        public boolean sweptCabinVolumeClear(Position a,Position b){return clear;}
        public boolean cabinRidersSecure(){return secured;}
        public boolean doorOpeningClear(int floor){return door;}
        public boolean moveRealPlatform(Position from,Position to){physicalMoves++;return physical;}
        public boolean actuateDoors(int floor,boolean open){doorCommands++;return actuator;}
    }
    static void until(PhysicalLiftMotion c,Probe p,State state){
        for(int i=0;i<1800&&c.state()!=state;i++)c.tick(p);
        ok(c.state()==state,"stuck waiting for "+state+", actual "+c.state());
    }
    public static void main(String[] args){
        PhysicalLiftMotion c=new PhysicalLiftMotion(0,3,0);Probe probe=new Probe();
        ok(c.isParked(),"initially parked");
        ok(PhysicalLiftMotion.WIDTH==4&&PhysicalLiftMotion.DEPTH==2,"4 by 2 cabin");
        ok(PhysicalLiftMotion.movingSurfaceCells().size()==16,"move only floor and roof");
        ok(PhysicalLiftMotion.movingSurfaceCells().stream().allMatch(cell->cell.y()==0||cell.y()==3),"no moving walls");
        c.hallCall(0);until(c,probe,State.OPEN);
        ok(c.dockedFloor()==0&&c.frontOffset()==4,"first floor must dock horizontally");
        ok(probe.doorCommands==1&&probe.physicalMoves>0,"real platform movement and door opening must be acknowledged");
        UUID passenger=UUID.randomUUID();
        try{c.board(passenger,false);throw new AssertionError("phantom rider accepted");}
        catch(IllegalStateException expected){checks++;}
        c.board(passenger,true);
        c.chooseDestination(passenger,2);
        ok(c.passengers().get(passenger).state()==PassengerState.ONBOARD,"boarded state");
        until(c,probe,State.VERTICAL);
        double y0=c.position().y();c.tick(probe);
        ok(c.position().y()>y0&&c.position().y()-y0<=0.62501,"no teleported floor");
        ok(c.frontOffset()==0,"undock before vertical travel");
        ok(!c.doorsOpen(),"closed doors during vertical movement");
        until(c,probe,State.OPEN);
        ok(c.dockedFloor()==2,"stopped at correct level");
        ok(probe.doorCommands>=3,"floor 2 arrival must actuate doors after physical movement");
        ok(c.passengers().containsKey(passenger),"not auto-delivered on numerical floor arrival");
        try{c.observeExit(passenger,2,false);throw new AssertionError("fake physical exit allowed");}
        catch(IllegalStateException expected){checks++;}
        ok(c.observeExit(passenger,2,true)==PassengerState.ARRIVED,"physical exit delivers");
        ok(c.passengers().isEmpty(),"rider removed only on exit");
        until(c,probe,State.PARKED);
        ok(c.position().y()==10.0&&c.frontOffset()==0,"cabin parks in travel lane at actual last floor");
        c.hallCall(0);until(c,probe,State.VERTICAL);
        probe.loaded=false;c.tick(probe);
        ok(c.state()==State.SUSPENDED&&c.blocked()==BlockReason.UNLOADED,"unloaded path must suspend");
        double stoppedY=c.position().y();for(int i=0;i<100;i++)c.tick(probe);
        ok(c.position().y()==stoppedY,"suspended platform moved");
        probe.loaded=true;c.resume(probe);until(c,probe,State.OPEN);
        ok(c.dockedFloor()==0,"resume must complete actual travel");
        UUID p2=UUID.randomUUID();c.board(p2,true);c.chooseDestination(p2,1);
        until(c,probe,State.CLOSING);
        probe.door=false;c.tick(probe);
        ok(c.state()==State.OPEN,"obstructed doors must reopen");
        probe.door=true;until(c,probe,State.VERTICAL);
        ok(c.observeExit(p2,0,true)==PassengerState.CANCELLED,"jumping from lift must not count as arrival");
        Probe unsafe=new Probe();unsafe.secured=false;
        c.tick(unsafe);
        ok(c.state()==State.SUSPENDED&&c.blocked()==BlockReason.PASSENGER_UNSAFE,"unsafe rider should halt car");
        for(int i=0;i<100;i++)c.tick(unsafe);
        ok(c.state()==State.SUSPENDED,"no unsafe auto recovery");
        // Reject a render-only platform: collision checks passing is NOT enough.
        unsafe.secured=true;unsafe.physical=false;
        c.resume(unsafe);
        if(c.state()!=State.SUSPENDED){
            double old=c.position().y();c.tick(unsafe);
            ok(c.state()==State.SUSPENDED&&c.position().y()==old,
                "render-only motion must never advance authoritative coordinates");
        }
        // Door actuator failure at the final z=4 position must not be
        // reclassified as successfully OPEN just because docking reached z=4.
        PhysicalLiftMotion doors=new PhysicalLiftMotion(0,2,0);
        Probe badDoor=new Probe();badDoor.actuator=false;
        doors.hallCall(0);until(doors,badDoor,State.SUSPENDED);
        ok(doors.blocked()==BlockReason.DOOR_OBSTRUCTED&&!doors.doorsOpen(),
            "failed actual door actuator falsely marked OPEN");
        badDoor.actuator=true;doors.resume(badDoor);
        ok(!doors.doorsOpen(),"door was opened by coordinate-only resume");
        until(doors,badDoor,State.OPEN);
        ok(doors.dockedFloor()==0,"retry after door actuator recovered failed");
        try{c.hallCall(4);throw new AssertionError("accepted unserved floor");}
        catch(IllegalArgumentException expected){checks++;}
        System.out.println("PASS "+checks+" physical cabin motion, dock, arrival, unload and passenger-safety checks");
    }
}
