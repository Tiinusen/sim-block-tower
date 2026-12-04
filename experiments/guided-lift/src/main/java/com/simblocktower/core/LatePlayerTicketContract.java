package com.simblocktower.core;

import java.util.*;
/** Ticket fairness rehearsal. It is NOT Minecraft movement or PlayerCarrier. */
public final class LatePlayerTicketContract {
    private LatePlayerTicketContract(){}
    static void verify(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    public static void main(String[]args){
        LiftKernel sim=new LiftKernel(16,new int[]{0,7,15},21);
        Random r=new Random(202611230070L);
        Map<Long,Integer> waitingAge=new HashMap<>();
        long playerId=100000;int made=0;int entered=-1,arrived=-1;
        for(int tick=0;tick<12000;tick++){
            if(tick%6==0&&made<72){int a=r.nextInt(16),b=r.nextInt(15);if(b>=a)b++;
                sim.call(++made,a,b,"NPC:"+made);
            }
            if(tick==420)sim.call(playerId,0,1,"PLAYER:FAIRNESS_GUARD");
            sim.tick();
            for(var cmd:sim.awaiting()){
                int latency=switch(cmd.type()){
                    case TRAVEL_FLOOR -> 9; // physical cabin block/interpolation proxy
                    case OPEN_DOORS,CLOSE_DOORS -> 7;
                    case BOARD_GROUP,ALIGHT_GROUP -> 12+4*cmd.people().size();
                };
                int dt=waitingAge.merge(cmd.id(),1,Integer::sum);
                if(dt>=latency){sim.acknowledge(cmd.id(),true,"simulated ACK");waitingAge.remove(cmd.id());}
            }
            for(var p:sim.people())if(p.id()==playerId){
                if(entered<0&&p.status()==LiftKernel.Status.ONBOARD)entered=tick;
                if(p.status()==LiftKernel.Status.ARRIVED){arrived=tick;break;}
            }
            if(arrived>=0)break;
        }
        verify(made==72,"scripted traffic incomplete");
        verify(entered>=420 && arrived>=entered,"player ticket not fully served");
        // This contract proves the logical model eventually delivers the
        // player but CANNOT claim a plausible physical wait or safety.
        System.out.println("PASS late_player_logical_ticket waitTicks="+(entered-420)+
            " rideTicks="+(arrived-entered)+" totalTicks="+arrived+
            " npcTickets="+made+" cars=3");
    }
}
