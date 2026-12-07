package com.simblocktower.neoforge;

import com.simblocktower.foundation.InitialMobilityPlan;
import com.simblocktower.foundation.InitialMobilityCommissioning;
import com.simblocktower.foundation.journal.AsyncCommandLane;
import com.simblocktower.foundation.journal.Transition;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import java.util.UUID;

/** Explicit online tower-administrator commissioning, not a Test overlay or builder.
 * One disposable no-load scope and the existing lane; no autonomous Start, payment,
 * body creation, terrain mutation, driver, or command permission bypass. */
final class OrdinaryInitialCommissioning implements AutoCloseable {
    private final ServerFoundationRuntime runtime;private final InitialMobilityCommissioning commissioning;
    private final java.util.Set<com.simblocktower.foundation.core.Ids.CellKey> planCells;
    private final UUID actor;private final NeoForgeCellPort.WatchLease watch;private final long started;
    private AsyncCommandLane.Ticket<InitialMobilityCommissioning.Step> ticket;
    private long next;private boolean closed,finished;
    OrdinaryInitialCommissioning(ServerFoundationRuntime runtime,ServerPlayer player,InitialMobilityPlan plan){
        this.runtime=runtime;actor=player.getUUID();commissioning=new InitialMobilityCommissioning(runtime.root,plan);
        if(!authorized(player))throw new IllegalArgumentException("current tower administrator in overworld required");
        planCells=plan.cells();watch=runtime.port.retainAll(planCells);started=runtime.posts();next=Math.addExact(started,1);
    }
    private ServerPlayer player(){return runtime.onlinePlayers().stream().filter(p->p.getUUID().equals(actor)).findFirst().orElse(null);}
    private boolean authorized(ServerPlayer p){return p!=null&&p.level()==runtime.level()&&p.isAlive()&&commissioning.administrator(actor);}
    private void report(String text){var p=player();if(p!=null)p.sendSystemMessage(Component.literal(text));}
    /** After actual port Post. Stop if authority revoked or a required condition is absent;
     * the user may resume by reissuing the exact command, not rewriting the journal. */
    void advance(){
        if(closed||finished||!runtime.root.healthy())return;
        if(ticket!=null){
            switch(ticket.state()){
                case QUEUED,PERSISTING->{return;}
                case REJECTED,UNKNOWN->{finish("Commissioning stopped: "+ticket.reason());return;}
                case SUCCEEDED->{var step=ticket.value();ticket=null;if(step.state()!=InitialMobilityCommissioning.State.PROGRESS){finish("Commissioning: "+step.reason());return;}}
            }
        }
        if(!runtime.lane.idle()||runtime.posts()<next)return;
        if(!authorized(player())){finish("Commissioning stopped: administrator unavailable");return;}
        if(!watch.allMayReadEntityCells()){
            if(runtime.posts()-started>=600)finish("Commissioning paused: required chunks unavailable");
            return;
        }
        ticket=runtime.lane.submit(()->{
            if(closed||!authorized(player())||!watch.allMayReadEntityCells())return Transition.done(new InitialMobilityCommissioning.Step(InitialMobilityCommissioning.State.REFUSED,"AUTHORITY_OR_CHUNKS_CHANGED"));
            if(!runtime.port.noBlockEntities(planCells))return Transition.done(new InitialMobilityCommissioning.Step(InitialMobilityCommissioning.State.WAIT,"BLOCK_ENTITY_OR_SCOPE_UNAVAILABLE"));
            return commissioning.planStep(actor,runtime.port,p->watch.allMayReadEntityCells()&&NativeInitialShaftRegistration.clearLoaded(runtime,p));
        }).orElse(null);
        if(ticket==null)finish("Commissioning paused: command lane unavailable");
        next=Math.addExact(runtime.posts(),1);
    }
    private void finish(String reason){finished=true;report(reason);close();}
    boolean finished(){return finished||closed;}
    @Override public void close(){if(!closed){closed=true;watch.close();}}
}
