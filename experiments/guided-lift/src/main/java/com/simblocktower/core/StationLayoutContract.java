package com.simblocktower.core;

/** Frozen geometry checks; do not replace a human's visual acceptance. */
public final class StationLayoutContract {
    private StationLayoutContract(){}
    static void yes(boolean condition,String reason){if(!condition)throw new AssertionError(reason);}
    public static void main(String[]args){
        StationLayout.verify();int count=0;
        double[] front=StationLayout.queueSlot(0);
        yes(front[0]<3 && front[0]>2.2,"head not aligned with 2-column door");count++;
        yes(front[1]>14.9,"queue head not in side lane");count++;
        for(int r=0;r<StationLayout.NPC_QUEUE_LIMIT;r++){
            double[] slot=StationLayout.queueSlot(r);
            yes(slot[0]>=2.0 && slot[0]<14.2,"queue occupies outside layout");count++;
            yes(slot[1]>=14.45&&slot[1]<15.55,"queue crosses pedestrian through lane");count++;
            for(int j=0;j<r;j++){
                double[] other=StationLayout.queueSlot(j);
                yes(Math.hypot(slot[0]-other[0],slot[1]-other[1])>.72,"queue slots overlap "+r+"/"+j);count++;
            }
        }
        for(int floor=0;floor<16;floor++){
            yes(StationLayout.CALL_BUTTON_X!=1&&StationLayout.CALL_BUTTON_X!=2,
                "button overlaps doorway");count++;
            yes(StationLayout.CALL_BUTTON_Z==13,"button not adjacent to door plane");count++;
        }
        for(int r=0;r<21;r++){
            double[] p=StationLayout.exitPark(r);
            yes(p[0]<1.0&&p[0]>=StationLayout.PUBLIC_MIN_X-.1,"exit not on clear wing");count++;
            yes(p[1]>StationLayout.THROUGH_Z && p[1]<StationLayout.FACADE_Z,"exit parking blocks FIFO queue");count++;
            for(int j=0;j<r;j++){
                double[] other=StationLayout.exitPark(j);
                yes(Math.hypot(p[0]-other[0],p[1]-other[1])>.72,"exit slots overlap "+r+"/"+j);count++;
            }
        }
        System.out.println("PASS final-oriented STATION_LAYOUT contract assertions="+count);
    }
}
