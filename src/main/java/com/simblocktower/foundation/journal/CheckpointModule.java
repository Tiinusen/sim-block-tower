package com.simblocktower.foundation.journal;

import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Explicit durable state ownership. Checkpoint reducers never accept ordinary commands. */
public record CheckpointModule(String name, Map<String, Consumer<Event>> events,
                               Map<String, Consumer<Event>> restore,
                               Supplier<Stream<Event>> snapshot) {
    public CheckpointModule {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("module name");
        events = Map.copyOf(events);
        restore = Map.copyOf(restore);
        Objects.requireNonNull(snapshot);
        if (events.isEmpty() || restore.isEmpty()) throw new IllegalArgumentException("module schema");
    }
}
