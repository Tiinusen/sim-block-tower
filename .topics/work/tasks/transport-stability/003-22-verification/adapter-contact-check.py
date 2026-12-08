"""Compile exact carrier adapters against EXPLICITLY SYNTHETIC API doubles.
Not a Minecraft/NeoForge API or collision test. Read actual prior journal only on a copy.
Usage: python adapter-contact-check.py FOUNDATION_CLASSES NEW_DISPOSABLE_DIR
"""
import pathlib, subprocess, sys, shutil
ROOT=pathlib.Path.cwd(); cp=pathlib.Path(sys.argv[1]).resolve(); work=pathlib.Path(sys.argv[2]).resolve(); work.mkdir(parents=True,exist_ok=False)
src=work/'stub'; dest=work/'classes';dest.mkdir()
def put(name,body):
    p=src.joinpath(*name.split('.')).with_suffix('.java');p.parent.mkdir(parents=True,exist_ok=True);p.write_text('package '+name.rsplit('.',1)[0]+';\n'+body+'\n');return p
put('net.minecraft.world.phys.AABB','''public class AABB { public final double minX,minY,minZ,maxX,maxY,maxZ; public AABB(double a,double b,double c,double d,double e,double f){minX=a;minY=b;minZ=c;maxX=d;maxY=e;maxZ=f;} }''')
put('net.minecraft.world.phys.Vec3','public record Vec3(double x,double y,double z){}')
put('net.minecraft.world.phys.Vec2','public class Vec2 {public static final Vec2 ZERO=new Vec2();}')
put('net.minecraft.world.entity.MoverType','public enum MoverType {SELF}')
put('net.minecraft.world.entity.player.Input','public record Input(boolean a,boolean b,boolean c,boolean d,boolean e,boolean f,boolean g){}')
put('com.simblocktower.neoforge.mixin.CarrierInputAccessor','public interface CarrierInputAccessor {void sbt$setMoveVector(net.minecraft.world.phys.Vec2 v);}')
put('net.minecraft.server.level.ServerPlayer','''import java.util.*;import net.minecraft.world.phys.*;import net.minecraft.world.entity.MoverType;
public class ServerPlayer {
public final UUID id;public final Level world;public double x=41.5,y=75,z=16.5;public boolean ground=true,supported=true,gravity=false,clear=true;public int moves;
public ServerPlayer(UUID id,Level world){this.id=id;this.world=world;world.players.put(id,this);}
public static class Level {public final Map<UUID,ServerPlayer> players=new HashMap<>();public ServerPlayer getEntity(UUID id){return players.get(id);}public boolean noCollision(ServerPlayer p,AABB b){return p.clear&&(!p.supported||b.minY>=75-.000001);}}
public UUID getUUID(){return id;}public Level level(){return world;}public boolean isAlive(){return true;}public boolean isRemoved(){return false;}public Object getVehicle(){return null;}public List<Object> getPassengers(){return List.of();}public boolean isSpectator(){return false;}public static class Abilities{public boolean flying;}public Abilities getAbilities(){return new Abilities();}
public AABB getBoundingBox(){return new AABB(x-.3,y,z-.3,x+.3,y+1.8,z+.3);}public boolean onGround(){return ground;}public boolean isNoGravity(){return gravity;}public void setNoGravity(boolean v){gravity=v;}public void setDeltaMovement(double a,double b,double c){}
public void move(MoverType kind,Vec3 v){moves++;if(v.y()<0&&supported&&y+v.y()<75){y=75;ground=true;}else{y+=v.y();if(v.y()!=0)ground=false;}x+=v.x();z+=v.z();}
}''')
put('net.minecraft.client.player.LocalPlayer','''import java.util.*;import net.minecraft.server.level.ServerPlayer;import net.minecraft.world.phys.Vec2;import net.minecraft.world.entity.player.Input;import com.simblocktower.neoforge.mixin.CarrierInputAccessor;
public class LocalPlayer extends ServerPlayer {public LocalPlayer(UUID id,Level w){super(id,w);}public final FakeInput input=new FakeInput();public static class FakeInput implements CarrierInputAccessor{public Input keyPresses;public void sbt$setMoveVector(Vec2 v){}}}''')
put('net.minecraft.client.Minecraft','public class Minecraft {private static final Minecraft INSTANCE=new Minecraft();public static Minecraft getInstance(){return INSTANCE;}public net.minecraft.client.player.LocalPlayer player;}')
put('net.neoforged.bus.api.SubscribeEvent','public @interface SubscribeEvent {}')
put('net.neoforged.bus.api.IEventBus','public interface IEventBus {<T> void addListener(java.util.function.Consumer<T> c);}')
put('net.neoforged.neoforge.client.event.ClientTickEvent','public class ClientTickEvent {public static class Post{}}')
put('net.neoforged.neoforge.client.event.MovementInputUpdateEvent','public class MovementInputUpdateEvent {public Object getEntity(){return null;}public net.minecraft.client.player.LocalPlayer.FakeInput getInput(){return null;}}')
put('net.neoforged.neoforge.common.NeoForge','public class NeoForge {public static final Bus EVENT_BUS=new Bus();public static class Bus {public Object listener;public void register(Object x){listener=x;}}}')
put('net.neoforged.neoforge.client.network.ClientPacketDistributor','public class ClientPacketDistributor {public static Object last;public static void sendToServer(Object x){last=x;}}')
put('net.neoforged.neoforge.network.PacketDistributor','public class PacketDistributor {public static void sendToPlayer(net.minecraft.server.level.ServerPlayer p,Object x){}}')
put('net.minecraft.resources.Identifier','public record Identifier(String ns,String path){public static Identifier fromNamespaceAndPath(String n,String p){return new Identifier(n,p);}}')
put('net.minecraft.network.protocol.common.custom.CustomPacketPayload','public interface CustomPacketPayload {record Type<T>(net.minecraft.resources.Identifier id){} Type<? extends CustomPacketPayload> type();}')
put('net.minecraft.network.RegistryFriendlyByteBuf','''public class RegistryFriendlyByteBuf {public final java.nio.ByteBuffer b=java.nio.ByteBuffer.allocate(128);public void writeLong(long v){b.putLong(v);}public long readLong(){return b.getLong();}public void writeDouble(double v){b.putDouble(v);}public double readDouble(){return b.getDouble();}public void writeByte(int v){b.put((byte)v);}public byte readByte(){return b.get();}public void flip(){b.flip();}}''')
put('net.minecraft.network.codec.StreamCodec','''public record StreamCodec<B,V>(java.util.function.BiConsumer<B,V> writer,java.util.function.Function<B,V> reader){public static <B,V> StreamCodec<B,V> of(java.util.function.BiConsumer<B,V> w,java.util.function.Function<B,V> r){return new StreamCodec<>(w,r);}public void encode(B b,V v){writer.accept(b,v);}public V decode(B b){return reader.apply(b);}}''')
put('net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent','''import java.util.function.*;import net.minecraft.network.codec.*;import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;public class RegisterPayloadHandlersEvent {public String version;public RegisterPayloadHandlersEvent registrar(String v){version=v;return this;}public record Context(Object player){}public <B,V> RegisterPayloadHandlersEvent playToServer(Type<V> t,StreamCodec<B,V> c,BiConsumer<V,Context> f){return this;}public <B,V> RegisterPayloadHandlersEvent playToClient(Type<V> t,StreamCodec<B,V> c,BiConsumer<V,Context> f){return this;}}''')
put('com.simblocktower.neoforge.ServerFoundationRuntime','''import com.simblocktower.foundation.SimulationRoot;import net.minecraft.server.level.ServerPlayer.Level;public class ServerFoundationRuntime {final SimulationRoot root;final Level level=new Level();long post;ServerFoundationRuntime(SimulationRoot root){this.root=root;}Level level(){return level;}long posts(){return post;}boolean diagnostic(){return false;}}''')
put('com.simblocktower.neoforge.NativeCabinReadback','public class NativeCabinReadback {static boolean playerSupported(ServerFoundationRuntime r,net.minecraft.server.level.ServerPlayer p,double y){return p.supported&&p.clear&&Math.abs(p.y-y)<=.001;}}')
put('com.simblocktower.neoforge.NativeLiftAccess','public class NativeLiftAccess {record Target(com.simblocktower.foundation.core.Ids.CellKey feet){}}')
put('com.simblocktower.neoforge.AdapterContactCheck','''import java.util.*;import java.nio.file.*;import java.util.random.RandomGenerator;import com.simblocktower.foundation.*;import com.simblocktower.foundation.journal.*;import net.minecraft.server.level.ServerPlayer;import net.minecraft.client.player.LocalPlayer;import net.minecraft.client.Minecraft;import net.neoforged.neoforge.client.network.ClientPacketDistributor;import net.neoforged.neoforge.client.event.ClientTickEvent;import net.neoforged.neoforge.common.NeoForge;import net.minecraft.network.RegistryFriendlyByteBuf;import static com.simblocktower.neoforge.NativePlayerCarrier.*;
public class AdapterContactCheck {
static int checks;static void ok(boolean b,String why){if(!b)throw new AssertionError(why);System.out.println("PASS "+(++checks)+" "+why);}
static class Bus implements Wire {Frame frame;boolean release;public boolean available(ServerPlayer p){return true;}public void frame(ServerPlayer p,Frame f){frame=f;}public void release(ServerPlayer p,UUID id,long ticket){release=true;PlayerCarrierClient.release(id,ticket);}}
static Ack observe(Frame f){PlayerCarrierClient.follow(f);return ((PlayerCarrierNetwork.Observed)ClientPacketDistributor.last).ack();}
static Ack tick(){((PlayerCarrierClient)NeoForge.EVENT_BUS.listener).tick(new ClientTickEvent.Post());return ((PlayerCarrierNetwork.Observed)ClientPacketDistributor.last).ack();}
static UUID id(String s){return UUID.fromString(s);}public static void main(String[] args)throws Exception{
var save=id("2db18295-4b0b-4ca3-b0f6-10c37da3383b");var seal=new SaveIdentity.WorldBoundary(save,id("049c1b94-045f-46f3-a26c-33a0ba8e1b84"),7307,"e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
try(var root=new SimulationRoot(new FileJournal(Path.of(args[0])),RandomGenerator.getDefault(),null,new SimulationRoot.WorldStartup(save,Optional.of(seal),false))){
ok(root.saveIdentity.matchedStartupBoundary().filter(seal::equals).isPresent(),"exact restored prior native journal boundary, no native inference");var player=id("380df991-f603-344c-a090-369bad2a924a");var t=root.lifts.ticket(player).orElseThrow();ok(t.order()==3&&t.state().name().equals("RIDING"),"original unresolved ticket");
var rt=new ServerFoundationRuntime(root);var s=new ServerPlayer(player,rt.level);var c=new LocalPlayer(player,new ServerPlayer.Level());Minecraft.getInstance().player=c;PlayerCarrierClient.install();var wire=new Bus();
try(var carrier=new NativePlayerCarrier(rt,wire)){
ok(!carrier.synchronize(t,false,true),"first ordinary frame requests observation");var initial=wire.frame;var a=observe(initial);ok(!a.contact()&&carrier.acknowledge(s,a)&&carrier.ready(t,false),"actual adapter ordinary ACK");ok(!carrier.landingReady(t,75),"ordinary ACK cannot authorize EXIT");
s.ground=false;ok(!carrier.settleLanding(t,75)&&s.ground&&s.moves==1,"server requests actual synthetic collision contact before new terminal frame");var f=wire.frame;ok(f.landing()&&f.sequence()==initial.sequence()+1,"new terminal frame");ok(!carrier.acknowledge(s,a)&&!carrier.landingReady(t,75),"stale ordinary ACK rejected");
c.ground=false;c.supported=false;var denied=observe(f);ok(!denied.contact()&&!carrier.acknowledge(s,denied),"missing client support rejects terminal ACK");c.supported=true;var accepted=tick();ok(accepted.contact()&&c.ground&&c.moves==1,"matched position path actually samples synthetic collision contact");
s.ground=false;ok(!carrier.acknowledge(s,accepted),"client contact alone denied");s.supported=false;s.ground=true;ok(!carrier.acknowledge(s,accepted),"server ground flag without registered support denied");s.supported=true;s.ground=false;ok(!carrier.settleLanding(t,75)&&s.ground&&wire.frame.equals(f),"pending terminal frame can settle without replacing its own ACK");
var wrong=new Ack(UUID.randomUUID(),f.ticket(),f.sequence(),false,f.x(),f.y(),f.z(),true);ok(!carrier.acknowledge(s,wrong),"foreign session denied");ok(!carrier.acknowledge(new ServerPlayer(UUID.randomUUID(),rt.level),accepted),"foreign sender denied");ok(carrier.acknowledge(s,accepted)&&carrier.landingReady(t,75),"both current physical observations authorize terminal receipt");s.ground=false;ok(!carrier.landingReady(t,75)&&carrier.settleLanding(t,75),"contact must remain current, same frame can settle again");
s.x+=.125;ok(!carrier.landingReady(t,75)&&!carrier.settleLanding(t,75)&&wire.frame.sequence()==f.sequence()+1,"changed terminal pose invalidates old frame");ok(!carrier.acknowledge(s,accepted),"old contact ACK cannot complete new terminal frame");var next=observe(wire.frame);ok(next.contact()&&carrier.acknowledge(s,next),"client aligns to exact new terminal pose");
var b=new RegistryFriendlyByteBuf();PlayerCarrierNetwork.Sync.CODEC.encode(b,new PlayerCarrierNetwork.Sync(wire.frame));b.flip();ok(PlayerCarrierNetwork.Sync.CODEC.decode(b).frame().equals(wire.frame),"exact terminal frame codec roundtrip");b=new RegistryFriendlyByteBuf();PlayerCarrierNetwork.Observed.CODEC.encode(b,new PlayerCarrierNetwork.Observed(next));b.flip();ok(PlayerCarrierNetwork.Observed.CODEC.decode(b).ack().equals(next),"exact contact ACK codec roundtrip");
b=new RegistryFriendlyByteBuf();PlayerCarrierNetwork.Observed.CODEC.encode(b,new PlayerCarrierNetwork.Observed(next));b.b.put(57,(byte)2);b.flip();try{PlayerCarrierNetwork.Observed.CODEC.decode(b);throw new AssertionError("invalid contact flag accepted");}catch(IllegalArgumentException ex){ok(true,"noncanonical flag denied");}
carrier.close();ok(wire.release&&!c.gravity&&!s.gravity,"actual release restores gravity");
var newWire=new Bus();try(var rejoined=new NativePlayerCarrier(rt,newWire)){ok(!rejoined.synchronize(t,false,true)&&!newWire.frame.session().equals(f.session())&&!rejoined.acknowledge(s,next),"new adapter session rejects prior receipt");}
}}
System.out.println("ADAPTER_CONTACT_CHECKS="+checks+"; SYNTHETIC_API_AND_COLLISION_DOUBLES; NATIVE_NOT_RUN");}}
''')
# WorldStartup is nested in SaveIdentity in the actual Foundation source.
p=src/'com/simblocktower/neoforge/AdapterContactCheck.java';p.write_text(p.read_text().replace('new SimulationRoot.WorldStartup(','new SaveIdentity.WorldStartup(').replace('b.b.put(57,','b.b.put(57,'))
prod=ROOT/'src/main/java/com/simblocktower/neoforge'
subprocess.run(['javac','--release','21','-cp',str(cp),'-d',str(dest),*map(str,src.rglob('*.java')),*[str(prod/f) for f in ('NativePlayerCarrier.java','PlayerCarrierClient.java','PlayerCarrierNetwork.java')]],check=True)
original=ROOT/'.topics/work/tasks/transport-stability/003-20-verification/returned-material/client-2/foundation-v1.journal';before=original.read_bytes();copy=work/'copy.journal';shutil.copy2(original,copy)
subprocess.run(['java','-cp',str(dest)+__import__('os').pathsep+str(cp),'com.simblocktower.neoforge.AdapterContactCheck',str(copy)],check=True)
assert original.read_bytes()==before
