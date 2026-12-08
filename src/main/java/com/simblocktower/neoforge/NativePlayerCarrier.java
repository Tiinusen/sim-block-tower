package com.simblocktower.neoforge;

import com.simblocktower.foundation.lift.LiftTypes.Ticket;
import com.simblocktower.foundation.lift.CarrierAckWindow;
import com.simblocktower.foundation.core.Ids.CellKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Loaded guided-player transport. Fleet remains the sole owner of tickets and custody.
 * This is the disposable v75.3.2 server/client observation handshake, not a second trip,
 * pose, or movement scheduler. A client ACK never substitutes for server collision/readback. */
public final class NativePlayerCarrier implements AutoCloseable {
    public record Frame(UUID session,long ticket,long sequence,boolean armed,double x,double y,double z) {
        public Frame {Objects.requireNonNull(session);if(ticket<1||sequence<1||!finite(x,y,z))throw new IllegalArgumentException("carrier frame");}
    }
    public record Ack(UUID session,long ticket,long sequence,boolean armed,double x,double y,double z){}
    public interface Wire {
        boolean available(ServerPlayer player);
        void frame(ServerPlayer player,Frame frame);
        void release(ServerPlayer player,UUID session,long ticket);
    }
    private static final int MAX_SESSIONS=64, RETRY_POSTS=12;
    private static final double SERVER_TOLERANCE=.05;
    private final ServerFoundationRuntime runtime;
    private final Wire wire;
    private final Thread owner=Thread.currentThread();
    private final Map<UUID,Session> sessions=new LinkedHashMap<>();
    private boolean closed;
    private static final class Session {
        final ServerPlayer body;final long ticket;final UUID id=UUID.randomUUID();final boolean originalGravity;
        Frame pending;boolean acknowledged;long sentAt;NativeLiftAccess.Target goal;CellKey waypoint;
        Session(ServerPlayer body,long ticket){this.body=body;this.ticket=ticket;originalGravity=body.isNoGravity();}
    }
    NativePlayerCarrier(ServerFoundationRuntime runtime,Wire wire){this.runtime=runtime;this.wire=Objects.requireNonNull(wire);}
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("player carrier owner only");}
    private static boolean finite(double x,double y,double z){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z);}
    private static double x(AABB b){return (b.minX+b.maxX)/2;}
    private static double z(AABB b){return (b.minZ+b.maxZ)/2;}
    private static boolean near(double x,double y,double z,double xx,double yy,double zz,double tolerance){
        if(!finite(x,y,z)||!finite(xx,yy,zz))return false;
        double dx=x-xx,dy=y-yy,dz=z-zz;return dx*dx+dy*dy+dz*dz<=tolerance*tolerance;
    }
    static CarrierAckWindow.Frame observation(Frame f){return new CarrierAckWindow.Frame(f.session(),f.ticket(),f.sequence(),new CarrierAckWindow.Pose(f.armed(),f.x(),f.y(),f.z()));}
    private static CarrierAckWindow.Pose actual(ServerPlayer p){var b=p.getBoundingBox();return new CarrierAckWindow.Pose(p.isNoGravity(),x(b),b.minY,z(b));}
    private static boolean atFrame(ServerPlayer p,Frame f){var b=p.getBoundingBox();return near(x(b),b.minY,z(b),f.x(),f.y(),f.z(),SERVER_TOLERANCE);}
    private ServerPlayer rawBody(UUID id){
        if(!(runtime.level().getEntity(id) instanceof ServerPlayer p)||p.level()!=runtime.level()||!p.isAlive()||p.isRemoved())return null;
        return p;
    }
    ServerPlayer body(UUID id){
        owner();var p=rawBody(id);return !closed&&p!=null&&p.getVehicle()==null&&p.getPassengers().isEmpty()&&!p.isSpectator()&&!p.getAbilities().flying&&wire.available(p)?p:null;
    }
    private Session session(Ticket t){var s=sessions.get(t.person());return t.player()&&s!=null&&s.ticket==t.order()&&body(t.person())==s.body?s:null;}
    private boolean current(Ticket t){return runtime.root.lifts.ticket(t.person()).filter(t::equals).isPresent();}
    boolean ready(Ticket t,boolean armed){owner();var s=session(t);return s!=null&&s.pending!=null&&s.acknowledged&&s.pending.armed()==armed&&s.body.isNoGravity()==(armed||s.originalGravity)&&atFrame(s.body,s.pending);}
    boolean ready(Ticket t){owner();var s=session(t);return s!=null&&s.pending!=null&&ready(t,s.pending.armed());}
    UUID sessionId(Ticket t){owner();var s=session(t);return s==null?null:s.id;}
    /** Called only by the existing Post at a verified stationary supported body.
     * First sync is an observation at the actual pose, not a movement or ticket grant. */
    boolean synchronize(Ticket t,boolean arm,boolean safeToStart){
        owner();if(closed||!current(t))return false;var s=session(t);
        if(s==null){
            if(!safeToStart||sessions.containsKey(t.person())||sessions.size()>=MAX_SESSIONS)return false;
            var p=body(t.person());if(p==null||p.isNoGravity()||!p.onGround())return false;
            s=new Session(p,t.order());sessions.put(t.person(),s);publish(s,arm);return false;
        }
        if(!s.acknowledged){if(safeToStart&&!atFrame(s.body,s.pending))publish(s,arm);else retry(s);return false;}
        if(!atFrame(s.body,s.pending)){
            // Client/server drift is not authority to move a body. Resample ONLY at
            // a currently verified safe stationary position, never in mid-flight.
            if(safeToStart)publish(s,arm);return false;
        }
        if(s.pending.armed()!=arm){if(safeToStart)publish(s,arm);return false;}
        return ready(t,arm);
    }
    private void publish(Session s,boolean arm){
        var b=s.body.getBoundingBox();long seq=s.pending==null?1:Math.addExact(s.pending.sequence(),1);
        s.body.setNoGravity(arm||s.originalGravity);s.body.setDeltaMovement(0,0,0);
        s.pending=new Frame(s.id,s.ticket,seq,arm,x(b),b.minY,z(b));s.acknowledged=false;s.sentAt=runtime.posts();
        send(s);
        if(runtime.diagnostic()||Boolean.getBoolean("sbt.diagnostic.cadence"))System.out.println("SBT_PLAYER_FRAME post="+runtime.posts()+" player="+s.body.getUUID()+" "+s.pending);
    }
    private void send(Session s){try{wire.frame(s.body,s.pending);}catch(RuntimeException ex){System.err.println("SBT_PLAYER_WIRE_WAIT "+s.id+" seq="+s.pending.sequence()+" "+ex);}}
    private void retry(Session s){if(runtime.posts()-s.sentAt>=RETRY_POSTS){s.sentAt=runtime.posts();send(s);}}
    /** Authenticated packet sender is supplied by the actual server network context.
     * Packet coordinates are observation only, never a command to setPos. */
    public boolean acknowledge(ServerPlayer sender,Ack ack){
        owner();if(closed||sender==null||ack==null)return false;
        var s=sessions.get(sender.getUUID());if(s==null||s.body!=sender||body(sender.getUUID())!=sender||s.pending==null||s.acknowledged)return false;
        var f=s.pending;
        if(!f.session().equals(ack.session())||f.ticket()!=ack.ticket()||f.sequence()!=ack.sequence()||f.armed()!=ack.armed())return false;
        var expected=observation(f);var server=actual(sender);var client=new CarrierAckWindow.Pose(ack.armed(),ack.x(),ack.y(),ack.z());
        if(!CarrierAckWindow.dualMatch(expected,server,client)){
            if(runtime.diagnostic()||Boolean.getBoolean("sbt.diagnostic.cadence"))System.out.println("SBT_PLAYER_ACK_WAIT session="+f.session()+" ticket="+f.ticket()+" seq="+f.sequence()+" serverMatch="+CarrierAckWindow.serverMatches(expected,server)+" clientMatch="+CarrierAckWindow.clientMatches(expected,client)+" post="+runtime.posts()+" expected="+expected.pose()+" server="+server+" client="+client);
            return false;
        }
        s.acknowledged=true;if(runtime.diagnostic()||Boolean.getBoolean("sbt.diagnostic.cadence"))System.out.println("SBT_PLAYER_ACK post="+runtime.posts()+" player="+sender.getUUID()+" session="+f.session()+" ticket="+f.ticket()+" seq="+f.sequence()+" armed="+f.armed());return true;
    }
    /** Disposable same-column approach grant. Reaching it once must not cause a
     * player to walk backwards on the next Post just because the next cell is outside
     * the cab. The Fleet ticket and current target remain the only mandate. */
    CellKey destination(Ticket t,NativeLiftAccess.Target target,CellKey candidate,java.util.function.Predicate<CellKey> reached){
        owner();var s=session(t);if(s==null)return target.feet();
        if(!target.equals(s.goal)){s.goal=target;s.waypoint=candidate;}
        if(s.waypoint!=null&&reached.test(s.waypoint))s.waypoint=null;
        return s.waypoint==null?target.feet():s.waypoint;
    }
    /** Actual guided walk; caller has checked full swept cells/support/collision. */
    boolean walk(Ticket t,double dx,double dz){
        owner();var s=session(t);if(s==null||!ready(t,false)||!current(t)||!finite(dx,0,dz)||Math.abs(dx)+Math.abs(dz)>.126||dx!=0&&dz!=0)return false;
        var before=s.body.getBoundingBox();s.body.setDeltaMovement(0,0,0);s.body.move(MoverType.SELF,new Vec3(dx,0,dz));s.body.setDeltaMovement(0,0,0);
        var after=s.body.getBoundingBox();if(!near(x(before),before.minY,z(before),x(after),after.minY,z(after),.001)){publish(s,false);return true;}return false;
    }
    /** Establish actual vanilla contact on an already fully supported, stationary
     * registered egress. Never set onGround or use the support check as an EXIT receipt. */
    boolean settleLanding(Ticket t,double feetY){
        owner();var s=session(t);if(s==null||!current(t)||!ready(t,false)||!NativeCabinReadback.playerSupported(runtime,s.body,feetY))return false;
        if(s.body.onGround())return true;
        s.body.setDeltaMovement(0,0,0);s.body.move(MoverType.SELF,new Vec3(0,-.01,0));s.body.setDeltaMovement(0,0,0);
        if(!s.body.onGround()||!atFrame(s.body,s.pending)||!NativeCabinReadback.playerSupported(runtime,s.body,feetY))return false;
        // A new exact stationary frame also allows the client to observe contact.
        publish(s,false);return false;
    }
    /** Called after the real gateway has verified the entire translated deck/body.
     * The next step and arrival are blocked until this exact frame is ACKed. */
    void translated(Ticket t){owner();var s=session(t);if(s==null||s.pending==null||!s.pending.armed())throw new IllegalStateException("player carrier session lost during effect");publish(s,true);}
    /** Only the existing Post retires obsolete observation sessions. A disconnect does
     * NOT cancel a Fleet ticket or release a physical reservation. Rebind only after a fresh receipt-derived supported-pose observation. */
    void retire(){owner();for(var id:List.copyOf(sessions.keySet())){
        var s=sessions.get(id);var t=runtime.root.lifts.ticket(id).orElse(null);
        if(t!=null&&t.player()&&t.order()==s.ticket&&rawBody(id)==s.body)continue;
        if(release(s))sessions.remove(id);
    }}
    private boolean release(Session s){
        s.body.setNoGravity(s.originalGravity);s.body.setDeltaMovement(0,0,0);
        if(rawBody(s.body.getUUID())!=s.body)return true;
        try{wire.release(s.body,s.id,s.ticket);return true;}catch(RuntimeException ex){System.err.println("SBT_PLAYER_RELEASE_WAIT "+s.id+" "+ex);return false;}
    }
    @Override public void close(){owner();if(!closed){for(var s:sessions.values())release(s);sessions.clear();closed=true;}}
}
