package com.simblocktower.i0.core;
import java.util.UUID;
/** One idempotency key for one intention; callers persist and reuse it. */
public record OperationId(UUID value) {
    public OperationId { if(value==null) throw new IllegalArgumentException("operation id"); }
    public static OperationId parse(String text){ return new OperationId(UUID.fromString(text)); }
}
