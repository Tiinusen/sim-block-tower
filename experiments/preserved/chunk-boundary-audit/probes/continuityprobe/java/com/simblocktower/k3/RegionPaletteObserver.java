package com.simblocktower.k3;

import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.world.*;
import com.simblocktower.neoforge.NeoForgeCellPort;
import com.simblocktower.neoforge.StoredRoomReader;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/** Source candidate for the K3 batch. Explicit scope; no global world scan, no force-loads or
 * writes, no persistent certificate. Early chunk events only change existing counters; all
 * reads and palette attachment occur on the server owner at a later safe Post. */
public final class RegionPaletteObserver {
    private static final String DIM="minecraft:overworld";
    private static final class Events {
        final AtomicLong loads=new AtomicLong(),unloads=new AtomicLong();
        RegionContinuity.Lifecycle mark(){return new RegionContinuity.Lifecycle(loads.get(),unloads.get());}
    }
    private final Thread owner=Thread.currentThread();
    private final UUID session=UUID.randomUUID();
    private final ServerLevel level;private final NeoForgeCellPort port;private final RoomVolumeReadback room;
    private final Map<ChunkObservationGate.Key,CellKey> anchors;
    private final Map<RegionContinuity.Section,CellKey> sections;
    private final Map<ChunkObservationGate.Key,Events> events;
    private final RegionContinuity continuity;
    private final boolean sharedEvents;
    private final ScheduledInputReadback queues;
    private ScheduledInputReadback.Sample lastQueues;
    private boolean actualInputMode,physicalOnlyMode;
    private RegionContinuity.Observation lastObserved;
    private Map<RegionContinuity.Section,MutationEpoch> watched=Map.of();
    public RegionPaletteObserver(ServerLevel level,NeoForgeCellPort port,RoomVolumeReadback room){this(level,port,room,true);}
    /** Runtime composition owns a scoped port lease; legacy standalone diagnostic pins are explicit. */
    RegionPaletteObserver(ServerLevel level,NeoForgeCellPort port,RoomVolumeReadback room,boolean pin){this(level,port,room,pin,false);}
    RegionPaletteObserver(ServerLevel level,NeoForgeCellPort port,RoomVolumeReadback room,boolean pin,boolean sharedEvents){
        this.sharedEvents=sharedEvents;this.level=Objects.requireNonNull(level);this.port=Objects.requireNonNull(port);this.room=Objects.requireNonNull(room);
        if(!port.boundTo(level)||!room.boundToWorld(port))throw new IllegalArgumentException("foreign level/room port");
        var a=new HashMap<ChunkObservationGate.Key,CellKey>();var s=new HashMap<RegionContinuity.Section,CellKey>();
        for(var c:room.expected().keySet()){
            if(!DIM.equals(c.dimension()))throw new IllegalArgumentException("overworld probe only");
            var chunk=new ChunkObservationGate.Key(DIM,c.x()>>4,c.z()>>4);a.putIfAbsent(chunk,c);s.putIfAbsent(new RegionContinuity.Section(chunk,c.y()>>4),c);if(pin)port.watch(c);
        }
        anchors=Map.copyOf(a);sections=Map.copyOf(s);var ev=new HashMap<ChunkObservationGate.Key,Events>();if(!sharedEvents)a.keySet().forEach(k->ev.put(k,new Events()));events=Map.copyOf(ev);
        continuity=new RegionContinuity(session,sections.keySet());queues=new ScheduledInputReadback(level);
    }
    private void owner(){if(Thread.currentThread()!=owner)throw new IllegalStateException("server owner only");}
    public void signal(ServerLevel from,int x,int z,boolean load){if(sharedEvents||from!=level)return;var event=events.get(new ChunkObservationGate.Key(DIM,x,z));if(event!=null)(load?event.loads:event.unloads).incrementAndGet();}
    /** Caller must have a committed journal observation; readback itself uses the actual room owner. */
    public boolean capture(long post){return capture(post,false,false);}
    /** Alternative-A diagnostic only: a queued tick is not a completed external mutation. */
    public boolean captureActual(long post){return capture(post,true,false);}
    /** World-only baseline, no journal projection read during asynchronous commit. The input
     * owner must independently validate committed profile/dependency/fact before using coverage. */
    public boolean capturePhysicalActual(long post){return capture(post,true,true);}
    public Optional<RegionContinuity.BaselineCondition> baselineCondition(){owner();return continuity.baselineCondition();}
    public void reset(){owner();continuity.invalidate();watched=Map.of();lastQueues=null;lastObserved=null;}
    private boolean capture(long post,boolean actual,boolean physicalOnly){owner();actualInputMode=actual;physicalOnlyMode=physicalOnly;lastObserved=null;continuity.invalidate();watched=Map.of();lastQueues=null;
        var clocks=attach();if(clocks.size()!=sections.size())return false;watched=clocks;
        var before=observe(post);if(!physicalOnly&&!visibleQueuesEmpty(before)&&!actual){watched=Map.of();return false;}
        var status=physicalOnly?room.capturePhysical().status():actual?room.completeCheck(room.profile().section()).status():room.check(room.profile().section()).status();
        var after=observe(post);boolean emptyAfter=physicalOnly||visibleQueuesEmpty(after);
        var condition=switch(status){case MATCH->RegionContinuity.BaselineCondition.FUNCTIONAL;case FINGERPRINT_CHANGED->actual?RegionContinuity.BaselineCondition.BLOCKED:null;default->null;};
        boolean accepted=continuity.capture(before,emptyAfter||actual?condition:null,after);if(accepted)lastObserved=after;return accepted;
    }
    /** Reuse the same interval owner for a freshly acquired complete absent baseline. */
    public boolean captureStoredActual(long post,StoredRoomReader.Sample sample){
        owner();reset();actualInputMode=true;physicalOnlyMode=true;
        if(!sharedEvents||!room.profileIdentity().equals(sample.profileIdentity())||!sample.current(port))return false;
        var before=observe(post);var condition=switch(sample.structuralInspection().status()){case MATCH->RegionContinuity.BaselineCondition.FUNCTIONAL;case FINGERPRINT_CHANGED->RegionContinuity.BaselineCondition.BLOCKED;default->null;};
        var after=observe(post);boolean accepted=sample.current(port)&&continuity.captureStored(before,condition,after);if(accepted)lastObserved=after;return accepted;
    }
    public boolean storedBaseline(){owner();return continuity.storedBaseline();}
    public RegionContinuity.Status sample(long post){owner();if(watched.isEmpty()&&!continuity.storedBaseline())return continuity.status();
        var observation=observe(post);if(!physicalOnlyMode&&!visibleQueuesEmpty(observation)&&!actualInputMode){continuity.invalidate();watched=Map.of();return continuity.status();}
        lastObserved=observation;return continuity.sample(observation);
    }
    /** Recheck the exact same Post after other evidence callbacks, without extending coverage. */
    public boolean coverageStillClean(){owner();var status=continuity.status();return (status==RegionContinuity.Status.CLEAN_ABSENT_CANDIDATE||status==RegionContinuity.Status.LIVE_BASELINE)&&lastObserved!=null&&lastObserved.equals(observe(lastObserved.post()));}
    /** A zero count is a refusal filter only. Do not query absent chunks or infer zero from them. */
    private boolean visibleQueuesEmpty(RegionContinuity.Observation observation){
        var visible=anchors.entrySet().stream().filter(e->observation.presence().get(e.getKey())!=RegionContinuity.Presence.ABSENT).map(Map.Entry::getValue).toList();
        if(visible.isEmpty()){lastQueues=null;return true;} // no queue observation, not an empty-queue claim
        lastQueues=queues.sample(visible);return lastQueues.status()==ScheduledInputReadback.Status.EMPTY_QUEUES_AT_POST;
    }
    public Optional<ScheduledInputReadback.Sample> lastQueueSample(){owner();return Optional.ofNullable(lastQueues);}
    public RegionContinuity.Status status(){owner();return continuity.status();}
    /** Only the diagnostic witness can be produced; never an operational port or receipt. */
    public OccurrenceObservation bind(com.simblocktower.foundation.SimulationRoot root,com.simblocktower.foundation.business.OfficeBook.Office office,ObservedRentInputs inputs,long post){
        owner();return new OccurrenceObservation(root,room,office,continuity,inputs,post);
    }
    private Map<RegionContinuity.Section,MutationEpoch> attach(){var map=new HashMap<RegionContinuity.Section,MutationEpoch>();
        for(var item:sections.entrySet()){
            var c=item.getValue();if(port.observe(c).availability()!=WorldCellsPort.Availability.ENTITY_TICKING)return Map.of();
            var epoch=palette(c);if(epoch==null)return Map.of();map.put(item.getKey(),epoch);
        }return Map.copyOf(map);
    }
    private MutationEpoch palette(CellKey c){var chunk=level.getChunkSource().getChunkNow(c.x()>>4,c.z()>>4);if(chunk==null)return null;
        var states=chunk.getSection(chunk.getSectionIndex(c.y())).getStates();
        return (Object)states instanceof PaletteObservationAccess access?access.sbt$observePalette(owner):null;
    }
    private RegionContinuity.Observation observe(long post){
        var presence=new HashMap<ChunkObservationGate.Key,RegionContinuity.Presence>();var lifecycle=new HashMap<ChunkObservationGate.Key,RegionContinuity.Lifecycle>();
        anchors.forEach((k,c)->{presence.put(k,presence(c));
            if(!sharedEvents)lifecycle.put(k,events.get(k).mark());
            else port.lifecycle(c).ifPresent(e->lifecycle.put(k,new RegionContinuity.Lifecycle(e.loads(),e.unloads(),e.untyped())));
        });
        var palettes=new HashMap<RegionContinuity.Section,RegionContinuity.Palette>();
        for(var item:sections.entrySet()){
            var key=item.getKey();var state=presence.get(key.chunk());
            MutationEpoch epoch=state==RegionContinuity.Presence.ENTITY_TICKING||state==RegionContinuity.Presence.BLOCK_DATA?palette(item.getValue()):watched.get(key);
            if(epoch!=null)palettes.put(key,RegionContinuity.Palette.capture(epoch));
        }
        return new RegionContinuity.Observation(session,post,presence,lifecycle,palettes);
    }
    /** Raw presence is diagnostic, not permission. The normal port deliberately withholds a
     * generation ticket during lifecycle changes; that refusal is not proof of actual absence.
     * Baseline capture still requires the ordinary fully qualified current readback. */
    private RegionContinuity.Presence presence(CellKey c){
        var chunk=level.getChunkSource().getChunkNow(c.x()>>4,c.z()>>4);
        if(chunk==null)return port.actuallyAbsent(c)?RegionContinuity.Presence.ABSENT:RegionContinuity.Presence.UNKNOWN;
        return level.isPositionEntityTicking(new net.minecraft.core.BlockPos(c.x(),c.y(),c.z()))?RegionContinuity.Presence.ENTITY_TICKING:RegionContinuity.Presence.BLOCK_DATA;
    }
}
