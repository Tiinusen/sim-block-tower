package com.simblocktower.neoforge;
import com.simblocktower.foundation.SimulationRoot;
import com.simblocktower.foundation.SimulationDriver;
import com.simblocktower.foundation.StationAccessAttachment;
import com.simblocktower.foundation.InitialShaftCommissioning;
import com.simblocktower.foundation.lift.InitialShaftGeometry;
import com.simblocktower.foundation.StationAccessCommissioning;
import com.simblocktower.foundation.lift.StationAccessProfile;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.world.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.storage.LevelResource;
import java.io.*;
import java.nio.file.*;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.LongSupplier;
import java.util.function.UnaryOperator;
/** One root per save, opened during lifecycle startup, not during a tick. */
public final class ServerFoundationRuntime {
    public final SimulationRoot root;public final AsyncCommandLane lane;public final NeoForgeCellPort port;public final Path saveRoot;
    private final WorldSaveMarker worldMarker;
    private final MinecraftServer server;private final Thread owner=Thread.currentThread();
    private long posts,maxPumpNanos;
    private StationAccessAttachment stationAttachment;
    private OrdinaryMobilityRuntime ordinary;
    private OrdinaryInitialCommissioning initialCommissioning;
    private NativeInitialShaftRegistration shaftRegistration;
    private RoomInputProducer roomProducer;private NativeStationPresence stationPresence;private NativeOfficeKeyCustody officeKeys;private NativeScaffoldAccess scaffoldAccess;private NativePlayerCarrier playerCarrier;
    private java.util.List<RoomInputProducer.Restore> initialRoomRestore=java.util.List.of();
    private LongSupplier dayTime;private long advanceBudget;private SimulationDriver.Result lastDriverResult;
    public ServerFoundationRuntime(MinecraftServer server,Predicate<MutationIntent> permission,UnaryOperator<JournalStore> instrumentation)throws IOException{
        this(server,permission,instrumentation,false);
    }
    /** Explicit native-world composition. Legacy journals cannot be silently claimed. */
    public static ServerFoundationRuntime openBound(MinecraftServer server,Predicate<MutationIntent> permission,UnaryOperator<JournalStore> instrumentation)throws IOException{
        return new ServerFoundationRuntime(server,permission,instrumentation,true);
    }
    public static ServerFoundationRuntime openOrdinary(MinecraftServer server,NativePlayerCarrier.Wire wire)throws IOException{
        Objects.requireNonNull(wire);var states=NativeLiftCallBlocks.states();var runtime=openBound(server,intent->false,store->store);
        runtime.port.installCallBlocks(states);runtime.ordinary=new OrdinaryMobilityRuntime(runtime,wire);return runtime;
    }
    private ServerFoundationRuntime(MinecraftServer server,Predicate<MutationIntent> permission,UnaryOperator<JournalStore> instrumentation,boolean bound)throws IOException{
        this.server=Objects.requireNonNull(server);saveRoot=server.getWorldPath(LevelResource.ROOT).toRealPath();
        if(!Files.isDirectory(saveRoot))throw new IOException("not a save root");
        var journalPath=saveRoot.resolve("simblocktower").resolve("foundation-v1.journal");
        var startup=bound?WorldSaveMarker.read(server.overworld()):null;
        var disk=new FileJournal(journalPath);JournalStore store;
        try{store=Objects.requireNonNull(instrumentation.apply(disk));}catch(RuntimeException e){disk.close();throw e;}
        root=startup==null?new SimulationRoot(store):new SimulationRoot(store,java.util.random.RandomGenerator.getDefault(),null,startup.identity());
        worldMarker=startup==null?null:startup.marker();try{if(startup!=null)startup.publish(server.overworld());}catch(RuntimeException ex){try{root.close();}catch(IOException close){ex.addSuppressed(close);}throw ex;}
        lane=root.enableRuntime(128);port=new NeoForgeCellPort(server.overworld(),root.chunks,i->(ordinary==null?permission.test(i):ordinary.permits(i))&&permitsOperationalProjection(i));
    }
    /** Actual command source supplies the player, never a UUID or role from client text. */
    public boolean startCommissioning(net.minecraft.server.level.ServerPlayer player,String declaration){
        checkOwner();if(ordinary==null||initialCommissioning!=null||root.hasRuntimeDriver()||stationAttachment!=null||stationPresence!=null||shaftRegistration!=null||!lane.idle())return false;
        var member=root.towers.membership(player.getUUID()).orElseThrow(()->new IllegalArgumentException("tower membership required"));
        var plan=com.simblocktower.foundation.InitialMobilityPlan.parse(member.tower(),declaration);
        initialCommissioning=new OrdinaryInitialCommissioning(this,player,plan);return true;
    }
    private void advanceOrdinary(){
        if(initialCommissioning!=null){initialCommissioning.advance();if(initialCommissioning.finished()){initialCommissioning.close();initialCommissioning=null;}return;}
        if(ordinary!=null)ordinary.advance();
    }
    boolean useLiftCall(net.minecraft.server.level.ServerPlayer player,net.minecraft.core.BlockPos pos){
        checkOwner();if(ordinary==null||player.level()!=level()||!player.isAlive())return false;
        var key=new com.simblocktower.foundation.core.Ids.CellKey("minecraft:overworld",pos.getX(),pos.getY(),pos.getZ());
        // Interaction is only a request. Native no-load readback and current owner
        // are checked again by the selection policy, not inferred from the event.
        var chunk=level().getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);if(chunk==null||!port.isCallBlock(chunk.getBlockState(pos)))return false;
        ordinary.openCall(player,key);return true;
    }
    void chooseLift(net.minecraft.server.level.ServerPlayer player,java.util.UUID nonce,java.util.UUID station){checkOwner();if(ordinary!=null)ordinary.chooseCall(player,nonce,station);}
    boolean mobilityCurrent(){checkOwner();return ordinary==null||ordinary.current();}
    boolean stationEffectsCurrent(){checkOwner();return ordinary==null||ordinary.stationsCurrent();}
    boolean walkCell(java.util.UUID person,long trip,int leg,com.simblocktower.foundation.core.Ids.CellKey cell){checkOwner();return ordinary==null||ordinary.walkCell(person,trip,leg,cell);}
    boolean anchorCell(java.util.UUID node,com.simblocktower.foundation.core.Ids.CellKey cell){checkOwner();return ordinary==null||ordinary.anchorCell(node,cell);}
    boolean diagnostic(){return ordinary==null;}
    Transition<WorldMutationGateway.Result> fleetGroup(CellGroup g,boolean recovery,CellGroup.Port port){
        checkOwner();if(ordinary!=null)return ordinary.group(g,recovery,port);
        return recovery?root.world.planReopenRestoredGroup(g,port):root.world.planGroupAdvance(g,port);
    }
    /** A historical operational receipt is not a new native permit. Any still-pending
     * original projection from it must pass the live barrier, including after boot/abort.
     * Ordinary construction and already closed physical effects retain their own paths. */
    private boolean permitsOperationalProjection(MutationIntent intent){
        var task=root.builds.claimAt(intent.cell()).orElse(null);
        if(task==null||root.commissioning.operationalReceipt(task.section()).isEmpty()||root.logicalBuilds.receipt(task.section(),intent.cell()).isEmpty())return true;
        var guard=RoomMaterializationBarrier.forLevel(server.overworld());return guard!=null&&guard.covers(new net.minecraft.core.BlockPos(intent.cell().x(),intent.cell().y(),intent.cell().z()));
    }
    /** Vanilla ordinary overworld clock; same registry/clock-manager read used by real A0 B2. */
    public static long ordinaryDayTime(ServerLevel level){
        var clock=level.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
        return level.clockManager().getInstance(clock).totalTicks();
    }
    /** Bound idle save only. Acquisition observes no blocks and does not force-load.
     * A future canonical initializer supplies the reviewed proposal or exact restored service. */
    public java.util.Optional<NativeInitialShaftRegistration> prepareInitialShaft(InitialShaftGeometry.Proposal proposal){
        checkStationPreparation();
        var commissioning=new InitialShaftCommissioning(root);
        var plan=commissioning.reviewedProposal(proposal).orElse(null);
        if(plan==null)return java.util.Optional.empty();
        shaftRegistration=new NativeInitialShaftRegistration(this,commissioning,plan);
        return java.util.Optional.of(shaftRegistration);
    }
    public void closeInitialShaft(){checkOwner();if(shaftRegistration!=null){var prior=shaftRegistration;shaftRegistration=null;prior.close();}}
    /** Bound idle save only. Acquisition observes no blocks and does not force-load. */
    public boolean prepareStationAccess(StationAccessProfile proposal){
        checkStationPreparation();
        stationAttachment=StationAccessAttachment.propose(root,lane,port,proposal,this::retainStationScope,posts).orElse(null);
        return stationAttachment!=null;
    }
    public boolean restoreStationAccess(java.util.UUID service){
        checkStationPreparation();
        stationAttachment=StationAccessAttachment.restore(root,lane,port,service,this::retainStationScope,posts).orElse(null);
        return stationAttachment!=null;
    }
    private void checkStationPreparation(){
        checkOwner();if(shaftRegistration!=null||stationAttachment!=null||stationPresence!=null||worldMarker==null||!lane.idle()||dayTime!=null||root.hasRuntimeDriver())throw new IllegalStateException("station preparation requires bound idle runtime before driver");
    }
    private StationAccessAttachment.Watch retainStationScope(java.util.Set<com.simblocktower.foundation.core.Ids.CellKey> cells){
        var lease=port.retainAll(cells);return lease::close;
    }
    public java.util.Optional<StationAccessCommissioning.ObservationPlan> currentStationPlan(){
        checkOwner();return stationAttachment==null?java.util.Optional.empty():stationAttachment.currentPlan();
    }
    /** Close only this preparation, not the durable station or any movement custody. */
    public void closeStationPreparation(){checkOwner();if(stationAttachment!=null){var prior=stationAttachment;stationAttachment=null;prior.close();}}
    /** Explicit native physical-station composition; no positive offscreen/custody proof. */
    public NativeStationPresence installStationPresence(java.util.Collection<com.simblocktower.foundation.business.RoomVolumeReadback.Profile> profiles){
        checkOwner();if(shaftRegistration!=null||stationPresence!=null||worldMarker==null||!lane.idle()||dayTime!=null)throw new IllegalStateException("station presence requires a bound idle runtime without an initial shaft observation");
        return stationPresence=new NativeStationPresence(this,profiles);
    }
    /** Loaded walking ports for the existing driver. No implicit offscreen or fleet permission. */
    public NativeMovementController installMovement(){
        checkOwner();if(stationPresence==null||!lane.idle()||dayTime!=null||root.hasRuntimeDriver())throw new IllegalStateException("movement requires idle station presence before driver");
        return stationPresence.installMovement();
    }
    /** Explicit loaded player transport candidate; install before lift access and driver. */
    public NativePlayerCarrier installPlayerCarrier(NativePlayerCarrier.Wire wire){
        checkOwner();if(playerCarrier!=null||stationPresence==null||!lane.idle()||dayTime!=null||root.hasRuntimeDriver())throw new IllegalStateException("player carrier requires idle movement before driver");
        stationPresence.movementController();return playerCarrier=new NativePlayerCarrier(this,wire);
    }
    NativePlayerCarrier playerCarrier(){checkOwner();return playerCarrier;}
    java.util.List<net.minecraft.server.level.ServerPlayer> onlinePlayers(){checkOwner();return server.getPlayerList().getPlayers();}
    /** Read-only cabin geometry/custody scope, closed by the caller. No implicit fleet activation. */
    public NativeCabinReadback openCabinReadback(java.util.UUID service,com.simblocktower.foundation.lift.CabinGeometry.Palette palette){
        checkOwner();if(stationPresence==null||!lane.idle())throw new IllegalStateException("cabin observation requires idle bound station presence");
        return new NativeCabinReadback(this,stationPresence,service,palette);
    }
    /** Explicit NPC-only step scope; caller owns closure. No ordinary Fleet activation. */
    public NativeCabinMotion openCabinMotion(java.util.UUID service,com.simblocktower.foundation.lift.CabinGeometry.Palette palette){
        checkOwner();if(stationPresence==null||!lane.idle())throw new IllegalStateException("carrier requires idle bound station presence");
        return new NativeCabinMotion(this,stationPresence,service,palette);
    }
    /** Explicit representative loaded station/custody scope, with existing movement
     * controller and Fleet ports. Caller owns closure; no default activation. */
    public NativeLiftAccess openLiftAccess(java.util.UUID service,com.simblocktower.foundation.lift.CabinGeometry.Palette palette,java.util.Collection<NativeLiftAccess.StationAccess> stations){
        checkOwner();if(stationPresence==null||!lane.idle()||dayTime!=null||root.hasRuntimeDriver())throw new IllegalStateException("lift access requires idle movement before driver");
        return new NativeLiftAccess(this,stationPresence,service,palette,stations);
    }
    /** Explicit grounded side-wall scope; no entry or implicit full shaft work authority. Caller owns closure. */
    public NativeShaftWorkAccess openShaftWorkAccess(java.util.UUID service,java.util.Collection<NativeShaftWorkAccess.Site> sites){
        checkOwner();if(stationPresence==null||!lane.idle()||dayTime!=null||root.hasRuntimeDriver())throw new IllegalStateException("shaft work requires idle movement before driver");
        return new NativeShaftWorkAccess(this,stationPresence,service,sites);
    }
    /** Loaded worksite span candidate. Registered no-collision block supplied by mod composition. */
    public NativeScaffoldAccess installScaffoldAccess(net.minecraft.world.level.block.state.BlockState support,java.util.Collection<NativeScaffoldAccess.Span> spans){
        checkOwner();if(scaffoldAccess!=null||stationPresence==null||!lane.idle()||dayTime!=null||root.hasRuntimeDriver())throw new IllegalStateException("scaffold access requires idle movement before driver");
        return scaffoldAccess=new NativeScaffoldAccess(this,stationPresence,support,spans);
    }
    /** Explicit candidate only. Registered product key item and server negotiation/GUI
     * composition are separate; legacy diagnostic paths are not implicitly upgraded. */
    public NativeOfficeKeyCustody installOfficeKeyCandidate(net.minecraft.world.item.Item carrier){
        checkOwner();if(officeKeys!=null||stationPresence==null||!lane.idle()||dayTime!=null)throw new IllegalStateException("key candidate requires bound idle station presence");
        return officeKeys=new NativeOfficeKeyCustody(this,stationPresence,carrier);
    }
    public boolean belongsTo(MinecraftServer candidate){return server==candidate;}
    /** Explicit integration seam, NOT automatic activation of unproven production profiles.
     * Caller must install the root's one driver with actual evidence ports first. FND remains lane-only. */
    public void enableDriverPosts(LongSupplier authoritativeOrdinaryDayTime,long budget){
        checkOwner();if(shaftRegistration!=null||dayTime!=null||!root.hasRuntimeDriver()||budget<1)throw new IllegalStateException("driver not configured or already bound");
        dayTime=Objects.requireNonNull(authoritativeOrdinaryDayTime);advanceBudget=budget;
    }
    /** One composition step binds the producer, inbox and resolver to this save's actual driver.
     * Invoke before driver posts, instead of separately installing a resolver or inbox. */
    public RoomInputProducer installRoomInputProducer(SimulationDriver driver,int capacity){return installRoomInputProducer(driver,capacity,null);}
    /** Explicit candidate composition. A new coverage observer is made for every durable
     * profile attachment including boot and reviewed replacement. No default grant. */
    public RoomInputProducer installRoomInputProducer(SimulationDriver driver,int capacity,RoomInputProducer.CoverageFactory coverage){
        checkOwner();if(roomProducer!=null||dayTime!=null||!lane.idle()||!root.ownsRuntimeDriver(driver))throw new IllegalStateException("producer requires own idle driver before runtime starts");
        var p=new RoomInputProducer(this,driver.enableOrderedRoomInputs(capacity),coverage);driver.installOfficeInputProfiles(p::profile);driver.installCommittedRoomMaintenance(p::committedMaintenance);roomProducer=p;initialRoomRestore=p.restoreBoundProfiles();return p;
    }
    ServerLevel level(){checkOwner();return server.overworld();}
    java.util.Map<String,String> matchedStoredEvidence(){checkOwner();return worldMarker!=null&&root.saveIdentity.matchedStartupBoundary().isPresent()?worldMarker.evidence():java.util.Map.of();}
    /** Candidate only, never default. Exact reviewed profiles, native save boundary and fresh
     * scoped acquisition all required. Install before ordinary clock Posts. */
    public void enableStoredRoomStartup(java.util.Set<String> reviewedProfiles){
        checkOwner();if(worldMarker==null||roomProducer==null||dayTime!=null)throw new IllegalStateException("bound native world and installed producer required");
        roomProducer.enableStoredStartup(reviewedProfiles);
    }
    /** Explicit opt-in before runtime start. Startup restore remains independent; newly
     * committed reviewed generations attach at the next idle Post, without default coverage. */
    public void enableLiveRoomProfileAttachment(){checkOwner();if(roomProducer==null||dayTime!=null)throw new IllegalStateException("requires installed producer before driver posts");roomProducer.enableLiveAttachment();}
    public java.util.List<RoomInputProducer.Restore> initialRoomRestore(){checkOwner();return initialRoomRestore;}
    public void post(){postObserved(()->{});}
    /** Owner-thread observation seam before any new command is planned at this Post.
     * Observer is read-only world instrumentation and must not read an uncommitted domain projection. */
    public void postObserved(Runnable observation){Objects.requireNonNull(observation);postWithObservation((ordinal,raw)->observation.run());}
    @FunctionalInterface public interface ClockObservation {void sample(long postOrdinal,long rawDayTick);}
    /** Same single authoritative clock observation is passed to the producer and runtime driver.
     * A caller may enqueue actual physical input via registered scopes, not supply an earlier time.
     * This seam does not register profiles, grant offscreen authority or scan the world. */
    public void postObservedAtClock(ClockObservation observation){checkOwner();if(dayTime==null)throw new IllegalStateException("clock observation requires configured driver");postWithObservation(observation);}
    private void postWithObservation(ClockObservation observation){
        checkOwner();long t=System.nanoTime();port.post();if(stationAttachment!=null)stationAttachment.post(posts+1);advanceOrdinary();var clock=dayTime;long raw=clock==null?0:clock.getAsLong();
        if(ordinary!=null&&clock!=null)ordinary.current();
        if(roomProducer!=null&&clock!=null&&(ordinary==null||!ordinary.revoked())){roomProducer.reconcileCommittedProfiles();roomProducer.post(raw);}
        Objects.requireNonNull(observation).sample(posts,raw);
        if(playerCarrier!=null&&root.healthy()&&!lane.metrics().inFlight()){playerCarrier.retire();stationPresence.movementController().advancePlayers(onlinePlayers());}
        if(clock==null||ordinary!=null&&ordinary.revoked())lane.pump();else {lastDriverResult=root.runtimePost(posts,raw,advanceBudget);if(ordinary!=null&&lastDriverResult.state()==SimulationDriver.State.HALTED)ordinary.halt();}
        if(stationPresence!=null){stationPresence.advanceInitialBody();stationPresence.advanceInitialDemand();}
        if(officeKeys!=null)officeKeys.advance();
        posts=Math.addExact(posts,1);maxPumpNanos=Math.max(maxPumpNanos,System.nanoTime()-t);
    }
    public java.util.Optional<SimulationDriver.Result> lastDriverResult(){checkOwner();return java.util.Optional.ofNullable(lastDriverResult);}
    public long posts(){return posts;} public long maxPumpNanos(){return maxPumpNanos;}
    private void checkOwner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("server owner only");}
    /** Shutdown lifecycle only. Cancel never-executed commands; drain already submitted append
     * without a world step. Publish native marker only after the final seal ACK. Vanilla's actual
     * subsequent native save is independent; a match at next startup is not chunk proof. */
    public void stop()throws IOException{
        checkOwner();if(initialCommissioning!=null){initialCommissioning.close();initialCommissioning=null;}if(ordinary!=null)ordinary.close();closeInitialShaft();closeStationPreparation();if(playerCarrier!=null)playerCarrier.close();if(officeKeys!=null)officeKeys.close();if(stationPresence!=null)stationPresence.close();if(scaffoldAccess!=null)scaffoldAccess.close();lane.cancelQueuedForShutdown();long deadline=System.nanoTime()+10_000_000_000L;drain(deadline);
        try{
            var evidence=worldMarker!=null&&roomProducer!=null&&root.healthy()?roomProducer.collectSealEvidence(Math.min(deadline-2_000_000_000L,System.nanoTime()+5_000_000_000L)):java.util.Map.<String,String>of();
            if(roomProducer!=null&&root.healthy())roomProducer.close();
            if(worldMarker!=null&&root.healthy()){
                var ticket=lane.sealWorldAfterDrain(root.saveIdentity,WorldSaveMarker.digest(evidence)).orElseThrow(()->new IOException("final world seal refused"));drain(deadline);
                if(ticket.state()!=AsyncCommandLane.State.SUCCEEDED||root.sequence()!=ticket.value().sequence())throw new IOException("final world seal not acknowledged: "+ticket.reason());
                worldMarker.seal(ticket.value(),evidence);
            }
        }finally{if(lane.idle())root.close();}
    }
    private void drain(long deadline)throws IOException{
        while(!lane.idle()){lane.pump();if(System.nanoTime()>deadline){lane.abandonAfterTimeout();throw new IOException("journal drain timed out; late ACK discarded, writer closes when I/O returns");}try{Thread.sleep(1);}catch(InterruptedException e){Thread.currentThread().interrupt();lane.abandonAfterTimeout();throw new IOException(e);}}
    }
}
