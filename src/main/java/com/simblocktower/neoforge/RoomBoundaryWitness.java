package com.simblocktower.neoforge;

import com.simblocktower.foundation.business.RoomVolumeReadback;
import com.simblocktower.foundation.core.Ids.CellKey;
import com.simblocktower.foundation.world.MutationIntent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Session-local structural observation subordinate to the existing materialization barrier.
 * It proves exact declared blocks, no scoped block entities, and a single loaded/absent/rejoin
 * lifecycle, not closure of entity-region storage, service, custody, or every native ingress.
 * No new domain owner, tickets, background loop or persisted world model. */
final class RoomBoundaryWitness {
    enum Rejoin { MATCH, WAIT_FULL_VOLUME, WAIT_BODY, INVALID }
    private final NeoForgeCellPort port;private final ServerLevel level;private final RoomVolumeReadback room;
    private final Map<CellKey,String> baseline;private final Map<CellKey,NeoForgeCellPort.Lifecycle> initial;
    private final AABB bounds;
    private StoredRoomReader.Sample absent;
    private List<UUID> lastBlockingBodies=List.of();
    List<UUID> lastBlockingBodies(){return lastBlockingBodies;}
    private RoomBoundaryWitness(NeoForgeCellPort port,ServerLevel level,RoomVolumeReadback room,Map<CellKey,String> baseline,Map<CellKey,NeoForgeCellPort.Lifecycle> initial,AABB bounds){this.port=port;this.level=level;this.room=room;this.baseline=Map.copyOf(baseline);this.initial=Map.copyOf(initial);this.bounds=bounds;}
    static Optional<RoomBoundaryWitness> capture(NeoForgeCellPort port,ServerLevel level,RoomVolumeReadback room,Map<CellKey,MutationIntent> planned){
        var keys=room.expected().keySet();var before=marks(port,keys);var sample=StoredRoomReader.loadedFingerprints(port,room);var bounds=bounds(keys);
        if(sample.isEmpty()||!port.noBlockEntities(keys)||!clear(level,bounds))return Optional.empty();
        var values=sample.orElseThrow();var projected=new HashMap<>(values);
        for(var e:planned.entrySet()){if(!e.getValue().before().equals(values.get(e.getKey())))return Optional.empty();projected.put(e.getKey(),e.getValue().after());}
        if(room.inspectFingerprints(projected).status()!=RoomVolumeReadback.Status.MATCH||!before.equals(marks(port,keys))||!sample.equals(StoredRoomReader.loadedFingerprints(port,room))||!port.noBlockEntities(keys)||!clear(level,bounds))return Optional.empty();
        return Optional.of(new RoomBoundaryWitness(port,level,room,values,before,bounds));
    }
    private static Map<CellKey,NeoForgeCellPort.Lifecycle> marks(NeoForgeCellPort port,Set<CellKey> keys){
        var result=new HashMap<CellKey,NeoForgeCellPort.Lifecycle>();var seen=new HashSet<Long>();for(var c:keys){long k=((long)(c.x()>>4)<<32)|((c.z()>>4)&0xffffffffL);if(seen.add(k))result.put(c,port.lifecycle(c).orElseThrow());}return Map.copyOf(result);
    }
    private static AABB bounds(Set<CellKey> keys){
        int x0=Integer.MAX_VALUE,y0=x0,z0=x0,x1=Integer.MIN_VALUE,y1=x1,z1=x1;
        for(var c:keys){x0=Math.min(x0,c.x());y0=Math.min(y0,c.y());z0=Math.min(z0,c.z());x1=Math.max(x1,c.x());y1=Math.max(y1,c.y());z1=Math.max(z1,c.z());}
        return new AABB(x0,y0,z0,(double)x1+1,(double)y1+1,(double)z1+1);
    }
    private static boolean clear(ServerLevel level,AABB bounds){return level.getEntitiesOfClass(Entity.class,bounds,e->true).isEmpty();}
    private boolean lifecycle(int loads){for(var e:initial.entrySet()){var a=e.getValue();var b=port.lifecycle(e.getKey()).orElse(null);if(b==null||b.untyped()!=a.untyped()||b.unloads()!=a.unloads()+1||b.loads()!=a.loads()+loads||b.serial()!=a.serial()+1+loads)return false;}return true;}
    boolean accept(StoredRoomReader.Sample sample){
        if(absent!=null||!room.profileIdentity().equals(sample.profileIdentity())||!baseline.equals(sample.fingerprints())||!sample.blockEntities().isEmpty()||sample.embeddedEntities()||!lifecycle(0)||!sample.current(port))return false;
        absent=sample;return true;
    }
    boolean absentCurrent(){return absent!=null&&lifecycle(0)&&absent.current(port);}
    /** Partial presence and BLOCK_DATA never permit a write. Extra lifecycle transitions
     * invalidate this witness even if the eventual block values happen to be equal. */
    Rejoin rejoin(Map<CellKey,MutationIntent> planned,Set<CellKey> writes){
        lastBlockingBodies=List.of();
        if(absent==null)return Rejoin.WAIT_FULL_VOLUME;
        var sample=StoredRoomReader.loadedFingerprints(port,room);if(sample.isEmpty())return validRejoinProgress()?Rejoin.WAIT_FULL_VOLUME:Rejoin.INVALID;
        if(!lifecycle(1)||!port.noBlockEntities(room.expected().keySet()))return Rejoin.INVALID;
        var expected=new HashMap<>(baseline);for(var c:writes)expected.put(c,planned.get(c).after());
        if(!expected.equals(sample.orElseThrow()))return Rejoin.INVALID;
        var bodies=level.getEntitiesOfClass(Entity.class,bounds,e->true);
        if(!bodies.isEmpty()){lastBlockingBodies=bodies.stream().limit(33).map(Entity::getUUID).sorted().toList();return Rejoin.WAIT_BODY;}
        return lifecycle(1)&&sample.equals(StoredRoomReader.loadedFingerprints(port,room))&&port.noBlockEntities(room.expected().keySet())&&clear(level,bounds)?Rejoin.MATCH:Rejoin.INVALID;
    }
    private boolean validRejoinProgress(){for(var e:initial.entrySet()){var a=e.getValue();var b=port.lifecycle(e.getKey()).orElse(null);if(b==null||b.untyped()!=a.untyped()||b.unloads()!=a.unloads()+1||b.loads()<a.loads()||b.loads()>a.loads()+1||b.serial()-a.serial()!=1+b.loads()-a.loads())return false;}return true;}
}
