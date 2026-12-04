package com.simblocktower.transportprobe;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import com.simblocktower.neoforge.NativePlayerCarrier;
import com.simblocktower.neoforge.PlayerCarrierNetwork;

/** Start exactly as the launched mod does. No direct PlayerCarrierClient.install,
 * no injected ACK. Real registered callbacks/codecs with modeled packet transport. */
public final class TransportClientBootstrapAudit {
 static IEventBus bus(RegisterPayloadHandlersEvent event){return new IEventBus(){@Override public <T> void addListener(Consumer<T> listener){((Consumer<RegisterPayloadHandlersEvent>)(Consumer<?>)listener).accept(event);}};}
 public static void main(String[] args){
  boolean expect=Boolean.parseBoolean(args[0]);
  var event=new RegisterPayloadHandlersEvent();PlayerCarrierNetwork.register(bus(event),()->null);
  var p=new LocalPlayer();p.box=new AABB(.2,64,.2,.8,65.8,.8);Minecraft.getInstance().player=p;
  ClientPacketDistributor.last=null;
  TransportInputStress.pre(new ClientTickEvent.Pre());
  var f=new NativePlayerCarrier.Frame(UUID.randomUUID(),1,1,false,.5,64,.5);
  event.dispatchClient(new PlayerCarrierNetwork.Sync(f),p);
  var ack=ClientPacketDistributor.last;
  if(expect){if(!(ack instanceof PlayerCarrierNetwork.Observed o)||!o.ack().equals(new NativePlayerCarrier.Ack(f.session(),1,1,false,.5,64,.5)))throw new AssertionError("first frame did not traverse configured client endpoint; transport="+System.getProperty("sbt.test.transport")+" capacity="+System.getProperty("sbt.test.capacity"));}
  else if(ack!=null||p.isNoGravity())throw new AssertionError("scaffold scenario activated carrier");
  System.out.println("CLIENT_BOOTSTRAP_MODEL_PASS expected="+expect+" transport="+System.getProperty("sbt.test.transport")+" capacity="+System.getProperty("sbt.test.capacity")+"; native=NOT_RUN");
 }
}
