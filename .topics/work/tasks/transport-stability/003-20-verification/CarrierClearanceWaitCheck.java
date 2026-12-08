package com.simblocktower.foundation.lift;

import com.simblocktower.foundation.InitialMobilityPlan;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.lift.ShaftSpaceIndex.*;
import static com.simblocktower.foundation.lift.CarrierAckWindow.*;
import java.util.*;

/** Actual canonical cabin block geometry; synthetic collision predicate, not Minecraft physics. */
public final class CarrierClearanceWaitCheck {
    private static int checks;
    private static void ok(boolean b,String why){if(!b)throw new AssertionError(why);System.out.println("PASS "+(++checks)+" "+why);}
    private record Body(double minX,double minY,double minZ,double maxX,double maxY,double maxZ){
        static Body at(Pose p){return new Body(p.x()-.3,p.y(),p.z()-.3,p.x()+.3,p.y()+1.8,p.z()+.3);}
        Body sweep(Body o){return new Body(Math.min(minX,o.minX),Math.min(minY,o.minY),Math.min(minZ,o.minZ),Math.max(maxX,o.maxX),Math.max(maxY,o.maxY),Math.max(maxZ,o.maxZ));}
        boolean clear(CabinGeometry.Shape s){return s.cells().entrySet().stream().filter(e->!e.getValue().equals("air")).noneMatch(e->{var k=e.getKey();return minX<k.x()+1&&maxX>k.x()&&minY<k.y()+1&&maxY>k.y()&&minZ<k.z()+1&&maxZ>k.z();});}
    }
    private static final UUID ID=new UUID(1,1);
    private static Pose at(Layout l,int y,int z){var k=l.cell(1,y,z);return new Pose(true,k.x()+.5,y,k.z()+.5);}
    private static Frame frame(Pose p){return new Frame(ID,1,2,p);}
    private static void geometry(Axis axis){
        var p=InitialMobilityPlan.derive(new TowerId(new UUID(2031,1)),new UUID(2031,4),40,0,axis,List.of(65,70,75),2,1,100);var s=p.shaft().service();var l=p.shaft().layout();var palette=new CabinGeometry.Palette("iron","iron","glass");
        var from=at(l,75,2);var to=at(l,75,3);var source=Body.at(from);var sweep=source.sweep(Body.at(to));
        var old=CabinGeometry.shape(s,l,new CabinGeometry.Pose(75,0),false,palette);var next=CabinGeometry.shape(s,l,new CabinGeometry.Pose(75,1),false,palette);
        ok(source.clear(old)&&!sweep.clear(old)&&source.clear(next)&&sweep.clear(next),"outward old glass wall blocks full sweep, translated geometry clears it "+axis);
        ok(waitForHorizontalClearance(frame(to),from,source.clear(old),sweep.clear(old)),"wait on old outward geometry "+axis);
        ok(!waitForHorizontalClearance(frame(to),from,source.clear(next),sweep.clear(next)),"allow existing real collision move after updated geometry "+axis);
        var prior=at(l,65,10);var inward=at(l,65,9);var priorBody=Body.at(prior);var newIn=CabinGeometry.shape(s,l,new CabinGeometry.Pose(65,7),false,palette);
        ok(!priorBody.clear(newIn)&&!waitForHorizontalClearance(frame(inward),prior,priorBody.clear(newIn),priorBody.sweep(Body.at(inward)).clear(newIn)),"newly intersecting inward wall does not deadlock existing escape move "+axis);
        ok(!waitForHorizontalClearance(frame(at(l,66,2)),at(l,65,2),true,false),"vertical path not changed "+axis);
    }
    public static void main(String[] args){
        for(var axis:Axis.values())geometry(axis);
        var from=new Pose(true,0,70,2.5);var to=new Pose(true,0,70,3.5);var f=frame(to);var client=new Client();
        ok(client.install(f)&&client.initial(from)==Retry.MOVE,"existing bounded frame activation");
        for(int i=0;i<3;i++){ok(waitForHorizontalClearance(f,from,true,false)&&!dualMatch(f,to,from),"blocked sweep gives only mismatching current observation "+i);client.observed(from);ok(client.next(from)==Retry.MOVE,"finite retry can reassess local collision "+i);}
        ok(!waitForHorizontalClearance(f,from,true,true)&&dualMatch(f,to,to),"clearance WAIT cannot substitute for fresh matching poses");
        client.observed(to);ok(client.install(f)&&client.initial(from)==Retry.NONE,"after local match repeated frame cannot pull player back");
        ok(!waitForHorizontalClearance(f,new Pose(false,0,70,2.5),true,false),"arming/unarmed walking not changed");
        ok(!waitForHorizontalClearance(frame(new Pose(false,0,70,3.5)),from,true,false),"disarming not changed");
        ok(!waitForHorizontalClearance(f,new Pose(true,0,70,1),true,false),"out of bounds cannot gain movement through wait");
        ok(!waitForHorizontalClearance(f,to,true,false),"already at target no clearance wait");
        System.out.println("CARRIER_CLEARANCE_WAIT_CHECKS="+checks);
    }
}
