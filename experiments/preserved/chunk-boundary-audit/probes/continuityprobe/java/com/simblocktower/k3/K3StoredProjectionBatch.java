package com.simblocktower.k3;

import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.business.RoomVolumeReadback.Status;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.neoforge.*;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
import java.util.function.*;

/** K3r7: independent unfinished room, same two-session native method probe. No certificate,
 * no operational registration, no product writes. Work/body evidence remains synthetic. */
final class K3StoredProjectionBatch implements AutoCloseable {
    private final ServerFoundationRuntime rt;private final K3OfficeFixture room,reference;
    private final K3RoomProbe.Move move;private final int remote;private final BiConsumer<String,String> log;
    private final StoredRoomReader reader;private final Set<CellKey> roofs;
    private RoomVolumeReadback.ProjectionReview review;
    private Map<CellKey,String> restartBaseline;private Map<CellKey,Long> originalReceipts;
    K3StoredProjectionBatch(ServerFoundationRuntime rt,ServerLevel level,K3OfficeFixture room,K3OfficeFixture reference,int remote,K3RoomProbe.Move move,BiConsumer<String,String> log){
        this.rt=rt;this.room=room;this.reference=reference;this.remote=remote;this.move=move;this.log=log;reader=new StoredRoomReader(level,rt.port);
        var o=room.origin;roofs=Set.of(new CellKey(o.dimension(),o.x(),o.y()+3,o.z()+1),new CellKey(o.dimension(),o.x()+1,o.y()+3,o.z()+1));
    }
    private static void require(boolean value,String why){if(!value)throw new IllegalStateException(why);}
    private void go(boolean home){move.to((home?room.origin.x():remote)-5,room.origin.y(),room.origin.z()-3);}
    private Map<CellKey,Long> receipts(){var section=room.layout.profile().section().id();var result=new HashMap<CellKey,Long>();for(var c:roofs)result.put(c,rt.root.logicalBuilds.receipt(section,c).orElseThrow().serial());return Map.copyOf(result);}
    private void noAuthority(){require(rt.root.logicalBuilds.activeCount()==2&&rt.root.builds.summary(room.layout.profile().section().id()).verified()==78&&rt.root.offices.office(room.room()).isEmpty()&&rt.root.roomInputs.boundProfiles().size()==1&&rt.root.roomInputs.retainedFacts()==0&&rt.port.writes()==0,"projection inspection created authority or changed receipts");}
    private Map<CellKey,String> expected(boolean blocked){var values=new HashMap<>(room.readback.expected());roofs.forEach(c->values.put(c,"air"));if(blocked)values.put(room.layout.corridor(),"obsidian");return Map.copyOf(values);}
    private Map<CellKey,String> live(){var samples=new HashMap<CellKey,WorldCellsPort.Observation>();for(var c:room.readback.expected().keySet()){var o=rt.port.observe(c);require(o.availability()==WorldCellsPort.Availability.ENTITY_TICKING,"incomplete live baseline");samples.put(c,o);}var values=new HashMap<CellKey,String>();samples.forEach((c,o)->{require(o.equals(rt.port.observe(c)),"unstable live baseline");values.put(c,o.fingerprint());});return Map.copyOf(values);}
    private void record(String label,Map<CellKey,String> values){K3StoredRoomBatch.recordSample(log,"PROJECTION",room.readback,label,values);}
    private void liveReference(K3RoomProbe run,String label,boolean blocked,boolean compare){run.step("unfinished room live baseline available "+label,room::ready);run.action("verify unfinished baseline "+label,()->{var v=live();record(label,v);require(v.equals(expected(blocked))&&(!compare||v.equals(restartBaseline)),"unexpected live baseline");noAuthority();});}
    private BooleanSupplier absence(){return new BooleanSupplier(){int count;public boolean getAsBoolean(){count=room.absent()?count+1:0;return count>=80;}};}
    private void begin(){noAuthority();review=room.readback.beginProjectedInspection(rt.root.logicalBuilds).orElseThrow();require(reader.begin(room.readback),"projection storage request refused: "+reader.detail());}
    private void closeReview(){if(review!=null){review.close();review=null;}}
    private void enqueueRead(K3RoomProbe run,String label,boolean blocked,boolean invalidate){
        run.step("80 actual absent Posts before projection "+label,absence());run.action("capture logical witness before storage read "+label,this::begin);
        if(invalidate){run.action("issue native read before fence ABA",()->require(reader.poll()==StoredRoomReader.Status.READING,"native request not issued"));var fence=new OperationId(UUID.nameUUIDFromBytes("k3r7-test-fence".getBytes(java.nio.charset.StandardCharsets.UTF_8)));run.command("test safety fence during observation",()->rt.root.resources.planMarkPhysicalFence(room.layout.corridor(),fence),v->{});run.command("restore safety fence before handoff",()->rt.root.resources.planReleaseVerifiedFence(room.layout.corridor(),fence),v->require(v,"fence was not restored"));}
        run.step("complete projection storage read "+label,()->{
            require(room.absent(),"unfinished room returned during storage read");var status=reader.poll();if(status==StoredRoomReader.Status.READING)return false;
            require(status==StoredRoomReader.Status.COMPLETE,"projection read "+status+": "+reader.detail());
            try{var sample=reader.takeSample().orElseThrow();record(label,sample.fingerprints());require(sample.fingerprints().equals(expected(blocked)),"saved unfinished baseline differs from expected physical baseline");
                var result=review.inspect(sample.profileIdentity(),sample.fingerprints());var want=invalidate?Status.OBSERVATION_CHANGED:blocked?Status.FINGERPRINT_CHANGED:Status.MATCH;
                require(result.status()==want,"projection outcome "+result);require(result.logicalReceipts().equals(want==Status.MATCH?originalReceipts:Map.of()),"original receipt identities changed");
                if(blocked)require(room.layout.corridor().equals(result.cell()),"wrong blocker");if(label.equals("RESTART_BASELINE"))restartBaseline=sample.fingerprints();
                noAuthority();require(receipts().equals(originalReceipts)&&room.absent()&&room.readback.expected().keySet().stream().allMatch(c->rt.port.observe(c).availability()==WorldCellsPort.Availability.UNAVAILABLE),"false physical evidence");
                var ids=originalReceipts.values().stream().sorted().map(Object::toString).toList();log.accept("PROJECTION_RESULT","label="+label+"; status="+want+"; original="+String.join(",",ids)+"; verified=78; writes=0; authority=NONE");return true;
            }finally{closeReview();}
        });
    }
    void enqueueReference(K3RoomProbe run,ServerLevel level){
        // Reuse the exact logical work fixture, but do not invoke its projection/commission path.
        var fixture=new K3FinalRoomBatch(rt,level,room,reference,move,log);
        fixture.enqueueUnmaterialized(run,false,()->{var v=live();record("REFERENCE_BASELINE",v);require(v.equals(expected(false)),"unfinished physical reference");},()->go(false));
        run.action("retain original logical receipt identities",()->{noAuthority();originalReceipts=receipts();});
        enqueueRead(run,"SAME_SESSION_BASELINE",false,false);
        enqueueRead(run,"ABA_BASELINE",false,true);
        run.action("unfinished room ready for restart",()->{noAuthority();require(room.absent()&&rt.root.world.inputWatchMetrics().scopes()==0,"projection witness leak");log.accept("PROJECTION_REFERENCE","original logical receipts pending; physical baseline absent; no commission");});
    }
    void enqueueRestartRead(K3RoomProbe run){
        run.action("restore original pending room receipts before visit",()->{noAuthority();originalReceipts=receipts();});enqueueRead(run,"RESTART_BASELINE",false,false);
    }
    private void enqueueHandoffABA(K3RoomProbe run){
        run.action("begin second native sample for handoff ABA",()->require(room.absent()&&reader.begin(room.readback),"handoff test request refused"));
        run.step("retain completed sample without consuming it",()->{var status=reader.poll();if(status==StoredRoomReader.Status.READING)return false;require(status==StoredRoomReader.Status.COMPLETE,"handoff test decode "+status);return true;});
        run.action("return while completed native sample is retained",()->go(true));run.step("actual room load after decode",room::ready);
        run.action("leave again before consuming retained sample",()->go(false));run.step("80 actual absent Posts after load/unload ABA",absence());
        run.action("reject stale completed native sample",()->{require(room.absent()&&reader.takeSample().isEmpty()&&reader.status()==StoredRoomReader.Status.INVALIDATED,"stale completed sample accepted");noAuthority();log.accept("PROJECTION_HANDOFF_INVALIDATED","completed native sample; actual load and renewed absence; handoff=INVALIDATED; no sample; authority=NONE");});
    }
    void enqueueRestartVisit(K3RoomProbe run){
        run.action("visit unfinished room only after native restart observation",()->go(true));liveReference(run,"LIVE_BASELINE",false,true);
        run.action("place foreign blocker in unfinished room",room::foreignEdit);liveReference(run,"LIVE_PROJECTED_BLOCKER",true,false);
        run.action("leave unfinished blocked room",()->go(false));enqueueRead(run,"ABSENT_PROJECTED_BLOCKER",true,false);enqueueHandoffABA(run);
        run.action("return to unfinished blocked room",()->go(true));liveReference(run,"REJOIN_PROJECTED_BLOCKER",true,false);
        run.action("verify unresolved physical projection remains non-operational",()->{noAuthority();require(receipts().equals(originalReceipts)&&room.foreignPreserved()&&rt.root.world.inputWatchMetrics().scopes()==0,"foreign block or receipt changed");log.accept("PROJECTION_SEQUENCE","original receipts preserved; foreign blocker detected; no writes or commission; G-U0=NOT_PASSED");});
    }
    @Override public void close(){try{closeReview();}finally{reader.close();}}
}
