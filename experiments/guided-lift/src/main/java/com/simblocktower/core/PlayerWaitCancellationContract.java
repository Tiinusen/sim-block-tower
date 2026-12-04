package com.simblocktower.core;

/** Pure cancellation regressions: WAITING, RESERVED, wrong owner, BOARDING
 * refusal, other riders stay valid and ticket IDs never become duplicates. */
public final class PlayerWaitCancellationContract {
    private static void yes(boolean ok,String note){if(!ok)throw new AssertionError(note);}
    public static void main(String[]args){
        LiftKernel fleet=new LiftKernel(16,new int[]{0,7,15},21);
        fleet.call(100,0,11,"PLAYER:ALPHA");
        yes(!fleet.cancelWaiting(100,"PLAYER:WRONG"),"wrong owner");
        yes(fleet.cancelWaiting(100,"PLAYER:ALPHA"),"waiting cancellation");
        yes(fleet.person(100).status()==LiftKernel.Status.CANCELLED,"cancel state");
        yes(!fleet.cancelWaiting(100,"PLAYER:ALPHA"),"duplicate cancel");
        fleet.call(101,0,9,"PLAYER:ALPHA");
        fleet.call(102,0,8,"NPC:102");
        fleet.tick();
        yes(fleet.person(101).status()==LiftKernel.Status.RESERVED,"reserved state");
        yes(fleet.cancelWaiting(101,"PLAYER:ALPHA"),"reserved cancellation");
        yes(fleet.person(102).status()==LiftKernel.Status.RESERVED,"other ticket unaffected");
        for(var cmd:fleet.awaiting())if(cmd.type()==LiftKernel.ActionType.OPEN_DOORS)
            fleet.acknowledge(cmd.id(),true,"headless door witness");
        for(int i=0;i<20;i++){
            fleet.tick();for(var cmd:fleet.awaiting()){
                if(cmd.type()==LiftKernel.ActionType.BOARD_GROUP){
                    yes(cmd.people().contains(102L)&&!cmd.people().contains(101L),"boarding ownership");
                    yes(!fleet.cancelWaiting(102,"NPC:102"),"boarding can not cancel");
                    System.out.println("PASS waiting/reserved/owner/boarding cancellation contract");return;
                }
                fleet.acknowledge(cmd.id(),true,"headless witness");
            }
        }
        throw new AssertionError("boarding not reached");
    }
}
