package com.simblocktower.foundation.core;
import java.util.Objects;
import java.util.UUID;
/** Stable identities; never derived from a chunk or a nearest Core. */
public final class Ids {
    private Ids() {}
    public record OperationId(UUID value) { public OperationId { Objects.requireNonNull(value); } }
    public record TowerId(UUID value) { public TowerId { Objects.requireNonNull(value); } }
    public record CellKey(String dimension, int x, int y, int z) {
        public CellKey { text(dimension); }
    }
    public static String text(String value) {
        if (value == null || value.isBlank() || value.length()>8192) throw new IllegalArgumentException("invalid text");
        return value;
    }
}
