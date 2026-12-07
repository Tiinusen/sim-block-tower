package com.simblocktower.foundation.resources;
import com.simblocktower.foundation.core.Ids.*;
import java.util.*;
import com.simblocktower.foundation.journal.*;
/** Short in-process reservations; durable cell safety fences, never TTL-released.
 *  Actual AABB occupancy is a separate future adapter; no release without verified observation. */
public final class ResourceCoordinator {
    public record Lease(OperationId holder,UUID session,long generation,long expiry,Set<CellKey> cells){public Lease{Objects.requireNonNull(holder);Objects.requireNonNull(session);cells=Set.copyOf(cells);}}
    private final Thread owner=Thread.currentThread();
    private final JournalEngine journal;
    private final UUID session=UUID.randomUUID();
    private final Map<CellKey,Lease> reservations=new HashMap<>();
    private final Map<OperationId,Lease> byHolder=new HashMap<>();
    private final Map<CellKey,OperationId> physicalFences=new HashMap<>();
    private long generation,clock;
    private java.util.function.Consumer<CellKey> fenceChanged=c->{};private boolean observerInstalled;
    public ResourceCoordinator(JournalEngine j){journal=j;j.registerModule(new CheckpointModule("physical-fences",
                Map.of("safety.fence.v1", this::applyFence, "safety.release.v1", this::applyRelease),
                Map.of("snapshot.safety.fence.v1", this::applyFence),
                () -> physicalFences.entrySet().stream().map(e -> event("snapshot.safety.fence.v1", e.getKey(), e.getValue()))));}
    private static CellKey key(Event e){var f=e.fields();return new CellKey(f.get(0),Integer.parseInt(f.get(1)),Integer.parseInt(f.get(2)),Integer.parseInt(f.get(3)));}
    private static OperationId authority(Event e){return new OperationId(UUID.fromString(e.fields().get(4)));}
    private void applyFence(Event e){var c=key(e);if(physicalFences.putIfAbsent(c,authority(e))!=null)throw new IllegalStateException("duplicate fence");fenceChanged.accept(c); }
    private void applyRelease(Event e){var c=key(e);if(!physicalFences.remove(c,authority(e)))throw new IllegalStateException("unknown fence");fenceChanged.accept(c); }
    /** Composition-time logical dependency notification after installed fence changes. */
    public void installFenceObserver(java.util.function.Consumer<CellKey> observer){threadBeforeOpen();if(observerInstalled)throw new IllegalStateException("fence observer installed");fenceChanged=Objects.requireNonNull(observer);observerInstalled=true;}
    private static Event event(String kind,CellKey c,OperationId a){return Event.of(kind,c.dimension(),c.x(),c.y(),c.z(),a.value());}
    private void thread(){if(Thread.currentThread()!=owner)throw new IllegalStateException("server-thread only");journal.requireHealthy();}
    private void tick(long now){thread();if(now<clock)throw new IllegalArgumentException("clock backwards");clock=now;}
    @FunctionalInterface public interface FenceUseGuard {boolean permits(OperationId holder,CellKey cell,OperationId fence);}
    private FenceUseGuard fenceUse=(holder,cell,fence)->false;
    private boolean fenceUseInstalled;
    /** Composition-time only. Default denies every fenced write. The owner may authorize one scoped replacement. */
    public void installFenceUseGuard(FenceUseGuard guard){threadBeforeOpen();if(fenceUseInstalled)throw new IllegalStateException("fence guard installed");fenceUse=Objects.requireNonNull(guard);fenceUseInstalled=true;}
    private void threadBeforeOpen(){if(Thread.currentThread()!=owner)throw new IllegalStateException("server-thread only");}
    public boolean blocks(OperationId holder,CellKey cell){thread();var fence=physicalFences.get(cell);return fence!=null&&!fenceUse.permits(holder,cell,fence);}
    public Optional<Lease> tryAcquire(OperationId holder,Set<CellKey> cells,long now,long ttl){
        tick(now);Objects.requireNonNull(holder);cells=Set.copyOf(cells);if(cells.isEmpty()||ttl<=0)throw new IllegalArgumentException();
        var old=byHolder.get(holder);if(old!=null){if(old.expiry()<=now)release(old);else return old.cells().equals(cells)&&old.cells().stream().noneMatch(c->blocks(holder,c))?Optional.of(old):Optional.empty();}
        for(CellKey c:cells){var current=reservations.get(c);if(current!=null&&current.expiry()<=now)release(current);if(reservations.containsKey(c)||blocks(holder,c))return Optional.empty();}
        var lease=new Lease(holder,session,Math.addExact(generation,1),Math.addExact(now,ttl),cells);generation=lease.generation();byHolder.put(holder,lease);for(CellKey c:cells)reservations.put(c,lease);return Optional.of(lease);
    }
    public boolean valid(Lease lease,long now){tick(now);return now<lease.expiry()&&lease.equals(byHolder.get(lease.holder()))&&lease.cells().stream().noneMatch(c->blocks(lease.holder(),c));}
    public boolean release(Lease lease){thread();if(!byHolder.remove(lease.holder(),lease))return false;for(var c:lease.cells())reservations.remove(c,lease);return true;}
    /** Internal safety owner only: mark observed occupancy, including after lease expiry. */
    public void markPhysicalFence(CellKey cell,OperationId authority){journal.execute(()->planMarkPhysicalFence(cell,authority));}
    public Transition<Void> planMarkPhysicalFence(CellKey cell,OperationId authority){journal.requirePlanning();thread();Objects.requireNonNull(cell);Objects.requireNonNull(authority);var old=physicalFences.get(cell);if(old!=null&&!old.equals(authority))throw new IllegalStateException("conflicting physical fence; reconcile");return old==null?Transition.of(null,event("safety.fence.v1",cell,authority)):Transition.done(null);}
    /** Safety owner must supply fresh absence observation WHEN THE PLAN EXECUTES, not at queue submission. */
    public boolean releaseVerifiedFence(CellKey cell,OperationId authority){return journal.execute(()->planReleaseVerifiedFence(cell,authority));}
    public Transition<Boolean> planReleaseVerifiedFence(CellKey cell,OperationId authority){journal.requirePlanning();thread();if(!authority.equals(physicalFences.get(cell)))return Transition.done(false);return Transition.of(true,event("safety.release.v1",cell,authority));}
    public Optional<OperationId> fenceAuthority(CellKey cell){thread();return Optional.ofNullable(physicalFences.get(cell));}
    public boolean hasFenceWithin(java.util.function.Predicate<CellKey> region){thread();return physicalFences.keySet().stream().anyMatch(region);}
    /** Pre-frame durable fence only, including during replay. */
    public boolean fencedForFrame(CellKey cell){journal.requireFrameValidation();return physicalFences.containsKey(cell);}
    public boolean fenced(CellKey cell){thread();return physicalFences.containsKey(cell);}
}
