import com.simblocktower.core.*;
import com.simblocktower.core.RoomTemplate.Kind;
import java.util.*;

/** Real full-envelope geometry and traffic admission, no Minecraft stubs. */
public final class R727FleetSafetyTest {
    private static long n;
    private static void assertThat(boolean good,String why){n++;if(!good)throw new AssertionError(why);}
    static void profile(Kind kind,int inner,int width){
        LiftCabinProfile shape=LiftCabinProfile.of(kind);
        assertThat(shape.standingWidth()==inner,"interior width matches design");
        assertThat(shape.roomWidth()==width&&shape.movingFloorWidth()==inner,"moving width fits within fixed shaft walls");
        assertThat(!shape.movingSideGlass()&&shape.depth()==4,"no extra ring; glass ends inside four-Z deck");
        for(int y=1;y<=3;y++)for(int x=0;x<inner;x++)for(int z=0;z<4;z++){
            assertThat(PhysicalCabinEnvelope.interior(shape,x,y,z)==(z==1||z==2),"only GFFG center is free");
            var cell=new PhysicalCabinEnvelope.Cell(x,y,z);
            boolean isGlass=PhysicalCabinEnvelope.shape(shape,4).get(cell)==PhysicalCabinEnvelope.Part.GLASS;
            assertThat(isGlass==(z==0||z==3),"front and rear glass inside cabin footprint");
        }
        var arb=new ThreeLaneLiftTraffic.Registry(kind,List.of(-5,0,5,10));
        assertThat(arb.limit()==4,"four commissioned floors cap at four");
        UUID up=UUID.randomUUID(),down=UUID.randomUUID(),dock=UUID.randomUUID();
        assertThat(arb.registerExisting(up,new ThreeLaneLiftTraffic.Pose(-5,0)),"up registered");
        assertThat(arb.registerExisting(down,new ThreeLaneLiftTraffic.Pose(10,4)),"down registered");
        assertThat(arb.registerExisting(dock,new ThreeLaneLiftTraffic.Pose(0,8)),"dock registered");
        assertThat(arb.checkStep(up,new ThreeLaneLiftTraffic.Pose(-6,0))==ThreeLaneLiftTraffic.Result.INVALID,
            "no UP lane reversing downwards");
        assertThat(arb.checkStep(down,new ThreeLaneLiftTraffic.Pose(11,4))==ThreeLaneLiftTraffic.Result.INVALID,
            "no DOWN lane reversing upwards");
        assertThat(arb.checkStep(dock,new ThreeLaneLiftTraffic.Pose(1,8))==ThreeLaneLiftTraffic.Result.INVALID,
            "no vertical motion in the docking lane");
        assertThat(arb.checkStep(dock,new ThreeLaneLiftTraffic.Pose(0,6))==ThreeLaneLiftTraffic.Result.INVALID,
            "no two-block jump");
        assertThat(arb.departing(dock,true),"dock has right of way once vertical row cleared");
        assertThat(arb.checkStep(up,new ThreeLaneLiftTraffic.Pose(-4,0))==ThreeLaneLiftTraffic.Result.WAIT,
            "upcoming cabin must stop before the active dock's five-high row");
        assertThat(arb.beginCrossing(dock,4),"docking car claims entire exit corridor");
        assertThat(arb.checkStep(up,new ThreeLaneLiftTraffic.Pose(-4,0))==ThreeLaneLiftTraffic.Result.WAIT,
            "reservation persists across all Z cells");
        for(int z=8;z>4;z--){
            assertThat(arb.step(dock,new ThreeLaneLiftTraffic.Pose(0,z-1)),"every exit step is one block");
            assertThat(arb.checkStep(up,new ThreeLaneLiftTraffic.Pose(-4,0))==ThreeLaneLiftTraffic.Result.WAIT,
                "hold up lane until the complete transfer is finished");
        }
        assertThat(arb.finishCrossing(dock),"transfer ends only at promised lane");
        assertThat(arb.checkStep(up,new ThreeLaneLiftTraffic.Pose(-4,0))==ThreeLaneLiftTraffic.Result.ALLOW,
            "up lane resumes when dock has cleared");
        assertThat(arb.step(up,new ThreeLaneLiftTraffic.Pose(-4,0)),"up resumes normally");
        UUID other=UUID.randomUUID();
        assertThat(arb.purchaseDormant(other),"dormant purchase uses no blocks");
        assertThat(!arb.canMaterialize(other,new ThreeLaneLiftTraffic.Pose(0,8)),
            "no instant spawn into five-high occupied crossing zone");
        for(int y=-4;y<5;y++)assertThat(arb.step(up,new ThreeLaneLiftTraffic.Pose(y+1,0)),
            "clear the station's full five-block height");
        for(int y=0;y>-5;y--)assertThat(arb.step(dock,new ThreeLaneLiftTraffic.Pose(y-1,4)),
            "outbound cabin must also clear its five-high crossing row");
        assertThat(arb.materialize(other,new ThreeLaneLiftTraffic.Pose(0,8)),
            "now empty dock can materialize");
        assertThat(!arb.retire(other,false,true),"a rider prohibits despawn");
        assertThat(!arb.retire(other,true,false),"open doors prohibit despawn");
        assertThat(arb.retire(other,true,true),"empty closed dock can despawn safely");
        assertThat(arb.dormant().contains(other),"identity retained after despawn");
        assertThat(!arb.materialize(other,new ThreeLaneLiftTraffic.Pose(0,0)),"dormant car only spawns in dock");
        assertThat(arb.total()==4,"registered but unloaded counts toward the limit");
        var small=new ThreeLaneLiftTraffic.Registry(kind,List.of(0));
        assertThat(small.limit()==1,"one cabin maximum with one floor");
        assertThat(small.purchaseDormant(UUID.randomUUID()),
            "one empty cabin may be purchased");
        assertThat(!small.purchaseDormant(UUID.randomUUID()),"second purchase at one floor refused");
    }
    static void direction(){
        DirectionalFleetScan scan=new DirectionalFleetScan();
        scan.add(2);scan.add(3);scan.add(-1);
        assertThat(scan.leaveDock(1).orElseThrow()==2,"nearest up stop first");
        assertThat(scan.direction()==DirectionalFleetScan.Direction.UP,"up direction locked");
        scan.add(4);
        assertThat(scan.nextInDirection(1).orElseThrow()==2,"up run stays up");
        scan.arrivedAtLanding(2);
        assertThat(scan.nextInDirection(2).orElseThrow()==3,"collects next stop while moving up");
        scan.arrivedAtLanding(3);scan.arrivedAtLanding(4);
        assertThat(scan.leaveDock(4).orElseThrow()==-1,"may reverse only after last upward stop is served");
        assertThat(scan.direction()==DirectionalFleetScan.Direction.DOWN,"downward leg lock");
        scan.arrivedAtLanding(-1);
        assertThat(scan.direction()==DirectionalFleetScan.Direction.IDLE,"clean park after last stop");
        DirectionalFleetScan cancelled=new DirectionalFleetScan();
        cancelled.add(4);cancelled.add(-1);
        cancelled.leaveDock(2);cancelled.remove(4);
        assertThat(cancelled.nextInDirection(2).orElseThrow()==4,"cancel cannot reverse a car midair");
        cancelled.arrivedAtLanding(4);
        assertThat(cancelled.leaveDock(4).orElseThrow()==-1,"post-terminal turnaround");
    }
    public static void main(String[] args){
        profile(Kind.ELEVATOR_SERVICE,1,3);
        profile(Kind.ELEVATOR_STANDARD,2,4);
        profile(Kind.ELEVATOR_EXPRESS,3,5);
        direction();
        System.out.println("PASS "+n+" R7.27 multi-car full hull, separated lanes, dock reservations, safe dormancy, LOOK routing");
    }
}
