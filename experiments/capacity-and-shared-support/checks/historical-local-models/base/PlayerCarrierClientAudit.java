package com.simblocktower.neoforge;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.minecraft.world.entity.player.Input;
import static com.simblocktower.neoforge.NativePlayerCarrier.*;
import static com.simblocktower.neoforge.PlayerCarrierNetwork.*;
public final class PlayerCarrierClientAudit {
 static int checks;
 static void check(boolean b,String why){checks++;if(!b)throw new AssertionError(why);}
 static Ack ack(){return ((Observed)ClientPacketDistributor.last).ack();}
 static Frame frame(UUID id,long seq,boolean arm,double x){return new Frame(id,1,seq,arm,x,64,.5);}
 static <T> T round(net.minecraft.network.codec.StreamCodec<RegistryFriendlyByteBuf,T> codec,T value){var b=new RegistryFriendlyByteBuf();codec.encode(b,value);b.flip();return codec.decode(b);}
 public static void main(String[] args)throws Exception{
  var p=new LocalPlayer();p.box=new AABB(.2,64,.2,.8,65.8,.8);Minecraft.getInstance().player=p;PlayerCarrierClient.install();
  var constructor=PlayerCarrierClient.class.getDeclaredConstructor();constructor.setAccessible(true);var handler=constructor.newInstance();
  var id=UUID.randomUUID();var f=frame(id,1,false,.5);var initial=new Sync(f);
  check(round(Sync.CODEC,initial).equals(initial),"sync codec");var observed=new Observed(new Ack(id,1,1,false,.5,64,.5));check(round(Observed.CODEC,observed).equals(observed),"observed codec");var release=new Release(id,1);check(round(Release.CODEC,release).equals(release),"release codec");
  PlayerCarrierClient.follow(frame(id,1,true,3));check(ClientPacketDistributor.last==null&&!p.isNoGravity(),"unsafe initial displacement rejected");
  PlayerCarrierClient.follow(f);check(ack().equals(observed.ack()),"observed initial pose");var event=new MovementInputUpdateEvent(p);handler.input(event);check(event.getInput().keyPresses.equals(new Input(false,false,false,false,false,false,false)),"guided input suppressed");check(event.getInput().getMoveVector().equals(net.minecraft.world.phys.Vec2.ZERO),"actual input vector cleared");
  var before=ack();PlayerCarrierClient.follow(frame(UUID.randomUUID(),2,true,1.5));check(ack().equals(before),"foreign session ignored");
  p.rejectMotion=true;PlayerCarrierClient.follow(frame(id,2,true,1.5));check(p.isNoGravity()&&Math.abs(ack().x()-.5)<.001,"collision reports actual not target");
  p.rejectMotion=false;PlayerCarrierClient.follow(frame(id,2,true,1.5));check(Math.abs(ack().x()-1.5)<.001&&ack().sequence()==2,"same frame retry measures new result");
  before=ack();PlayerCarrierClient.follow(f);check(ack().equals(before),"stale sequence ignored");
  PlayerCarrierClient.release(UUID.randomUUID(),1);check(p.isNoGravity(),"wrong release ignored");PlayerCarrierClient.release(id,1);check(!p.isNoGravity(),"exact release restores gravity");
  event=new MovementInputUpdateEvent(p);handler.input(event);check(event.getInput().keyPresses.forward(),"normal input restored");check(!event.getInput().getMoveVector().equals(net.minecraft.world.phys.Vec2.ZERO),"normal movement vector restored");PlayerCarrierClient.follow(frame(id,3,true,1.5));check(!p.isNoGravity(),"retired session ignored");
  var q=new LocalPlayer();q.box=p.box;Minecraft.getInstance().player=q;var fresh=frame(UUID.randomUUID(),1,true,1.5);PlayerCarrierClient.follow(fresh);check(q.isNoGravity()&&ack().session().equals(fresh.session()),"new connection can observe same original ticket");
  System.out.println("PLAYER_CARRIER_CLIENT_API_DOUBLE_PASS checks="+checks+" actual_minecraft=NOT_RUN");
 }
}
