package com.simblocktower.k3;

import com.simblocktower.foundation.business.*;
import com.simblocktower.foundation.business.CashTypes.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.neoforge.ServerFoundationRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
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

/** K3 physical diagnostic batch. Reuses proven K2r4 lifecycle, session/export and async lane.
 * Intentionally NO production V authority. Independent real vanilla paths run first. The paired
 * room scenario compares strict rent settlement at the same actual logical due in distinct towers,
 * with explicit synthetic key/body/travel evidence; continuity is observed only, not a rent port.
 * Never a G-U0 pass, physical worker acceptance or product mod. */
@Mod("sbtk3probe")
public final class K3RoomProbe {
    private static final Path SESSION=Path.of("k3-session.token"),CLAIM=Path.of("k3-session.claimed"),READY=Path.of("k3-auto-exit.ready");
    private static final int X=1039,Z=1033,REMOTE=X+2048;
    private record Step(String label,BooleanSupplier run){}
    private final List<Step> steps=new ArrayList<>();
    private volatile ServerFoundationRuntime rt;private ServerLevel level;private ServerPlayer player;private MinecraftServer server;
    private Evidence log;private ObservedRentInputs inputs;private String session,startupError;
    private volatile K3IngressBatch ingress;private volatile K3DeferredTickCase delayedCase;private IndependentBatch delayedBatch;private volatile RegionPaletteObserver observer;private volatile K3RejoinTarget target;
    private K3RejoinTarget.Outcome rejoin;private K3OfficeFixture a,b;private OccurrenceObservation occurrence;
    private int warmup,joinWait,index,age,absentPosts;private long post,deferredReads;
    private boolean done,configured,ingressPassed,continuityPassed,rejoining,preFenceEdit,strictCompared,foreignPreserved;
    private boolean delayedPassed;private int emitted;private String lastCase="";
    public K3RoomProbe(IEventBus bus,ModContainer ignored){NeoForge.EVENT_BUS.register(this);}
    @SubscribeEvent public void start(ServerStartedEvent e){
        var s=e.getServer();if(!s.isSingleplayer())return;server=s;player=null;rt=null;log=null;session=null;startupError=null;steps.clear();
        warmup=joinWait=index=age=absentPosts=emitted=0;deferredReads=0;post=0;done=configured=ingressPassed=continuityPassed=rejoining=preFenceEdit=strictCompared=foreignPreserved=false;lastCase="";ingress=null;delayedCase=null;delayedBatch=null;delayedPassed=false;observer=null;target=null;rejoin=null;occurrence=null;a=b=null;inputs=null;
        try{
            session=UUID.fromString(Files.readString(SESSION).trim()).toString();Files.writeString(CLAIM,session,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
            var path=s.getWorldPath(LevelResource.ROOT).toRealPath();var saves=Path.of("saves").toRealPath();log=new Evidence(path,session);
            if(!saves.equals(path.getParent())||Files.exists(path.resolve("simblocktower")))throw new IllegalStateException("Use a NEW disposable world in this isolated test client");
            if(!s.overworld().getChunkSource().getGenerator().getClass().getSimpleName().toLowerCase(Locale.ROOT).contains("flat"))throw new IllegalStateException("Create a Creative Superflat world (any name)");
            level=s.overworld();rt=new ServerFoundationRuntime(s,i->false,real->{inputs=new ObservedRentInputs(real);return inputs;});
            log.write("START","fixture-only writes; strict rent only; G-U0=NOT_PASSED; no offscreen authority");
        }catch(Exception ex){startupError=ex.toString();ex.printStackTrace(System.err);}
    }
    @SubscribeEvent public void stop(ServerStoppingEvent e){if(server!=e.getServer())return;
        try{closeScopes("server stopping");if(rt!=null){rt.stop();log.write("STOP","journal drained");}}
        catch(Exception ex){if(log!=null)log.write("STOP_FAILED",ex.toString());ex.printStackTrace(System.err);}
        finally{rt=null;server=null;}
    }
    @SubscribeEvent public void load(ChunkEvent.Load e){signal(e,true);}
    @SubscribeEvent public void unload(ChunkEvent.Unload e){signal(e,false);}
    private void signal(ChunkEvent e,boolean load){var r=rt;if(r!=null&&e.getLevel() instanceof ServerLevel l){var p=e.getChunk().getPos();r.port.signal(l,p.x(),p.z());
        var i=ingress;if(i!=null)i.signal(l,p.x(),p.z(),load);var d=delayedCase;if(d!=null)d.signal(l,p.x(),p.z(),load);var o=observer;if(o!=null)o.signal(l,p.x(),p.z(),load);var t=target;if(t!=null)t.signal(l,p.x(),p.z(),load);}}
    @SubscribeEvent public void tick(ServerTickEvent.Post e){if(server!=e.getServer()||done)return;
        try{
            var ps=server.getPlayerList().getPlayers();if(ps.isEmpty()){if(++joinWait>2400)finish("INCOMPLETE_TIMEOUT","no player joined");return;}
            if(player==null)player=ps.getFirst();if(startupError!=null){finish("FAIL_START",startupError);return;}
            require(ps.size()==1&&player==ps.getFirst()&&player.isCreative()&&player.level()==level,"one unchanged Creative overworld player required");
            require(rt!=null,"runtime missing");rt.post();post=rt.posts()-1;require(rt.port.writes()==0,"unexpected product write");
            // Every normal Post even while a durable append is in flight; no journal projection reads here.
            observeWorld();
            if(!configured){if(warmup==0)say("Testet startar om 10 sekunder. Inget manuellt agerande kravs.");
                if(++warmup==200){say("Flyttar till testomradet.");move(X-5,(int)Math.floor(player.getY()),Z+32);}
                if(warmup<240||!rawPresent(X,Z)){if(warmup>2600)finish("INCOMPLETE_TIMEOUT","initial chunks unavailable");return;}
                configure();configured=true;
            }
            // K2r4 committed-read boundary: no projection reads during an outstanding append.
            if(rt.lane.metrics().inFlight()){deferredReads++;if(++age>4800)finish("INCOMPLETE_TIMEOUT","awaiting committed read at step "+index);return;}
            require(index<steps.size(),"test ended without terminal result");var s=steps.get(index);
            if(age++==0){log.write("STEP",s.label());if(!s.label().contains("verify cell")&&!s.label().contains("route node"))say("["+(index+1)+"/"+steps.size()+"] "+s.label());}
            if(s.run().getAsBoolean()){index++;age=0;}else if(age>4800)finish("INCOMPLETE_TIMEOUT",s.label());
        }catch(Exception ex){ex.printStackTrace(System.err);finish("FAIL","step="+(index+1)+"; "+ex);}
    }
    private boolean rawPresent(int x,int z){return level.getChunkSource().getChunkNow(x>>4,z>>4)!=null&&level.getChunkSource().getChunkNow((x+4)>>4,z>>4)!=null;}
    private void move(int x,int y,int z){player.teleportTo(x+.5,y+1,z+.5);}
    private void observeWorld(){
        var o=observer;if(o!=null){var status=o.sample(post);if(a.absent())absentPosts++;else if(!rejoining)absentPosts=0;
            if(status!=lastContinuity){lastContinuity=status;log.write("CONTINUITY",post+"; "+status+"; absentPosts="+absentPosts+"; queues="+o.lastQueueSample());}}
        var t=target;if(t==null)return;
        // Try one explicit foreign edit at the raw rejoin boundary, before the ordinary ticket is usable.
        // No forced load and no attempt if vanilla has not made the cell entity-ticking. This is a
        // scripted edit, NOT natural vanilla ingress or proof of pre-load closure.
        if(rejoining&&!preFenceEdit&&a.absent()==false&&rawPreFence()){
            a.foreignEdit();preFenceEdit=true;log.write("SCRIPTED_PREFENCE_EDIT","obsidian at exact target; ordinary qualification ticket unavailable; post="+post);
        }
        var result=t.post(post);if(result.isPresent()){rejoin=result.get();target=null;log.write("REJOIN",rejoin.verdict()+"; absentPosts="+rejoin.absentPosts()+"; initial="+rejoin.initial()+"; actual="+rejoin.actual());for(var row:rejoin.rows())log.write("REJOIN_ROW",row.toString());}
    }
    private RegionContinuity.Status lastContinuity;
    private boolean rawPreFence(){var c=a.layout.corridor();var p=new BlockPos(c.x(),c.y(),c.z());return level.getChunkSource().getChunkNow(c.x()>>4,c.z()>>4)!=null&&level.isPositionEntityTicking(p)&&rt.port.observe(c).availability()==WorldCellsPort.Availability.UNAVAILABLE;}
    private void configure(){
        int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,X,Z)+3;
        // Separate ingress fixtures are north of the two room sites; no shared palette target.
        int paletteBase=((y+31)>>4)<<4;int ingressZ=Z-112;
        action("move to independent vanilla ingress fixtures",()->move(X-5,paletteBase+13,ingressZ+48));
        step("wait for ingress anchor",()->rawPresent(X,ingressZ+48));
        action("start four independent exact-cell vanilla cases",()->ingress=new K3IngressBatch(level,(X+1)&~15,paletteBase,ingressZ));
        step("gravity, fluid, piston, explosion batch",this::runIngress);
        // Separate delayed-input case; it runs even when a local ingress case is red.
        int delayedX=X+128,delayedZ=Z+128;
        action("move to delayed vanilla tick fixture",()->move(delayedX-5,paletteBase+13,delayedZ-3));
        action("start independent delayed-input counterexample",()->{
            delayedCase=new K3DeferredTickCase(level,rt.port,delayedX,paletteBase+13,delayedZ,REMOTE+128,this::move);
            delayedBatch=new IndependentBatch(List.of(new IndependentBatch.Plan(delayedCase,400,20,2600)));
        });
        step("delayed tick loaded vs actual absent and rejoin",this::runDelayed);
        action("move to first office site",()->move(X-5,y,Z-3));
        a=new K3OfficeFixture(rt,level,X,y,Z,100);b=new K3OfficeFixture(rt,level,REMOTE,y,Z,200);
        a.enqueue(this,true);action("move to independent second tower",()->move(REMOTE-5,y,Z-3));b.enqueue(this,false);
        action("return to A for post-lease baseline",()->move(X-5,y,Z-3));
        step("A actual fully current room before baseline",()->a.readback.current(a.layout.profile().section()));
        action("capture non-authorizing physical baseline",this::capture);
        action("leave A and return to B",()->move(REMOTE-5,y,Z-3));
        step("80 consecutive absent Posts for A and actual current B",()->absentPosts>=80&&a.absent()&&b.readback.current(b.layout.profile().section()));
        command("advance both towers to exact same rent due",()->rt.root.calendar.planAdvance(K3OfficeFixture.FIRST_DUE,10000,false),v->require(v==K3OfficeFixture.FIRST_DUE,"exact due"));
        action("observe A exact due without granting any authority",this::inspectOccurrence);
        command("settle first ordinary due occurrence",this::settleNext,v->require(v.due().orElseThrow()==2000,"next due"));
        command("settle second ordinary due occurrence",this::settleNext,v->require(v.due().orElseThrow()==2000,"next due"));
        action("compare actual strict A and loaded B ledger",this::compare);
        action("return to A with target trace active",()->{rejoining=true;move(X-5,y,Z-3);});
        step("first actual rejoin readback and normal observation ticket",()->rejoin!=null&&a.ready());
        action("ordinary foreign edit if early window was unavailable",()->{if(!preFenceEdit){log.write("PREFENCE","NOT_RUN: no safe raw entity-ticking window before first readback");a.foreignEdit();}});
        step("preserve foreign edit, deny current room qualification",()->a.foreignPreserved()&&!a.readback.current(a.layout.profile().section()));
        action("strict pending and identities preserved after rejoin",this::finishRoom);
        action("final scoped diagnostic result",this::terminal);
    }
    private boolean runIngress(){var i=Objects.requireNonNull(ingress);var name=i.current().orElse("");if(!name.equals(lastCase)){lastCase=name;say("Vanilla case: "+name);}
        i.post(post,true);emitIngress(i);if(!i.done())return false;ingressPassed=i.passed();ingress=null;return true;}
    private void emitIngress(K3IngressBatch i){var outcomes=i.outcomes();while(emitted<outcomes.size()){var v=outcomes.get(emitted++);log.write("CASE",v.id()+"; "+v.status()+"; "+v.detail());for(var row:v.evidence())log.write("CASE_ROW",v.id()+"; "+row);}}
    private boolean runDelayed(){delayedBatch.post(post,true);if(!delayedBatch.done())return false;recordDelayed();return true;}
    private void recordDelayed(){for(var v:delayedBatch.outcomes()){log.write("CASE",v.id()+"; "+v.status()+"; "+v.detail());for(var row:v.evidence())log.write("CASE_ROW",v.id()+"; "+row);}delayedPassed=delayedBatch.passed();delayedCase=null;delayedBatch=null;}
    private void capture(){
        lastContinuity=null;observer=new RegionPaletteObserver(level,rt.port,a.readback);
        boolean captured=observer.capture(post);log.write("BASELINE",captured+"; profile="+a.layout.profile().section().id()+"; post="+post+"; queues="+observer.lastQueueSample()+"; logical fixture lease, no authority");
        if(captured)occurrence=observer.bind(rt.root,a.office(),inputs,post);
        // Independent exact target trace remains useful even when palette capture is refused.
        target=new K3RejoinTarget(level,rt.port,a.layout.corridor(),post,80);
    }
    private void inspectOccurrence(){
        require(a.absent()&&b.readback.current(b.layout.profile().section()),"paired physical preconditions lost");
        var result=occurrence==null?OccurrenceObservation.Result.CONTINUITY_UNKNOWN:occurrence.inspect(a.key(),0,K3OfficeFixture.FIRST_DUE,post);
        continuityPassed=result==OccurrenceObservation.Result.CLEAN_ABSENT_DIAGNOSTIC;
        log.write("OCCURRENCE",result+"; cursor="+rt.root.calendar.state().orElseThrow().cursor()+"; post="+post+"; absentPosts="+absentPosts+"; never authorization; input="+inputs.invalidReason());
    }
    private Transition<com.simblocktower.foundation.calendar.CalendarTimeline.Series> settleNext(){
        var root=rt.root;var next=root.calendar.next().orElseThrow();var f=next.id().equals(OfficeBook.rentSeries(a.room()))?a:b;
        require(next.id().equals(OfficeBook.rentSeries(f.room())),"unexpected agenda");require(a.absent()&&b.readback.current(b.layout.profile().section()),"paired physical state changed at settlement");
        // Real strict reducer only. No OccurrenceObservation output can enter a proof port.
        return root.cash.planDue(f.room(),next.generation(),s->f.readback.current(s),(o,p,d)->f.readback.current(f.layout.profile().section())?RevenueProof.QUALIFIED:RevenueProof.UNKNOWN);
    }
    private void compare(){var root=rt.root;var sa=root.cash.source(a.key()).orElseThrow();var sb=root.cash.source(b.key()).orElseThrow();var pending=root.cash.pending(new PendingKey(a.key(),0)).orElseThrow();
        require(a.absent()&&sa.earned()==0&&sa.nextPeriod()==1&&pending.due()==1000&&pending.amount()==1000&&sb.earned()==1000&&sb.nextPeriod()==1&&root.cash.pending(new PendingKey(b.key(),0)).isEmpty(),"strict rent oracle");
        require(root.calendar.state().orElseThrow().cursor()==1000,"comparison not at same due");strictCompared=true;
        log.write("PAIRED_STRICT","A="+a.room()+"; B="+b.room()+"; due=1000; A-earned=0; A-pending=1000; B-earned=1000; both period0; fixture-only key/body/travel; NOT_PARITY");
    }
    private void finishRoom(){var root=rt.root;require(root.cash.source(a.key()).orElseThrow().earned()==0&&root.cash.pending(new PendingKey(a.key(),0)).orElseThrow().due()==1000&&root.cash.source(b.key()).orElseThrow().earned()==1000,"rejoin invented revenue");
        require(a.office().phase()==OfficeBook.Phase.ACTIVE&&b.office().phase()==OfficeBook.Phase.ACTIVE&&rt.port.writes()==0&&a.foreignPreserved(),"identity/write oracle");foreignPreserved=true;
        log.write("FOREIGN_PRESERVED","both original office IDs active, A period0 pending, B period0 earned, zero product writes");}
    private void terminal(){boolean traceOk=rejoin!=null&&(preFenceEdit?rejoin.verdict()==RejoinMutationTrace.Verdict.WRITE_BEFORE_READBACK:rejoin.verdict()==RejoinMutationTrace.Verdict.UNCHANGED_NO_WRITE_OBSERVED||rejoin.verdict()==RejoinMutationTrace.Verdict.UNCHANGED_AFTER_ATTEMPT);
        boolean ok=ingressPassed&&delayedPassed&&continuityPassed&&strictCompared&&foreignPreserved&&traceOk;
        finish(ok?"PASS_K3_DIAGNOSTIC":"INCOMPLETE_K3_DIAGNOSTIC","ingress="+ingressPassed+"; delayedFalsifier="+delayedPassed+"; continuity="+continuityPassed+"; strict="+strictCompared+"; rejoin="+traceOk+"; scriptedPreFence="+preFenceEdit+"; foreign="+foreignPreserved+"; deferredReads="+deferredReads);}
    private void closeScopes(String why){var i=ingress;ingress=null;if(i!=null){i.abort(why);if(log!=null)emitIngress(i);}if(delayedBatch!=null){delayedBatch.abort(why);if(log!=null)recordDelayed();}var t=target;target=null;if(t!=null)t.close();observer=null;}
    private void finish(String status,String detail){if(done)return;done=true;
        try{closeScopes(detail);if(log!=null)log.write("COMPLETE",status+"; "+detail+"; G-U0=NOT_PASSED; physical NPC/key/work and certified materialization=NOT_RUN");
            say(status+": Minecraft stangs och exporteras automatiskt.");System.out.println("SBT K3 COMPLETE: "+status+"; "+detail);
            if(session!=null){var tmp=Path.of("k3-auto-exit.tmp");Files.writeString(tmp,session+"\n"+status+"\n",StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);try{Files.move(tmp,READY,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,READY);}}
            else say("Starttoken saknas. Stang Minecraft normalt sa att felloggen exporteras.");
        }catch(Exception ex){ex.printStackTrace(System.err);say("Exportmarkering misslyckades. Stang Minecraft normalt; launchern exporterar felloggen.");}}
    void step(String label,BooleanSupplier s){steps.add(new Step(label,s));}
    void action(String label,Runnable a){step(label,()->{a.run();return true;});}
    <V> void command(String label,Supplier<Transition<V>> plan,Consumer<V> verify){step(label,new BooleanSupplier(){AsyncCommandLane.Ticket<V> ticket;public boolean getAsBoolean(){if(ticket==null){ticket=rt.lane.submit(plan).orElseThrow();return false;}return switch(ticket.state()){case QUEUED,PERSISTING->false;case SUCCEEDED->{verify.accept(ticket.value());yield true;}default->throw new IllegalStateException(label+": "+ticket.state()+" "+ticket.reason());};}});}
    private static void require(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    private void say(String s){if(player!=null)player.sendSystemMessage(Component.literal("SBT K3: "+s));}
    private static final class Evidence{
        private final Path file;private final String run;
        Evidence(Path save,String run)throws java.io.IOException{this.run=run;var dir=Path.of("sbt-k3-evidence");Files.createDirectories(dir);file=dir.resolve("events-"+run+".tsv");write("SAVE",save.toString());}
        void write(String kind,String detail){try{Files.writeString(file,java.time.Instant.now()+"\t"+run+"\t"+kind+"\t"+detail.replace('\n',' ').replace('\r',' ').replace('\t',' ')+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(java.io.IOException ex){throw new IllegalStateException("evidence write failed",ex);}}
    }
}
