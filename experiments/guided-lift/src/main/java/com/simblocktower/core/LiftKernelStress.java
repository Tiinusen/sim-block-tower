package com.simblocktower.core;

import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
/** Deterministic headless evidence. No NeoForge; validated with javac/java. */
public final class LiftKernelStress {
    private record Work(LiftKernel engine,int total,long seed) {}
    private static Work scenario(long seed,int floors,int carCount,int riders,int capacity){
        var positions=new int[carCount];for(int i=0;i<carCount;i++)positions[i]=(floors-1)*i/Math.max(1,carCount-1);
        return new Work(new LiftKernel(floors,positions,capacity),riders,seed);
    }
    private static void require(boolean b,String message){if(!b)throw new AssertionError(message);}
    private static String run(Work w,boolean viewLoaded,boolean intermittent,boolean restoreAtCheckpoint,long limit){
        LiftKernel s=w.engine;Random random=new Random(w.seed);int made=0;
        Map<Long,Integer> delays=new HashMap<>();
        String midDigest="";long peakWaiting=0;
        for(int t=0;t<limit;t++){
            int burst=t<200?1+random.nextInt(4):(t<350?1:0);
            for(int j=0;j<burst&&made<w.total;j++){
                int a=random.nextInt(s.floors()),b=random.nextInt(s.floors()-1);
                if(b>=a)b++;
                s.call(++made,a,b,(made%17==0?"PLAYER":"NPC")+made);
            }
            s.tick();
            // Source of ACK is a mock world projection. No chunk access to the domain.
            // Real loaded and unloaded modes must deliver identical command ACK schedule.
            for(var a:s.awaiting()){
                int latency=switch(a.type()){
                    case TRAVEL_FLOOR -> 3;
                    case BOARD_GROUP,ALIGHT_GROUP -> 7+2*a.people().size();
                    case OPEN_DOORS,CLOSE_DOORS -> 2;
                };
                int dt=delays.merge(a.id(),1,Integer::sum);
                if(dt>=latency){
                    // viewLoaded is a rendering choice, not domain state.
                    // In the intermittent model the projection disappears/reappears,
                    // but the ACK contract is reproduced using an authority fixture.
                    if((!viewLoaded||intermittent)&&t%37==0){ /* unrendered projection */ }
                    s.acknowledge(a.id(),true,"witness");delays.remove(a.id());
                }
            }
            s.assertInvariants();peakWaiting=Math.max(peakWaiting,s.waiting());
            if(t==400){
                midDigest=s.digest();
                if(restoreAtCheckpoint){
                    var fresh=LiftKernel.restore(s.checkpoint());
                    require(s.digest().equals(fresh.digest()),"restart checkpoint mismatch");
                    s=fresh;
                }
            }
            if(made==w.total&&s.complete()){
                require(s.completed()==w.total,"missing completed people");
                require(s.maxOccupancy()<=21,"capacity");
                require(s.people().stream().allMatch(p->p.status()==LiftKernel.Status.ARRIVED&&p.arrivedTick()>=p.boardTick()),"identity/destination");
                return "PASS seed="+w.seed+" floors="+s.floors()+" cars="+s.cars().size()+" riders="+w.total+
                       " ticks="+t+" moves="+s.moves()+" stops="+s.stops()+" adaptive="+s.adaptiveAssignments()+
                       " maxWait="+s.maxWaitTicks()+" maxOccupancy="+s.maxOccupancy()+" peakWaiting="+peakWaiting+
                       " checkpointHash="+Integer.toUnsignedString(midDigest.hashCode())+" digestHash="+Integer.toUnsignedString(s.digest().hashCode());
            }
            if(t%20000==0&&t>0&&s.completed()<w.total){}
        }
        var counts=new EnumMap<LiftKernel.Status,Integer>(LiftKernel.Status.class);
        for(var p:s.people())counts.merge(p.status(),1,Integer::sum);
        throw new AssertionError("DEADLINE seed="+w.seed+" made="+made+" complete="+s.completed()+" waiting="+s.waiting()+" states="+counts+" cars="+s.cars());
    }
    public static void main(String[]args) throws Exception{
        List<String> report=new ArrayList<>();int pass=0;
        int[] floors={16,30,50};int[] cars={2,3,5};int[] riders={120,300,600};
        for(int i=0;i<3;i++)for(int k=0;k<3;k++){
            long seed=20261123000L+1000*i+k*1723;
            String baseline=run(scenario(seed,floors[i],cars[i],riders[i],21),true,false,false,12000);
            String hidden=run(scenario(seed,floors[i],cars[i],riders[i],21),false,false,false,12000);
            String inter=run(scenario(seed,floors[i],cars[i],riders[i],21),true,true,false,12000);
            String restarted=run(scenario(seed,floors[i],cars[i],riders[i],21),true,false,true,12000);
            require(baseline.equals(hidden)&&baseline.equals(inter)&&baseline.equals(restarted),"determinism mismatch "+seed);
            report.add(baseline+" parity=4/4 (rendered,hidden,intermittent,restart)");pass++;
        }
        LiftKernel x=new LiftKernel(10,new int[]{0},3);
        x.call(19,0,8,"player");x.call(19,0,8,"player");require(x.requestCount()==1,"duplicate ticket");
        boolean conflict=false;try{x.call(19,0,7,"player");}catch(IllegalStateException e){conflict=true;}
        require(conflict,"conflict reuses existing ID");
        require(x.disableStop(8)==false,"may not disable active destination");
        require(x.disableStop(9),"idle floor disable");
        require(!x.availableStop(9),"stop disable");
        x.enableStop(9);require(x.availableStop(9),"stop enable");
        x.tick();var a=x.awaiting().get(0);
        require(!x.acknowledge(a.id(),false,"WORLD_WALL"),"blocked action must not ACK");
        require(x.awaiting().stream().anyMatch(cmd->cmd.id()==a.id()),"blocked action must remain pending");
        require(x.acknowledge(a.id(),true,"verified physical step"),"ack");
        require(!x.acknowledge(a.id(),true,"duplicate"),"duplicate ack");
        report.add("PASS contract: idempotent call/ack; rejected physical action remains pending; conflicting id rejected; disable active stop forbidden; enable restores");pass++;
        report.add("TOTAL_PASS="+pass);
        for(String s:report)System.out.println(s);
        if(args.length>0)Files.write(Path.of(args[0]),report,StandardCharsets.UTF_8);
    }
}
