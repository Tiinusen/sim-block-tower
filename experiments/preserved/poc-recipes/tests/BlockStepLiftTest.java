import java.util.*;
import com.simblocktower.core.*;
public class BlockStepLiftTest {
 static int checks;
 static void ok(boolean v,String why){checks++;if(!v)throw new AssertionError(why);}
 static class World implements BlockStepLift.WorldPort {
    boolean doorsClear=true,doorsWork=true,passageClear=true,commit=true;
    int opens,closes,steps;
    List<Integer> moves=new ArrayList<>();
    public boolean setDoors(int f,boolean open){if(!doorsWork)return false;if(open)opens++;else closes++;return true;}
    public boolean doorwayClear(int f){return doorsClear;}
    public boolean canStep(int a,int b){return passageClear&&Math.abs(a-b)==1;}
    public boolean stepBlocksAndOccupants(int a,int b){if(!commit)return false;steps++;moves.add(b-a);return true;}
 }
 static void until(BlockStepLift l,World w,java.util.function.BooleanSupplier done){
    for(int i=0;i<500&&!done.getAsBoolean();i++)l.tick(w);
    ok(done.getAsBoolean(),"lift did not reach expected state; got "+l.state()+" Y="+l.floorY());
 }
 public static void main(String[] args){
   ok(BlockStepLift.WIDTH==4&&BlockStepLift.DEPTH==2, "cabin footprint must be 4x2, not 2x2");
   ok(BlockStepLift.movingCells().size()==16,"8 floor plus 8 roof cells must move");
   ok(BlockStepLift.movingCells().stream().allMatch(cell->cell.dy()==0||cell.dy()==BlockStepLift.ROOF_OFFSET),
      "walls are fixed, not part of moving surfaces");
   BlockStepLift a=new BlockStepLift(80,0,3,80);World w=new World();
   a.call(0);until(a,w,()->a.state()==BlockStepLift.State.STOPPED_OPEN);
   a.call(2);until(a,w,()->a.state()==BlockStepLift.State.STOPPED_OPEN&&a.floorY()==90);
   ok(w.steps==10&&w.moves.stream().allMatch(n->n==1),"went up with a non-1-block jump");
   ok(a.docked()&&a.floor()==2,"numeric floor not matched by physical Y");
   a.call(0);until(a,w,()->a.state()==BlockStepLift.State.STOPPED_OPEN&&a.floorY()==80);
   ok(w.steps==20&&w.moves.subList(10,20).stream().allMatch(n->n==-1),"went down with a jump");
   a.call(1);w.passageClear=false;until(a,w,()->a.state()==BlockStepLift.State.BLOCKED);
   ok(a.floorY()==80&&a.blockedReason().contains("obstructed"),"moved despite obstruction");
   for(int i=0;i<100;i++)a.tick(w);ok(a.floorY()==80,"blocked cabin moved");
   a.acknowledgeBlockage();w.passageClear=true;w.commit=false;
   until(a,w,()->a.state()==BlockStepLift.State.BLOCKED);
   ok(a.floorY()==80,"render-only or failed transaction moved cabin");
   a.acknowledgeBlockage();w.commit=true;until(a,w,()->a.state()==BlockStepLift.State.STOPPED_OPEN&&a.floorY()==85);
   a.call(0);w.doorsClear=false;
   for(int i=0;i<200;i++)a.tick(w);
   ok(a.floorY()==85&&a.state()==BlockStepLift.State.STOPPED_OPEN,"moving while doorway obstructed");
   w.doorsClear=true;until(a,w,()->a.state()==BlockStepLift.State.STOPPED_OPEN&&a.floorY()==80);
   try{a.call(4);throw new AssertionError("out-of-range call accepted");}catch(IllegalArgumentException expected){checks++;}
   System.out.println("PASS "+checks+" physical one-block elevator travel and safety checks");
 }
}
