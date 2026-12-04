package com.simblocktower.k2;

import com.simblocktower.foundation.OfficeProbeLayout;
import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.tower.TowerGeometry.*;
import com.simblocktower.foundation.tower.TowerRegistry.Actor;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.neoforge.ServerFoundationRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;

/** K2 prerequisite probe ONLY: real loaded office registration and real access failures.
 * Does not issue a certificate, create a physical lease, claim G-U0 parity or run a player test.
 * Fixture construction/edit/teleport commands are isolated here and never used by the product. */
@Mod("sbtroomprobe")
public final class RoomProbe {
    private static final String DIM="minecraft:overworld";
    private static final Path SESSION=Path.of("k2-session.token"), CLAIM=Path.of("k2-session.claimed"), READY=Path.of("k2-auto-exit.ready");
    private static final int X=1039,Z=1033,REMOTE=3080;
    private static UUID id(long n){return new UUID(0x5342544b32L,n);}
    private static final TowerId T=new TowerId(id(1));
    private record Step(String label,BooleanSupplier run){}
    private final List<Step> steps=new ArrayList<>();
    private volatile ServerFoundationRuntime rt;private ServerLevel level;private ServerPlayer player;private Evidence log;
    private SimulationDriver driver;private OfficeProbeLayout layout;private RoomVolumeReadback readback;private BlockState lower,upper;private CellKey origin;
    private boolean done,configured,requireAbsence;private int warmup,index,age,absentTicks,joinWait;private long absentStartCursor,deferredReads;
    private MinecraftServer server;private String session,startupError;
    public RoomProbe(IEventBus bus,ModContainer ignored){NeoForge.EVENT_BUS.register(this);}
    @SubscribeEvent public void start(ServerStartedEvent event){
        var s=event.getServer();if(!s.isSingleplayer())return;server=s;player=null;rt=null;log=null;session=null;startupError=null;
        done=configured=requireAbsence=false;warmup=index=age=absentTicks=joinWait=0;deferredReads=0;steps.clear();driver=null;
        try{
            session=UUID.fromString(Files.readString(SESSION).trim()).toString();
            // Launch protocol permits one world per empty, package-owned saves directory. No name dependence.
            Files.writeString(CLAIM,session,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            var path=s.getWorldPath(LevelResource.ROOT).toRealPath();var saves=Path.of("saves").toRealPath();
            log=new Evidence(path,session);
            if(!saves.equals(path.getParent())||Files.exists(path.resolve("simblocktower")))throw new IllegalStateException("Use a NEW disposable world in this isolated test client");
            if(!s.overworld().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("flat"))throw new IllegalStateException("Create a Creative Superflat world (any name)");
            level=s.overworld();rt=new ServerFoundationRuntime(s,i->false,real->real);log.write("START","fixture-only; no product world writes; G-U0 NOT_RUN");
        }catch(Exception ex){startupError=ex.toString();System.err.println("SBT K2 startup: "+ex);}
    }
    @SubscribeEvent public void stop(ServerStoppingEvent e){
        if(server!=e.getServer())return;var r=rt;
        try{if(r!=null){r.stop();log.write("STOP","journal drained");}}
        catch(Exception ex){if(log!=null)log.write("STOP_FAILED",ex.toString());System.err.println("SBT K2 stop: "+ex);}
        finally{rt=null;server=null;}
    }
    @SubscribeEvent public void load(ChunkEvent.Load e){signal(e);}
    @SubscribeEvent public void unload(ChunkEvent.Unload e){signal(e);}
    private void signal(ChunkEvent e){var r=rt;if(r!=null&&e.getLevel() instanceof ServerLevel l){var p=e.getChunk().getPos();r.port.signal(l,p.x(),p.z());}}
    @SubscribeEvent public void tick(ServerTickEvent.Post e){if(server!=e.getServer()||done)return;
        try{
            var ps=e.getServer().getPlayerList().getPlayers();if(ps.isEmpty()){if(++joinWait>2400)finish("INCOMPLETE_TIMEOUT","no player joined");return;}
            if(player==null)player=ps.getFirst();
            if(startupError!=null){finish("FAIL_START",startupError);return;}
            check(ps.size()==1&&player==ps.getFirst(),"fixture requires one unchanged player");
            check(player.isCreative()&&player.level()==level,"Create a new Creative Superflat world (any name)");
            var r=rt;check(r!=null,"runtime missing");r.post();if(driver!=null){var result=r.lastDriverResult().orElseThrow();check(result.state()!=SimulationDriver.State.HALTED&&result.state()!=SimulationDriver.State.UNANCHORED,"driver "+result);}
            if(!configured){
                if(warmup==0)say("Testet startar om 10 sekunder. Inget manuellt agerande kravs.");
                if(++warmup==200){say("Flyttar till testomradet och vantar pa chunks.");move(X-5,(int)Math.floor(player.getY()));}
                if(warmup<240||!homePresent()){if(warmup>2600)finish("INCOMPLETE_TIMEOUT","initial chunks unavailable");return;}
                configure();configured=true;say("Kontrollerar kontorsprofilen och registrerar byggceller.");
            }
            check(index<steps.size(),"test ended without terminal result");var step=steps.get(index);if(age++==0){log.write("STEP",step.label());announce(step.label());}
            // World absence and no-write checks do not read journal projections: inspect EVERY Post,
            // including Posts with an outstanding durable append. No change to the driver cadence.
            if(driver!=null){
                check(r.port.writes()==0,"unexpected product write");
                if(requireAbsence){check(r.port.actuallyAbsent(layout.doorLower())&&r.port.actuallyAbsent(layout.desk()),"absence lost");absentTicks++;}
                // The driver may have just begun a commit. Queued work alone does not make
                // committed projections unreadable. Never weaken JournalEngine.requireHealthy.
                if(r.lane.metrics().inFlight()){
                    deferredReads++;
                    if(age>2400)finish("INCOMPLETE_TIMEOUT",step.label()+"; awaiting committed observation");
                    return;
                }
            }
            if(step.run().getAsBoolean()){index++;age=0;}else if(age>2400)finish("INCOMPLETE_TIMEOUT",step.label());
        }catch(Exception ex){ex.printStackTrace(System.err);finish("FAIL","step="+(index+1)+"; "+ex); }
    }
    private void announce(String label){
        if(label.startsWith("verify actual prebuilt target")||label.startsWith("route node")||label.startsWith("route edge"))return;
        say("["+(index+1)+"/"+steps.size()+"] "+label);
    }
    private boolean homePresent(){return level.getChunkSource().getChunkNow(X>>4,Z>>4)!=null&&level.getChunkSource().getChunkNow((X+4)>>4,Z>>4)!=null;}
    private static BlockPos pos(CellKey c){return new BlockPos(c.x(),c.y(),c.z());}
    private void move(int x,int y){player.teleportTo(x+.5,y+1,Z-3+.5);}
    private void check(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    private void say(String s){if(player!=null)player.sendSystemMessage(Component.literal("SBT K2: "+s));}
    private void finish(String status,String detail){
        if(done)return;done=true;
        try{
            if(log!=null)log.write("COMPLETE",status+"; "+detail+"; G-U0=NOT_RUN; physical rent/lease/worker/other ingress=NOT_RUN");
            say(status+": "+detail+". Minecraft stangs och exporteras automatiskt.");
            System.out.println("SBT K2 COMPLETE: "+status+"; "+detail);
            if(session!=null){var tmp=Path.of("k2-auto-exit.tmp");Files.writeString(tmp,session+"\n"+status+"\n",StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);try{Files.move(tmp,READY,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,READY);}}
            else say("Starttoken saknas. Stang Minecraft normalt sa att felloggen exporteras.");
        }catch(Exception ex){System.err.println("SBT K2 terminal evidence error: "+ex);say("Exportmarkering misslyckades. Stang Minecraft normalt; launchern exporterar felloggen.");}
    }
    private void step(String label,BooleanSupplier s){steps.add(new Step(label,s));}
    private void action(String label,Runnable a){step(label,()->{a.run();return true;});}
    private <V> void command(String label,Supplier<Transition<V>> plan,Consumer<V> verify){step(label,new BooleanSupplier(){AsyncCommandLane.Ticket<V> ticket;public boolean getAsBoolean(){if(ticket==null){ticket=rt.lane.submit(plan).orElseThrow();return false;}return switch(ticket.state()){case QUEUED,PERSISTING->false;case SUCCEEDED->{verify.accept(ticket.value());yield true;}default->throw new IllegalStateException(label+": "+ticket.state()+" "+ticket.reason());};}});}
    private void configure(){
        int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,X,Z)+3;origin=new CellKey(DIM,X,y,Z);
        lower=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.WEST).setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER);
        upper=lower.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER);
        layout=OfficeProbeLayout.create(T,id(4),id(5),origin,"foreign:"+lower,"foreign:"+upper);
        readback=new RoomVolumeReadback(layout.profile(),rt.root.builds,rt.root.routes,rt.root.world,rt.port);
        for(var c:readback.expected().keySet())rt.port.watch(c);
        step("all declared cells current ENTITY_TICKING before fixture setup",()->readback.expected().keySet().stream().allMatch(c->rt.port.observe(c).availability()==WorldCellsPort.Availability.ENTITY_TICKING));
        action("fresh empty volume, explicit fixture construction",this::createFixture);
        step("exact fixture fingerprint readback",()->readback.expected().entrySet().stream().allMatch(e->matches(e.getKey(),e.getValue())));
        domainSetup();
        action("loaded full volume match before commission",()->check(readback.current(layout.profile().section()),"loaded room profile does not match"));
        action("scripted real door state edit (not player-interaction acceptance)",()->editDoor(true));
        action("open door exact-state limitation",()->{check(!readback.current(layout.profile().section()),"open door must not satisfy exact-state profile");log.write("DOOR_DYNAMIC_LIMITATION","open state differs; product functional state rule unresolved");editDoor(false);});
        step("door closed, current readback restored",()->readback.current(layout.profile().section()));
        ingressAndRejoin();
    }
    private void createFixture(){
        for(var c:readback.expected().keySet())check(matches(c,"air"),"fixture volume not empty: "+c);
        // All writes here are disposable fixture setup; production port denies every write.
        for(var e:readback.expected().entrySet())if(e.getValue().equals("stone"))set(e.getKey(),Blocks.STONE_BRICKS.defaultBlockState());
        set(layout.desk(),Blocks.IRON_BLOCK.defaultBlockState());
        // Place both halves without intermediate neighbor update, then normal updates on upper half.
        set(layout.doorLower(),lower,2);set(layout.doorUpper(),upper,3);
        log.write("FIXTURE","80 plan cells + 172 read-only external cells, two chunks; fixture writes only");
    }
    private void set(CellKey c,BlockState b){set(c,b,3);}
    private void set(CellKey c,BlockState b,int flags){check(level.getChunkSource().getChunkNow(c.x()>>4,c.z()>>4)!=null,"fixture write would load chunk");if(!level.getBlockState(pos(c)).equals(b))check(level.setBlock(pos(c),b,flags),"fixture edit rejected: "+c);}
    private boolean matches(CellKey c,String f){var o=rt.port.observe(c);return o.availability()==WorldCellsPort.Availability.ENTITY_TICKING&&f.equals(o.fingerprint());}
    private void editDoor(boolean open){set(layout.doorLower(),lower.setValue(DoorBlock.OPEN,open),2);set(layout.doorUpper(),upper.setValue(DoorBlock.OPEN,open),3);}
    private void domainSetup(){
        var host=new Actor(id(2),true);var member=new Actor(id(3),false);var root=rt.root;var s=layout.profile().section();
        command("issue fixture Core",()->root.towers.planIssue(host,T.value(),member.player()),v->check(v,"issue"));
        var p=new Placement(new CellKey(DIM,X-1,origin.y(),Z-1),Facing.NORTH,new Template(20,10,5,10),new HeightLimits(level.getMinY(),320));
        command("place fixture Core",()->root.towers.planPlace(member,T.value(),0,"K2 Office",p),v->check(v,"place"));
        command("start with actual ordinary day-time observation",()->root.towers.planStart(host,ServerFoundationRuntime.ordinaryDayTime(level)),v->check(v,"start"));
        for(var n:layout.profile().nodes())command("route node "+n.id(),()->root.routes.planNode(n),v->check(v,"node"));
        for(var edge:layout.profile().edges())command("route edge "+edge.id(),()->root.routes.planEdge(edge),v->check(v,"edge"));
        command("declare actual build plan",()->root.builds.planRegister(s),v->check(v.pending()==80,"plan count"));
        for(var spec:s.specs())verifyCell(spec);
        command("declare ordinary Office commission intent",()->root.commissioning.planDeclare(RoomCommissioning.Intent.office(layout.office())),v->check(v.phase()==RoomCommissioning.Phase.WAITING,"intent"));
    }
    private void verifyCell(BuildPlanRegistry.Spec spec){step("verify actual prebuilt target "+spec.cell(),new BooleanSupplier(){BuildAssignments.Token token;AsyncCommandLane.Ticket<CellWorkDriver.Step> ticket;public boolean getAsBoolean(){
        var root=rt.root;var s=layout.profile().section();if(token==null)token=root.buildAssignments.assign(id(8),T,s.id(),spec.cell(),10000).orElseThrow();
        if(ticket==null){ticket=rt.lane.submit(()->root.buildExecutor.planStep(token,rt.port,(w,o)->w.cell().equals(spec.cell())&&w.target().equals(o.fingerprint())?CellWorkDriver.Access.ALLOW:CellWorkDriver.Access.DENY)).orElseThrow();return false;}
        if(ticket.state()==AsyncCommandLane.State.QUEUED||ticket.state()==AsyncCommandLane.State.PERSISTING)return false;
        check(ticket.state()==AsyncCommandLane.State.SUCCEEDED,"cell verification command "+ticket.state());var result=ticket.value();ticket=null;
        check(result.status()==CellWorkDriver.Status.PROGRESS||result.status()==CellWorkDriver.Status.VERIFIED,"cell proof "+result);return result.status()==CellWorkDriver.Status.VERIFIED;
    }});}
    private void ingressAndRejoin(){
        var root=rt.root;var s=layout.profile().section();var c=layout.corridor();var sand=new CellKey(DIM,c.x(),c.y()+3,c.z());
        action("natural falling sand source over external access path",()->set(sand,Blocks.SAND.defaultBlockState()));
        step("actual vanilla falling sand at corridor anchor",()->level.getBlockState(pos(c)).is(Blocks.SAND));
        action("section intact but external access obstructed",()->{check(root.builds.physicallyCurrent(s.id(),rt.port),"section changed unexpectedly");check(readback.check(s).status()==RoomVolumeReadback.Status.FINGERPRINT_CHANGED,"ingress not rejected");log.write("INGRESS","real sand in declared external corridor, ordinary section readback still matches");});
        command("actual commission refused with blocked access",()->root.commissioning.planStep(s.id(),rt.port,readback),v->check(!v.progressed()&&root.offices.office(layout.office().room()).isEmpty(),"incorrect commission"));
        action("fixture-only removal of witnessed sand, then leave before enabling driver",()->{check(level.getBlockState(pos(c)).is(Blocks.SAND),"witnessed sand gone");set(c,Blocks.AIR.defaultBlockState());move(REMOTE,origin.y());});
        step("80 consecutive Posts with both actual room chunks absent",()->{boolean absent=rt.port.actuallyAbsent(layout.doorLower())&&rt.port.actuallyAbsent(layout.desk());absentTicks=absent?absentTicks+1:0;return absentTicks>=80;});
        action("install real driver, no synthetic lease, arrival or revenue proof",()->{absentStartCursor=root.calendar.state().orElseThrow().cursor();driver=root.driver(new SimulationDriver.Ports(readback,(o,p,d)->CashTypes.RevenueProof.UNKNOWN,(p,n)->false,(p,t)->false,rt.port,1),Set.of(Mode.WALK),128);rt.enableDriverPosts(()->ServerFoundationRuntime.ordinaryDayTime(level),128);absentTicks=0;requireAbsence=true;});
        step("driver runs while both room chunks absent, office remains waiting",()->{
            check(root.offices.office(layout.office().room()).isEmpty()&&rt.port.writes()==0,"unobserved registration/write");
            return absentTicks>=100&&driver.commissionMetrics().attempts()>0&&root.calendar.state().orElseThrow().cursor()>absentStartCursor;});
        action("record actual absence then return fixture player",()->{check(root.offices.office(layout.office().room()).isEmpty(),"unobserved registration before rejoin");log.write("ABSENT","both chunks absent, driver active, logical cursor="+root.calendar.state().orElseThrow().cursor()+", commission attempts="+driver.commissionMetrics().attempts()+", absent posts="+absentTicks+", deferred projection reads="+deferredReads+", no office or world writes; SAFE_PENDING_NOT_PARITY");requireAbsence=false;move(X-5,origin.y());});
        step("autonomous ordinary RoomCommissioning after real current rejoin",()->root.offices.office(layout.office().room()).isPresent()&&driver.commissionMetrics().commissioned()==1);
        action("registered room matches actual readback, no product writes",()->{check(readback.current(s)&&rt.port.writes()==0&&root.commissioning.view(s.id()).orElseThrow().phase()==RoomCommissioning.Phase.COMMISSIONED,"rejoin receipt");log.write("REGISTERED","actual office domain record, cursor="+root.calendar.state().orElseThrow().cursor()+", writes=0");});
        action("scripted legitimate post-registration foreign edit",()->set(c,Blocks.OBSIDIAN.defaultBlockState()));
        step("foreign edit visible to readback without deleting room identity",()->!readback.current(s)&&matches(c,"obsidian")&&root.offices.office(layout.office().room()).isPresent());
        action("final scoped result",()->{check(rt.port.writes()==0&&matches(c,"obsidian"),"foreign edit replayed or overwritten");finish("PASS_K2_SCOPED","actual room geometry/readback, external ingress, real absence, driver registration after rejoin; NOT G-U0 parity");});
    }
    private static final class Evidence{
        private final Path file;private final String run;
        Evidence(Path save,String run)throws java.io.IOException{this.run=run;var dir=Path.of("sbt-k2-evidence");Files.createDirectories(dir);file=dir.resolve("events-"+run+".tsv");write("SAVE",save.toString());}
        void write(String kind,String detail){try{Files.writeString(file,java.time.Instant.now()+"\t"+run+"\t"+kind+"\t"+detail.replace('\n',' ').replace('\r',' ').replace('\t',' ')+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(java.io.IOException ex){throw new IllegalStateException("evidence write failed",ex);}}
    }
}
