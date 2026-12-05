package com.simblocktower.foundation.world;
import com.simblocktower.foundation.core.Ids.CellKey;
import java.util.Objects;
import java.util.Collection;
/** Safe server-tick adapter only. No force-load. No client authority. */
public interface WorldCellsPort {
    enum Availability { UNAVAILABLE, BLOCK_DATA, ENTITY_TICKING }
    enum WriteResult { APPLIED, REFUSED_NO_WRITE, UNKNOWN }
    /** Advisory, write-free readiness. UNCHECKED preserves the durable attempt protocol for
     * adapters without a preflight. READY is never a physical permit; compareWrite must repeat
     * all safety checks after the journal ACK. WAIT_* must not mutate blocks/entities or reserve resources. */
    enum WriteReadiness { UNCHECKED, READY, WAIT_PERMISSION, WAIT_UNSUPPORTED, WAIT_OBSERVATION, WAIT_NEIGHBORS, WAIT_CELL_STATE, WAIT_BODY, WAIT_BOUNDARY }
    default WriteReadiness preflight(MutationIntent intent,Observation expected){return WriteReadiness.UNCHECKED;}
    record Observation(Availability availability,String fingerprint,long generation){
        public Observation{Objects.requireNonNull(availability);if(generation<0)throw new IllegalArgumentException();if(availability==Availability.UNAVAILABLE && fingerprint!=null || availability!=Availability.UNAVAILABLE && (fingerprint==null||fingerprint.isBlank()))throw new IllegalArgumentException("observation shape");}
    }
    Observation observe(CellKey cell);
    /** A physical readback is not necessarily safe to expose as a functional room. The
     * native adapter may hold a scoped rejoin fence even after all writes were verified.
     * This is a negative-only gate; true does not establish any room or body proof. */
    default boolean roomExposureAllowed(Collection<CellKey> cells){return true;}
    /** Shared wrapper: advisory preflight and final physical authorization are distinct. The
     * existing domain predicate is independently checked at the actual write boundary. */
    static WorldCellsPort guarded(WorldCellsPort delegate,java.util.function.BiPredicate<MutationIntent,Observation> authority){
        Objects.requireNonNull(delegate);Objects.requireNonNull(authority);
        return new WorldCellsPort(){
            public Observation observe(CellKey c){return delegate.observe(c);}
            public boolean roomExposureAllowed(Collection<CellKey> cells){return delegate.roomExposureAllowed(cells);}
            public WriteReadiness preflight(MutationIntent i,Observation o){return delegate.preflight(i,o);}
            public WriteResult compareWrite(MutationIntent i,Observation o){return authority.test(i,o)?delegate.compareWrite(i,o):WriteResult.REFUSED_NO_WRITE;}
        };
    }
    /** Must check permission, block/entity safety, current fingerprint and generation. REFUSED guarantees no write. */
    WriteResult compareWrite(MutationIntent intent,Observation expected);
}
