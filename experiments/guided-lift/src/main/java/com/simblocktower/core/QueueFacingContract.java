package com.simblocktower.core;

/** Freeze queue direction before another world GUI layout can regress it. */
public final class QueueFacingContract {
    private static void require(boolean v,String reason){if(!v)throw new AssertionError(reason);}
    public static void main(String[]args){
        StationLayout.verify();int checks=0;
        for(int r=0;r<StationLayout.NPC_QUEUE_LIMIT;r++){
            double[] here=StationLayout.queueSlot(r),toward=StationLayout.queueForward(r);
            float yaw=StationLayout.queueYaw(r);
            require(Float.isFinite(yaw),"invalid yaw rank="+r);checks++;
            double angle=Math.toRadians(yaw);
            // Minecraft yaw vector: x=-sin(yaw), z=cos(yaw).
            double actualX=-Math.sin(angle),actualZ=Math.cos(angle);
            double dx=toward[0]-here[0],dz=toward[1]-here[1];
            require(actualX*dx+actualZ*dz>0.20,"faces away from next queue slot rank="+r);checks++;
            if(r>0){
                double[] prev=StationLayout.queueSlot(r-1);
                require(Math.hypot(toward[0]-prev[0],toward[1]-prev[1])<1e-7,"not facing previous rank");checks++;
            }
        }
        require(StationLayout.queueYaw(0)>120&&StationLayout.queueYaw(0)<200,"head faces door, not facade");checks++;
        require(StationLayout.queueYaw(1)>50&&StationLayout.queueYaw(1)<130,"first row faces head");checks++;
        require(StationLayout.queueYaw(13)<-50&&StationLayout.queueYaw(13)>-130,"return row reverses at serpentine");checks++;
        System.out.println("PASS shared PLAYER/NPC FIFO orientation assertions="+checks);
    }
}
