package com.simblocktower.foundation.journal;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
/** Store acknowledgement is required before installing a transition. */
public interface JournalStore extends AutoCloseable {
    record Transaction(long sequence,List<Event> events) {
        public Transaction { events=List.copyOf(events); if(sequence<1||events.isEmpty())throw new IllegalArgumentException(); }
    }
    List<Transaction> readAll() throws IOException;
    /** Replay in sequence. Persistent stores should stream one verified frame at a time. */
    default void replay(Consumer<Transaction> receiver) throws IOException {
        for (Transaction tx : readAll()) receiver.accept(tx);
    }
    /** Checkpoint-aware replay; legacy stores have no checkpoint prefix. */
    default void replayState(LongConsumer checkpointBase, Consumer<Event> restore,
                             Consumer<Transaction> receiver) throws IOException {
        replay(receiver);
    }
    void append(Transaction tx) throws IOException;
    @Override void close() throws IOException;
}
