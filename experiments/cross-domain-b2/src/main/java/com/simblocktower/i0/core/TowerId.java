package com.simblocktower.i0.core;
import java.util.UUID;
/** Persistent identity; never derived from a player, chunk or entity name. */
public record TowerId(UUID value) {
    public TowerId { if(value==null) throw new IllegalArgumentException("tower id"); }
    public static TowerId parse(String text){ return new TowerId(UUID.fromString(text)); }
}
