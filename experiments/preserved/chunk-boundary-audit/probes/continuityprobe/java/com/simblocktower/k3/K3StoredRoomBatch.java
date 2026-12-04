package com.simblocktower.k3;

import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.world.WorldCellsPort;
import com.simblocktower.neoforge.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

/** K3r6, native-storage method probe only. Stage one creates a reviewed physical reference;
 * stage two reads that room before visiting it, compares against actual live state, then
 * repeats with an actual blocker. No rent, logical offscreen commission or new authority. */
final class K3StoredRoomBatch implements AutoCloseable {
    private final ServerFoundationRuntime rt;
    private final K3OfficeFixture a;
    private final K3RoomProbe.Move move;
    private final BiConsumer<String,String> log;
    private final StoredRoomReader reader;
    private final int remote;
    private RoomVolumeReadback profile;
    private Map<CellKey,String> saved;private int expectedLogicalReceipts;
    private static final Comparator<CellKey> ORDER=Comparator.comparing(CellKey::dimension).thenComparingInt(CellKey::x).thenComparingInt(CellKey::y).thenComparingInt(CellKey::z);
    K3StoredRoomBatch(ServerFoundationRuntime rt,ServerLevel level,K3OfficeFixture a,int remote,K3RoomProbe.Move move,BiConsumer<String,String> log){
        this.rt=rt;this.a=a;this.remote=remote;this.move=move;this.log=log;reader=new StoredRoomReader(level,rt.port);profile=a.readback;
    }
    private static void require(boolean value,String why){if(!value)throw new IllegalStateException(why);}
    private void go(boolean home){move.to((home?a.origin.x():remote)-5,a.origin.y(),a.origin.z()-3);}
    private void noAuthority(){require(rt.root.roomInputs.retainedFacts()==0&&rt.root.logicalBuilds.activeCount()==expectedLogicalReceipts&&rt.port.writes()==0,"storage observation changed domain/physical authority");}
    private Map<CellKey,String> expected(boolean blocked){
        var result=new HashMap<>(profile.expected());result.put(a.layout.doorLower(),"foreign:"+a.lower.setValue(DoorBlock.OPEN,true));result.put(a.layout.doorUpper(),"foreign:"+a.upper.setValue(DoorBlock.OPEN,true));
        if(blocked)result.put(a.layout.corridor(),"obsidian");return Map.copyOf(result);
    }
    private Optional<Map<CellKey,String>> live(){
        var read=new HashMap<CellKey,WorldCellsPort.Observation>();
        for(var c:profile.expected().keySet()){
            var o=rt.port.observe(c);if(o.availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return Optional.empty();read.put(c,o);
        }
        if(!read.entrySet().stream().allMatch(e->e.getValue().equals(rt.port.observe(e.getKey()))))return Optional.empty();
        var values=new HashMap<CellKey,String>();read.forEach((c,o)->values.put(c,o.fingerprint()));return Optional.of(Map.copyOf(values));
    }
    private void record(String label,Map<CellKey,String> values){recordSample(log,"STORAGE",profile,label,values);}
    static void recordSample(BiConsumer<String,String> log,String kind,RoomVolumeReadback profile,String label,Map<CellKey,String> values){
        require(values.keySet().equals(profile.expected().keySet()),"trace incomplete scope");
        try{
            var digest=MessageDigest.getInstance("SHA-256");var enc=Base64.getEncoder();
            for(var c:values.keySet().stream().sorted(ORDER).toList()){
                String row=c.dimension()+";"+c.x()+";"+c.y()+";"+c.z()+";"+enc.encodeToString(values.get(c).getBytes(StandardCharsets.UTF_8));
                digest.update((row+"\n").getBytes(StandardCharsets.UTF_8));log.accept(kind+"_CELL",label+";"+row);
            }
            log.accept(kind+"_SAMPLE","label="+label+"; cells="+values.size()+"; sha256="+HexFormat.of().formatHex(digest.digest())+"; profile="+profile.profileIdentity()+"; structural="+profile.inspectFingerprints(values).status());
        }catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
    }
    private BooleanSupplier absence(){return new BooleanSupplier(){int count;public boolean getAsBoolean(){count=a.absent()?count+1:0;return count>=80;}};}
    private void liveReference(K3RoomProbe run,String label,boolean blocked,boolean compareStored){
        run.step("complete live reference "+label,()->{
            var snapshot=live();if(snapshot.isEmpty())return false;var values=snapshot.orElseThrow();
            require(values.equals(expected(blocked)),"actual live reference differs from test state");
            if(compareStored)require(values.equals(saved),"native storage did not match actual live state");
            noAuthority();record(label,values);return true;
        });
    }
    private void readAbsent(K3RoomProbe run,String label,boolean blocked){
        run.step("80 actual absent Posts before "+label,absence());
        run.action("begin native storage read "+label,()->{require(a.absent()&&reader.begin(profile),"storage request refused: "+reader.detail());});
        run.step("native storage read "+label,()->{
            require(a.absent(),"scope became present before native read completed");
            var status=reader.poll();if(status==StoredRoomReader.Status.READING)return false;
            require(status==StoredRoomReader.Status.COMPLETE,"native read "+status+": "+reader.detail());
            var sample=reader.takeSample().orElseThrow();saved=sample.fingerprints();
            // Record even a mismatch, so a failed physical method has exact evidence.
            record(label,saved);
            require(sample.profileIdentity().equals(profile.profileIdentity())&&saved.equals(expected(blocked)),"actual storage differs from known reference");
            require(a.absent()&&profile.expected().keySet().stream().allMatch(c->rt.port.observe(c).availability()==WorldCellsPort.Availability.UNAVAILABLE),"storage read fabricated live availability");
            noAuthority();log.accept("STORAGE_ABSENT","label="+label+"; absent=true; live=UNAVAILABLE; productwrites=0; authority=NONE");return true;
        });
    }
    void enqueueRestartRead(K3RoomProbe run,int expectedReceipts){
            expectedLogicalReceipts=expectedReceipts;
            run.action("resolve durable reviewed profile without visiting room",()->{
                profile=rt.root.roomInputs.resolveBoundProfile(a.layout.profile().section().id(),rt.port).orElseThrow();
                require(profile.profileIdentity().equals(a.readback.profileIdentity())&&rt.root.roomInputs.boundProfiles().size()==1,"wrong saved profile");noAuthority();
                log.accept("STORAGE_REBOUND","one canonical reviewed profile; no room fact; authority=NONE");
            });
            readAbsent(run,"RESTART_OPEN",false);
    }
    void enqueueRestartVisit(K3RoomProbe run){
            run.action("visit room only after native restart observation",()->go(true));liveReference(run,"LIVE_OPEN",false,true);
            run.action("loaded scope must refuse native absent read",()->{require(!reader.begin(profile)&&reader.status()==StoredRoomReader.Status.REFUSED&&reader.takeSample().isEmpty(),"loaded scope accepted");log.accept("STORAGE_LOADED_REFUSED","no detached sample from loaded scope");});
            run.action("introduce actual external corridor blocker",a::foreignEdit);liveReference(run,"LIVE_BLOCKED",true,false);
            run.action("leave blocked room",()->go(false));readAbsent(run,"ABSENT_BLOCKED",true);
            run.action("revisit and preserve actual blocker",()->go(true));liveReference(run,"LIVE_BLOCKED_REJOIN",true,true);
            run.action("finish native storage method scope",()->{noAuthority();require(a.foreignPreserved(),"foreign block lost");log.accept("STORAGE_SEQUENCE","restart open door and same-session blocked room matched exact live references; authority=NONE; G-U0=NOT_PASSED");});
    }
    void enqueue(K3RoomProbe run,boolean resume){
        if(resume){enqueueRestartRead(run,0);enqueueRestartVisit(run);return;}
        rt.root.roomInputs.installReviewedOfficeCommissioning(s->s.equals(a.layout.profile().section().id())?Optional.of(a.readback):Optional.empty());
        run.action("move to reference room",()->go(true));a.enqueueBuild(run,true,Set.of());a.enqueueCommission(run,true);
        run.action("open coherent door before clean restart",()->{require(rt.root.roomInputs.boundProfiles().size()==1,"missing durable profile");a.door(true);});
        liveReference(run,"REFERENCE_OPEN",false,false);
        run.action("leave reference room for normal shutdown",()->go(false));run.step("80 actual absent Posts before normal shutdown",absence());
        run.action("mark reference ready",()->{noAuthority();log.accept("STORAGE_REFERENCE","actual open-door room absent; reviewed profile committed; no room fact; authority=NONE");});
    }
    @Override public void close(){reader.close();}
}
