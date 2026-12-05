package com.simblocktower.foundation.journal;
import java.util.List;
import java.util.Objects;
/** Explicit versioned event schema, never Java object serialization. */
public record Event(String kind, List<String> fields) {
    public Event {
        Objects.requireNonNull(kind); fields=List.copyOf(fields);
        if(kind.isBlank() || kind.length()>128 || fields.size()>64) throw new IllegalArgumentException("event shape");
        for(String field:fields) if(field.length()>16384) throw new IllegalArgumentException("event field too long");
    }
    public static Event of(String kind, Object... fields) {
        return new Event(kind, java.util.Arrays.stream(fields).map(Objects::toString).toList());
    }
}
