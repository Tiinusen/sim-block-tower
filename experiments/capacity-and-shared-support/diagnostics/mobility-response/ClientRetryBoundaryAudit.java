package com.simblocktower.neoforge;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import static com.simblocktower.neoforge.NativePlayerCarrier.*;
import static com.simblocktower.neoforge.PlayerCarrierNetwork.*;

/** Only original client callbacks and model collision stimuli. No fabricated ACK. */
public final class ClientRetryBoundaryAudit {
 static int checks;
 static void need(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static Frame f(UUID id,long seq,boolean arm,double x){return new Frame(id,1,seq,arm,x,64,.5);}
 static Ack ack(){return ((Observed)ClientPacketDistributor.last).ack();}
 static LocalPlayer body(){var p=new LocalPlayer();p.box=new AABB(.2,64,.2,.8,65.8,.8);Minecraft.getInstance().player=p;return p;}
 static double x(LocalPlayer p){return (p.box.minX+p.box.maxX)/2;}
 static void tick(PlayerCarrierClient handler){ClientPacketDistributor.last=null;handler.tick(new ClientTickEvent.Post());}
 static void initial(LocalPlayer p,UUID id){PlayerCarrierClient.follow(f(id,1,false,.5));need(ack().sequence()==1&&!p.isNoGravity(),"first observed pose");}
 public static void main(String[] args)throws Exception{
   PlayerCarrierClient.install();var constructor=PlayerCarrierClient.class.getDeclaredConstructor();constructor.setAccessible(true);var h=constructor.newInstance();
   var p=body();var id=UUID.randomUUID();initial(p,id);
   p.rejectMotion=true;PlayerCarrierClient.follow(f(id,2,true,1.5));need(ack().sequence()==2&&Math.abs(ack().x()-.5)<.001,"original collision observation");
   for(int i=0;i<8;i++){tick(h);need(ClientPacketDistributor.last instanceof Observed&&ack().sequence()==2&&Math.abs(ack().x()-.5)<.001&&p.isNoGravity(),"bounded collision retry must not fabricate target");}
   for(int i=0;i<4;i++){tick(h);need(ClientPacketDistributor.last==null&&Math.abs(x(p)-.5)<.001,"budget exhausted: no free extra move or ACK");}
   // Later ordinary server retransmission reauthorizes exactly the same payload.
   p.rejectMotion=false;PlayerCarrierClient.follow(f(id,2,true,1.5));need(Math.abs(ack().x()-1.5)<.001,"actual retransmission after cleared obstacle");
   tick(h);need(ClientPacketDistributor.last==null,"success clears local pending");
   PlayerCarrierClient.release(id,1);need(!p.isNoGravity(),"ordinary release");
   p=body();id=UUID.randomUUID();initial(p,id);p.rejectMotion=true;PlayerCarrierClient.follow(f(id,2,true,1.5));
   var saved=ack();PlayerCarrierClient.follow(f(id,2,true,.7));need(ack().equals(saved),"conflicting same sequence ignored");
   PlayerCarrierClient.follow(f(UUID.randomUUID(),3,true,.5));need(ack().equals(saved),"foreign session ignored");
   p.rejectMotion=false;tick(h);need(ack().sequence()==2&&Math.abs(ack().x()-1.5)<.001,"unchanged original retry still valid");
   PlayerCarrierClient.release(id,1);
   p=body();id=UUID.randomUUID();initial(p,id);p.rejectMotion=true;PlayerCarrierClient.follow(f(id,2,true,1.5));
   ClientPacketDistributor.last=null;PlayerCarrierClient.follow(f(id,3,true,3.5));need(ClientPacketDistributor.last==null,"unsafe newer frame cannot move or report");
   p.rejectMotion=false;tick(h);need(ClientPacketDistributor.last==null&&Math.abs(x(p)-.5)<.001,"newer frame cancels earlier retry");
   PlayerCarrierClient.follow(f(id,2,true,1.5));need(ClientPacketDistributor.last==null,"older retry cannot revive after supersession");
   PlayerCarrierClient.release(id,1);
   p=body();id=UUID.randomUUID();initial(p,id);p.rejectMotion=true;PlayerCarrierClient.follow(f(id,2,true,1.5));
   PlayerCarrierClient.follow(f(id,3,false,.5));need(ack().sequence()==3&&!p.isNoGravity(),"new unarmed frame supersedes prior armed retry");
   p.rejectMotion=false;tick(h);need(ClientPacketDistributor.last==null&&Math.abs(x(p)-.5)<.001,"no stale re-arm after unarmed frame");
   PlayerCarrierClient.release(id,1);
   p=body();id=UUID.randomUUID();initial(p,id);p.rejectMotion=true;PlayerCarrierClient.follow(f(id,2,true,1.5));PlayerCarrierClient.release(id,1);
   p.rejectMotion=false;tick(h);need(ClientPacketDistributor.last==null&&!p.isNoGravity()&&Math.abs(x(p)-.5)<.001,"release cancels retry");
   p=body();id=UUID.randomUUID();initial(p,id);p.rejectMotion=true;PlayerCarrierClient.follow(f(id,2,true,1.5));
   var fresh=body();p.rejectMotion=false;tick(h);need(ClientPacketDistributor.last==null&&!p.isNoGravity()&&Math.abs(x(fresh)-.5)<.001,"connection change clears old body retry");
   System.out.println("CLIENT_RETRY_BOUNDARY_PASS checks="+checks+" native=NOT_RUN");
 }
}
