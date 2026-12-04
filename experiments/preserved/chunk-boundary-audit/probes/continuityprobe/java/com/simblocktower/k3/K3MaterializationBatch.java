package com.simblocktower.k3;

import com.simblocktower.foundation.construction.*;
import com.simblocktower.foundation.construction.BuildPlanRegistry.*;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.navigation.RouteNetwork.Mode;
import com.simblocktower.foundation.person.PersonRegistry.*;
import com.simblocktower.foundation.world.*;
import com.simblocktower.foundation.world.WorldCellsPort.*;
import com.simblocktower.neoforge.ServerFoundationRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import java.util.*;
import java.util.function.*;

/** Physical projection probe for two isolated static cells through the real logical-build owner.
 * Builder presence/work and purchase are explicitly fixture inputs. This is NOT a room-wide
 * construction certificate, general permission provider or operational offscreen commission. */
final class K3MaterializationBatch {
    private final ServerFoundationRuntime rt;private final ServerLevel level;private final K3ActualInputBatch.Move move;
    private final BiConsumer<String,String> log;private final JobFixture a,b;private MutationIntent allowed;
    K3MaterializationBatch(ServerFoundationRuntime rt,ServerLevel level,K3OfficeFixture a,K3OfficeFixture b,K3ActualInputBatch.Move move,BiConsumer<String,String> log){
        this.rt=rt;this.level=level;this.move=move;this.log=log;this.a=new JobFixture(a,"A");this.b=new JobFixture(b,"B");
    }
    boolean permits(MutationIntent i){return allowed!=null&&allowed.equals(i);}
    private static void require(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    private static CellKey offset(CellKey c,int x,int y,int z){return new CellKey(c.dimension(),c.x()+x,c.y()+y,c.z()+z);}
    private static BlockPos pos(CellKey c){return new BlockPos(c.x(),c.y(),c.z());}
    private static UUID derived(UUID id,String key){return UUID.nameUUIDFromBytes((id+"/K3-projection/"+key).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    private final class JobFixture {
        final K3OfficeFixture room;final String name;final CellKey target,support;final UUID builder,anchor;final Section section;final Map<CellKey,String> neighbors;final List<CellKey> chunks;
        WorksiteBook.Mandate mandate;LogicalBuildBook.Receipt receipt;boolean allowRestore;
        final WorksiteBook.SitePort site=new WorksiteBook.SitePort(){
            public Optional<UUID> candidate(Person p,Task task){return p.id().equals(builder)&&task.section().equals(section.id())?Optional.of(anchor):Optional.empty();}
            public boolean clear(Person p,WorksiteBook.Mandate m){return p.id().equals(builder)&&m.equals(mandate)&&p.body().state()==BodyState.NONE;}
        };
        final LogicalBuildBook.Proof proof=new LogicalBuildBook.Proof(){
            public boolean work(Person p,WorksiteBook.Mandate m,Task task,WorldMutationGateway.Cell baseline){return p.id().equals(builder)&&m.equals(mandate)&&task.section().equals(section.id())&&baseline.expected().equals("air")&&baseline.revision()==0&&absent();}
            public boolean rejoin(LogicalBuildBook.Receipt r,Task task,Observation o){return receipt!=null&&r.serial()==receipt.serial()&&task.section().equals(section.id())&&complete(o);}
            public boolean restored(LogicalBuildBook.Receipt r,Task task,Observation o){return allowRestore&&o.fingerprint().equals("air")&&rejoin(r,task,o);}
        };
        JobFixture(K3OfficeFixture room,String name){
            this.room=room;this.name=name;target=offset(room.origin,10,1,7);support=offset(target,0,-1,0);builder=derived(room.room(),"builder");anchor=room.extraNodes.get(4).id();
            section=new Section(derived(room.room(),"section"),room.tower,Kind.SHELL,Policy.STRICT,List.of(new Spec(target,"stone",List.of())));
            var cells=new LinkedHashMap<CellKey,String>();var anchors=new HashMap<ChunkObservationGate.Key,CellKey>();
            for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
                var c=offset(target,x,y,z);rt.port.watch(c);anchors.putIfAbsent(new ChunkObservationGate.Key(c.dimension(),c.x()>>4,c.z()>>4),c);
                if(!c.equals(target))cells.put(c,c.equals(support)?"stone":"air");
            }
            neighbors=Map.copyOf(cells);chunks=List.copyOf(anchors.values());
        }
        boolean absent(){return chunks.stream().allMatch(rt.port::actuallyAbsent);}
        boolean ready(){return rt.port.observe(target).availability()==Availability.ENTITY_TICKING&&neighbors.keySet().stream().allMatch(c->rt.port.observe(c).availability()==Availability.ENTITY_TICKING);}
        boolean state(String fp){var o=rt.port.observe(target);return o.availability()==Availability.ENTITY_TICKING&&o.fingerprint().equals(fp);}
        boolean complete(Observation targetObservation){
            if(targetObservation.availability()!=Availability.ENTITY_TICKING||!targetObservation.equals(rt.port.observe(target)))return false;
            var observations=new HashMap<CellKey,Observation>();for(var e:neighbors.entrySet()){
                var o=rt.port.observe(e.getKey());if(o.availability()!=Availability.ENTITY_TICKING||!o.fingerprint().equals(e.getValue()))return false;observations.put(e.getKey(),o);
            }
            return observations.entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey())))&&targetObservation.equals(rt.port.observe(target));
        }
        void fixtureSet(CellKey c,net.minecraft.world.level.block.state.BlockState value){
            require(rt.port.observe(c).availability()==Availability.ENTITY_TICKING&&level.getChunkSource().getChunkNow(c.x()>>4,c.z()>>4)!=null,"fixture unavailable");
            require(level.setBlock(pos(c),value,3),"fixture edit refused");
        }
        void setup(){require(state("air")&&neighbors.keySet().stream().allMatch(c->rt.port.observe(c).fingerprint().equals("air")),"projection fixture not fresh");fixtureSet(support,Blocks.STONE_BRICKS.defaultBlockState());require(complete(rt.port.observe(target)),"fixture dependencies not current");}
        void enqueueSetup(K3RoomProbe run){
            run.step(name+" projection volume loaded",this::ready);run.action(name+" prepare isolated static projection support",this::setup);
            run.command(name+" register fixture build task",()->rt.root.builds.planRegister(section),v->require(v.pending()==1,"fixture task missing"));
            run.command(name+" claim current physical air",()->rt.root.world.planClaim(target,room.tower,"air",rt.port),v->require(v.code()==WorldMutationGateway.Code.ACCEPTED,"claim not recorded"));
            run.command(name+" create fixture logical builder",()->rt.root.people.planCreate(builder,"K3 projection fixture builder",Depth.PERSISTENT,anchor),v->require(v.id().equals(builder),"builder identity"));
            run.command(name+" assign fixture builder job",()->rt.root.people.planEmployment(builder,rt.root.people.require(builder).revision(),new com.simblocktower.foundation.person.PersonRegistry.Job(Employment.TOWER,room.tower,"BUILDER")),v->require(v.job().tower().equals(room.tower),"job"));
            run.command(name+" ordinary worksite mandate",()->rt.root.worksites.planAssign(builder,room.tower,section.id(),target,anchor,Set.of(Mode.WALK),128,site),v->mandate=v);
        }
        void enqueueLogical(K3RoomProbe run){
            run.step(name+" actual absence before logical work",this::absent);
            run.command(name+" explicit fixture work proof through logical build owner",()->rt.root.logicalBuilds.planWork(mandate,rt.port,proof),v->{
                require(v.status()==CellWorkDriver.Status.PROGRESS,"logical receipt missing: "+v);receipt=rt.root.logicalBuilds.receipt(section.id(),target).orElseThrow();
                require(rt.root.builds.summary(section.id()).verified()==0&&rt.root.world.operation(operation()).isEmpty()&&absent(),"false physical completion during absence");
                log.accept("PROJECTION_LOGICAL",name+"; serial="+receipt.serial()+"; physicalVerified=0; actualAbsent=true; synthetic worker/payment");
            });
            run.command(name+" release logical worksite",()->rt.root.worksites.planRelease(mandate,site),v->require(v,"worksite not released"));
        }
        OperationId operation(){return rt.root.builds.task(section.id(),target).orElseThrow().work().operation();}
        Transition<CellWorkDriver.Step> project(boolean allow){
            require(receipt!=null,"logical receipt required");if(allow){var cell=rt.root.world.cellState(target).orElseThrow();if(cell.expected().equals("air"))allowed=new MutationIntent(operation(),room.tower,target,cell.revision(),"air","stone");}
            try{return rt.root.logicalBuilds.planProject(receipt.serial(),rt.port,proof);}finally{allowed=null;}
        }
        BooleanSupplier untilVerified(){return new BooleanSupplier(){AsyncCommandLane.Ticket<CellWorkDriver.Step> ticket;int steps;
            public boolean getAsBoolean(){if(ticket==null){require(++steps<=24,"bounded projection progression");ticket=rt.lane.submit(()->project(true)).orElseThrow();return false;}
                if(ticket.state()==AsyncCommandLane.State.QUEUED||ticket.state()==AsyncCommandLane.State.PERSISTING)return false;
                require(ticket.state()==AsyncCommandLane.State.SUCCEEDED,"projection command "+ticket.state()+" "+ticket.reason());var step=ticket.value();ticket=null;
                if(rt.root.logicalBuilds.receipt(section.id(),target).isEmpty()){require(state("stone")&&rt.root.builds.summary(section.id()).verified()==1&&rt.root.world.operation(operation()).orElseThrow().phase()==WorldMutationGateway.Phase.VERIFIED,"physical readback and original receipt closure");return true;}
                require(step.status()==CellWorkDriver.Status.PROGRESS||step.status()==CellWorkDriver.Status.VERIFIED,"projection stopped: "+step);return false;
            }};}
        void foreign(){require(state("air"),"unexpected pre-edit target");fixtureSet(target,Blocks.OBSIDIAN.defaultBlockState());}
        void restore(){require(state("obsidian"),"refuse to overwrite nonfixture block");fixtureSet(target,Blocks.AIR.defaultBlockState());allowRestore=true;}
    }
    private void go(JobFixture j){move.to(j.room.origin.x()-5,j.room.origin.y(),j.room.origin.z()-3);}
    void enqueue(K3RoomProbe run){
        run.action("move to B for projection fixture",()->go(b));b.enqueueSetup(run);
        run.action("leave B for A",()->go(a));b.enqueueLogical(run);a.enqueueSetup(run);
        run.action("leave A and return to B",()->go(b));a.enqueueLogical(run);
        run.step("B full physical projection dependencies",()->b.ready()&&b.complete(rt.port.observe(b.target)));
        run.step("B materialize through ordinary world gateway",b.untilVerified());
        run.action("B exactly one product write, A still absent",()->{require(rt.port.writes()==1&&a.absent(),"independent projection oracle");log.accept("PROJECTION_B_VERIFIED","one real product compare-write; A absent; B original receipt closed");});
        run.command("retry closed B receipt (no write)",()->b.project(false),v->require(v.status()==CellWorkDriver.Status.BLOCKED&&rt.port.writes()==1,"replayed terminal projection"));
        run.action("return to A for foreign conflict",()->go(a));run.step("A full dependencies before explicit foreign edit",()->a.ready()&&a.complete(rt.port.observe(a.target)));
        run.action("explicit physical foreign obsidian before first projection",a::foreign);
        run.command("A ordinary materialization detects foreign rejoin",()->a.project(false),v->{require(v.status()==CellWorkDriver.Status.BLOCKED&&rt.root.logicalBuilds.receipt(a.section.id(),a.target).orElseThrow().conflict()&&rt.root.world.cellState(a.target).orElseThrow().quarantined()&&a.state("obsidian")&&rt.port.writes()==1,"foreign conflict not preserved");log.accept("PROJECTION_A_CONFLICT","original receipt and foreign obsidian retained; no product write");});
        run.command("A repeat conflict (no write)",()->a.project(false),v->require(v.status()==CellWorkDriver.Status.BLOCKED&&a.state("obsidian")&&rt.port.writes()==1,"conflict replay changed world"));
        run.action("explicit fixture-only restoration of A air",a::restore);
        run.step("A fresh verified rejoin and original-receipt recovery",a.untilVerified());
        run.action("A original receipt closed after one product write",()->{require(rt.port.writes()==2&&rt.root.logicalBuilds.activeCount()==0,"projection totals");log.accept("PROJECTION_A_RECOVERED","explicit fixture restoration; original receipt closed; total two product writes");});
        run.command("retry closed A receipt",()->a.project(false),v->require(v.status()==CellWorkDriver.Status.BLOCKED&&rt.port.writes()==2,"duplicate write"));
        run.action("return to B for final physical readback",()->go(b));run.step("B persisted physical target",()->b.ready()&&b.state("stone"));
        run.action("validate physical projection sequence",()->{require(rt.port.writes()==2&&rt.root.builds.summary(a.section.id()).verified()==1&&rt.root.builds.summary(b.section.id()).verified()==1,"final scope");log.accept("PROJECTION_SEQUENCE","two logical receipts, two exact product writes, conflict preserved before explicit restoration, zero active receipts");});
    }
}
