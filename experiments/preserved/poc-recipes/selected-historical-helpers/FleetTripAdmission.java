package com.simblocktower.core;

import java.util.*;

/** Conservative, deadlock-preventing dispatch admission for EMPTY dormant cars.
 * Reserve the complete swept Y interval BEFORE materializing and boarding.
 * Disjoint intervals can execute concurrently. Intersecting intervals wait in
 * FIFO order; this deliberately sacrifices throughput until an optimized
 * time/space dispatcher is proven. Never despawn a car carrying passengers.
 *
 * This is a headless orchestration contract, NOT a Minecraft adapter.
 * The live adapter must verify real materialization/removal, doors, manifests,
 * commissioned/disabled stops and persistence before using these transitions.
 */
public final class FleetTripAdmission {
    public enum Phase { RESERVED, STAGED, OUTBOUND, TRAVEL, INBOUND, ARRIVED }
    public record Trip(UUID car,int from,int to){
        long low(){return Math.min(from,to);}
        long high(){return (long)Math.max(from,to)+GridLiftCabin.ROOF_DY;}
        boolean overlaps(Trip b){return low()<=b.high()&&b.low()<=high();}
        int lane(){return to>from?ThreeLaneLiftTraffic.UP_Z:ThreeLaneLiftTraffic.DOWN_Z;}
    }
    private static final class Lease {
        final Trip trip;Phase phase=Phase.RESERVED;
        Lease(Trip t){trip=t;}
    }
    private final ThreeLaneLiftTraffic.Registry registry;
    private final LinkedHashMap<UUID,Trip> pending=new LinkedHashMap<>();
    private final LinkedHashMap<UUID,Lease> leases=new LinkedHashMap<>();
    public FleetTripAdmission(ThreeLaneLiftTraffic.Registry registry){this.registry=Objects.requireNonNull(registry);}
    public boolean request(UUID car,int from,int to){
        if(registry.halted()||!registry.dormant().contains(car)||from==to
            ||!registry.commissioned(from)||!registry.commissioned(to)
            ||pending.containsKey(car)||leases.containsKey(car))return false;
        pending.put(car,new Trip(car,from,to));return true;
    }
    public Optional<Trip> admitNext(){
        if(registry.halted()||!leases.keySet().containsAll(registry.active().keySet()))return Optional.empty();
        List<Trip> skipped=new ArrayList<>();
        for(var it=pending.entrySet().iterator();it.hasNext();){
            Trip t=it.next().getValue();
            if(!registry.dormant().contains(t.car())){it.remove();continue;}
            // Younger requests may bypass an older one only if they do not
            // occupy the interval that the older request is waiting for.
            boolean conflict=leases.values().stream().anyMatch(l->l.trip.overlaps(t))
                ||skipped.stream().anyMatch(old->old.overlaps(t));
            if(conflict){skipped.add(t);continue;}
            leases.put(t.car(),new Lease(t));it.remove();return Optional.of(t);
        }
        return Optional.empty();
    }
    public Phase phase(UUID car){Lease l=leases.get(car);return l==null?null:l.phase;}
    public int reservedCount(){return leases.size();}
    public int waitingCount(){return pending.size();}
    /** Model-only materialization. Live caller must first prove that the
     * dock's actual blocks and entities allow this operation. */
    public boolean materialize(UUID car){
        Lease l=leases.get(car);
        if(l==null||l.phase!=Phase.RESERVED||!registry.materialize(car,
            new ThreeLaneLiftTraffic.Pose(l.trip.from(),ThreeLaneLiftTraffic.DOCK_Z)))return false;
        l.phase=Phase.STAGED;return true;
    }
    /** Cancellation before physical materialization; cannot consume a car
     * that has already boarded people or release their route reservation. */
    public boolean cancelUnmaterialized(UUID car){
        if(registry.halted()||!registry.dormant().contains(car))return false;
        if(pending.remove(car)!=null)return true;
        Lease l=leases.get(car);
        if(l==null||l.phase!=Phase.RESERVED)return false;
        leases.remove(car);return true;
    }
    /** Call only after boarding/door checks have succeeded. */
    public boolean depart(UUID car){
        Lease l=leases.get(car);
        if(l==null||l.phase!=Phase.STAGED||!registry.departing(car,true)
            ||!registry.beginCrossing(car,l.trip.lane()))return false;
        l.phase=Phase.OUTBOUND;return true;
    }
    public boolean dock(UUID car){
        Lease l=leases.get(car);var p=registry.active().get(car);
        if(l==null||p==null||l.phase!=Phase.TRAVEL||p.deckY()!=l.trip.to()
            ||!registry.reserveArrival(car,l.trip.to())
            ||!registry.beginCrossing(car,ThreeLaneLiftTraffic.DOCK_Z))return false;
        l.phase=Phase.INBOUND;return true;
    }
    private boolean routeAllows(UUID car,ThreeLaneLiftTraffic.Pose next){
        Lease l=leases.get(car);var p=registry.active().get(car);
        if(l==null||p==null||next==null)return false;
        if(l.phase==Phase.TRAVEL){
            if(next.zOffset()!=l.trip.lane()||next.deckY()<l.trip.low()
                ||next.deckY()>Math.max(l.trip.from(),l.trip.to()))return false;
            if(Math.abs((long)p.deckY()-l.trip.to())<=Geometry.FLOOR_PITCH
                &&!registry.reserveArrival(car,l.trip.to()))return false;
        }else if(l.phase==Phase.OUTBOUND||l.phase==Phase.INBOUND){
            if(p.deckY()!=next.deckY())return false;
        }else return false;
        return registry.checkStep(car,next)==ThreeLaneLiftTraffic.Result.ALLOW;
    }
    /** Headless movement only. The same admission rules are available on
     * movePhysical below for a future real world adapter. */
    public boolean step(UUID car,ThreeLaneLiftTraffic.Pose next){
        return routeAllows(car,next)&&registry.step(car,next);
    }
    public FleetBlockTransaction.Result movePhysical(FleetBlockTransaction.World world,int x,int z,
            UUID car,ThreeLaneLiftTraffic.Pose next,Set<UUID> riders){
        if(!routeAllows(car,next))return FleetBlockTransaction.Result.failure("trip not admitted or traffic waiting");
        return registry.movePhysical(world,x,z,car,next,riders);
    }
    public boolean finishTransfer(UUID car){
        Lease l=leases.get(car);
        if(l==null||l.phase!=Phase.OUTBOUND&&l.phase!=Phase.INBOUND||!registry.finishCrossing(car))return false;
        l.phase=l.phase==Phase.OUTBOUND?Phase.TRAVEL:Phase.ARRIVED;return true;
    }
    /** Release a reservation ONLY after actual disembarkation, closed doors
     * and successful removal of the empty physical car. Also permits an
     * empty staged car to retire before departure (cancelled pickup). */
    public boolean retire(UUID car,boolean empty,boolean closed){
        Lease l=leases.get(car);
        if(l==null||l.phase!=Phase.ARRIVED&&l.phase!=Phase.STAGED||!empty||!closed)return false;
        // A failed departure attempt may have left a queued exit intent.
        // The still-staged, verified empty car can withdraw it safely.
        if(l.phase==Phase.STAGED)registry.departing(car,false);
        if(!registry.retire(car,true,true))return false;
        leases.remove(car);return true;
    }
}
