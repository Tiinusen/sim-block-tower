package com.simblocktower.foundation.journal;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.LongConsumer;

/** Single-world append-only journal. V1 transaction frames; V2 optional initial checkpoint frames.
 *  A corrupt, truncated or incomplete checkpoint fails closed, including a missing end marker. */
public final class FileJournal implements JournalStore {
    private static final int MAGIC = 0x53425432;
    private static final int TRANSACTION = 1, CHECKPOINT = 2, MAX_FRAME = 4 * 1024 * 1024;
    private static final int SNAPSHOT_BATCH = 64;
    private final FileChannel channel;
    private final FileLock lock;
    private long last;
    private boolean failed, read;

    public FileJournal(Path path) throws IOException {
        Files.createDirectories(path.toAbsolutePath().getParent());
        channel = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
        try {
            lock = channel.tryLock();
            if (lock == null) throw new IOException("journal already in use");
        } catch (IOException | RuntimeException e) {
            channel.close();
            throw e;
        }
    }

    @Override public List<Transaction> readAll() throws IOException {
        List<Transaction> result = new ArrayList<>();
        replay(result::add);
        return List.copyOf(result);
    }

    @Override public void replay(Consumer<Transaction> receiver) throws IOException {
        replayState(base -> { throw new IllegalStateException("checkpoint requires state-aware replay"); },
                event -> { throw new IllegalStateException("checkpoint requires state-aware replay"); }, receiver);
    }

    @Override public void replayState(LongConsumer base, Consumer<Event> restore,
                                      Consumer<Transaction> receiver) throws IOException {
        Objects.requireNonNull(base);
        Objects.requireNonNull(restore);
        Objects.requireNonNull(receiver);
        if (read || failed) throw new IOException("journal read lifecycle");
        var checkpoint = new CheckpointReplay(base, restore);
        try {
            channel.position(0);
            while (channel.position() < channel.size()) {
                Frame frame = readFrame();
                if (frame.version() == CHECKPOINT) {
                    if (last != 0) throw new IOException("misplaced checkpoint");
                    checkpoint.accept(frame.body());
                    if (checkpoint.ended) last = checkpoint.base;
                } else {
                    checkpoint.requireComplete();
                    Transaction tx = decodeTransaction(frame.body());
                    if (tx.sequence() != Math.addExact(last, 1)) throw new IOException("journal sequence gap");
                    last = tx.sequence();
                    receiver.accept(tx);
                }
            }
            checkpoint.requireComplete();
            read = true;
        } catch (IOException | RuntimeException e) {
            failed = true;
            throw e;
        }
    }

    private static final class CheckpointReplay {
        private final LongConsumer onBase;
        private final Consumer<Event> restore;
        private boolean started, ended;
        private long base, index;

        private CheckpointReplay(LongConsumer onBase, Consumer<Event> restore) {
            this.onBase = onBase;
            this.restore = restore;
        }
        private void accept(byte[] body) throws IOException {
            if (ended) throw new IOException("misplaced checkpoint");
            try (var in = new DataInputStream(new ByteArrayInputStream(body))) {
                long seq = in.readLong(), part = in.readLong();
                boolean end = in.readBoolean();
                if (seq < 1 || part != index || (started && seq != base)) throw new IOException("checkpoint sequence gap");
                if (!started) { started = true; base = seq; onBase.accept(seq); }
                List<Event> events = readEvents(in, end ? 0 : SNAPSHOT_BATCH);
                if (in.available() != 0 || (!end && events.isEmpty())) throw new IOException("invalid checkpoint frame");
                for (Event event : events) restore.accept(event);
                index = Math.addExact(index, 1);
                ended = end;
            }
        }
        private void requireComplete() throws IOException {
            if (started && !ended) throw new IOException("checkpoint end missing");
        }
    }

    @Override public void append(Transaction tx) throws IOException {
        if (!read || failed || tx.sequence() != Math.addExact(last, 1))
            throw new IOException("journal not writable or bad sequence");
        try {
            channel.position(channel.size());
            writeFrame(channel, TRANSACTION, encodeTransaction(tx));
            channel.force(true);
            last = tx.sequence();
        } catch (IOException | RuntimeException e) {
            failed = true;
            throw e;
        }
    }

    /** Offline export, exclusively new target. Source is untouched. No live rotation or directory-fsync claim.
     *  Write a completed sibling temporary file before publishing a separate maintenance artifact. */
    static void writeCheckpoint(Path target, long base, Iterator<Event> events) throws IOException {
        if (base < 1) throw new IllegalArgumentException("checkpoint base");
        target = target.toAbsolutePath();
        Files.createDirectories(target.getParent());
        // Readers must not open the maintenance output before return.
        // Write to a unique sibling first. Refuse existing target; no replace option.
        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) throw new FileAlreadyExistsException(target.toString());
        Path temp = Files.createTempFile(target.getParent(), ".sbt-checkpoint-", ".tmp");
        try {
            try (var out = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                long part = 0;
                List<Event> batch = new ArrayList<>(SNAPSHOT_BATCH);
                int estimated = 21; // fixed checkpoint header inside body
                while (events.hasNext()) {
                    Event event = events.next();
                    int cost = eventSizeUpperBound(event);
                    if (cost + 21 > MAX_FRAME) throw new IOException("checkpoint event too large");
                    if (batch.size() == SNAPSHOT_BATCH || estimated + cost > MAX_FRAME) {
                        writeFrame(out, CHECKPOINT, encodeCheckpoint(base, part++, false, batch));
                        batch.clear(); estimated = 21;
                    }
                    batch.add(event); estimated += cost;
                }
                if (!batch.isEmpty()) writeFrame(out, CHECKPOINT, encodeCheckpoint(base, part++, false, batch));
                writeFrame(out, CHECKPOINT, encodeCheckpoint(base, part, true, List.of()));
                out.force(true);
            }
            // New, independent export path. Default move does not replace an existing destination.
            // This is a maintenance artifact, not an automatic crash-safe active-generation switch.
            Files.move(temp, target);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static int eventSizeUpperBound(Event e) {
        int bytes = 2 + 3 * e.kind().length() + 4;
        for (String field : e.fields()) bytes += 2 + 3 * field.length();
        return bytes;
    }

    private record Frame(int version, byte[] body) {}
    private Frame readFrame() throws IOException {
        ByteBuffer header = ByteBuffer.allocate(12);
        readFully(header); header.flip();
        if (header.getInt() != MAGIC) throw new IOException("unknown journal format");
        int version = header.getInt();
        if (version != TRANSACTION && version != CHECKPOINT) throw new IOException("unknown journal version");
        int length = header.getInt();
        if (length < 1 || length > MAX_FRAME) throw new IOException("invalid frame length");
        ByteBuffer body = ByteBuffer.allocate(length), digest = ByteBuffer.allocate(32);
        readFully(body); readFully(digest);
        if (!MessageDigest.isEqual(hash(body.array()), digest.array())) throw new IOException("journal checksum mismatch");
        return new Frame(version, body.array());
    }
    private static void writeFrame(FileChannel out, int version, byte[] body) throws IOException {
        if (body.length > MAX_FRAME) throw new IOException("frame too large");
        ByteBuffer frame = ByteBuffer.allocate(12 + body.length + 32);
        frame.putInt(MAGIC).putInt(version).putInt(body.length).put(body).put(hash(body)).flip();
        while (frame.hasRemaining()) out.write(frame);
    }
    private void readFully(ByteBuffer buf) throws IOException {
        while (buf.hasRemaining()) if (channel.read(buf) < 0) throw new EOFException("torn journal frame; operator recovery required");
    }
    private static byte[] hash(byte[] bytes) {
        try { return MessageDigest.getInstance("SHA-256").digest(bytes); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
    private static byte[] encodeTransaction(Transaction tx) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeLong(tx.sequence()); writeEvents(out, tx.events());
        }
        return bytes.toByteArray();
    }
    private static byte[] encodeCheckpoint(long base, long part, boolean end, List<Event> events) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeLong(base); out.writeLong(part); out.writeBoolean(end); writeEvents(out, events);
        }
        return bytes.toByteArray();
    }
    private static void writeEvents(DataOutputStream out, List<Event> events) throws IOException {
        out.writeInt(events.size());
        for (Event e : events) {
            out.writeUTF(e.kind()); out.writeInt(e.fields().size());
            for (String f : e.fields()) out.writeUTF(f);
        }
    }
    private static List<Event> readEvents(DataInputStream in, int max) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > max) throw new IOException("bad event count");
        List<Event> events = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String kind = in.readUTF(); int n = in.readInt();
            if (n < 0 || n > 64) throw new IOException("bad field count");
            List<String> fields = new ArrayList<>();
            for (int j = 0; j < n; j++) fields.add(in.readUTF());
            events.add(new Event(kind, fields));
        }
        return events;
    }
    private static Transaction decodeTransaction(byte[] data) throws IOException {
        try (var in = new DataInputStream(new ByteArrayInputStream(data))) {
            long seq = in.readLong(); List<Event> events = readEvents(in, 1024);
            if (events.isEmpty() || in.available() != 0) throw new IOException("invalid transaction");
            return new Transaction(seq, events);
        }
    }
    @Override public void close() throws IOException {
        try { lock.release(); } finally { channel.close(); }
    }
}
