package com.simblocktower.foundation;

import com.simblocktower.foundation.application.EffectOutbox;
import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.scheduler.*;
import com.simblocktower.foundation.world.WorldMutationGateway;
import com.simblocktower.foundation.world.WorldMutationGateway.Code;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Real FileJournal round trips and bounded-retention negative regression tests. */
public final class CheckpointRetentionSuite {
    private static int checks;
    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }
    @FunctionalInterface private interface Checked { void run() throws Exception; }
    private static void rejected(Checked action, String message) throws Exception {
        boolean refused = false;
        try { action.run(); }
        catch (IOException | IllegalArgumentException | IllegalStateException e) { refused = true; }
        check(refused, message);
    }
    private static OperationId op(long n) { return FoundationSuite.op(n); }
    private static TowerId tower(long n) { return FoundationSuite.tower(n); }
    private static CellKey cell(int n) { return FoundationSuite.cell(n); }
    private static DurableScheduler.Job managed(long n, long due) {
        return new DurableScheduler.Job(DurableScheduler.managedId(n), tower(n % 4 + 2), due, "managed-work");
    }
    private static <T> T run(AsyncCommandLane lane, Supplier<Transition<T>> command) throws Exception {
        var ticket = lane.submit(command).orElseThrow();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (!lane.idle()) {
            if (System.nanoTime() > deadline) throw new AssertionError("async deadline");
            lane.pump(); Thread.sleep(1);
        }
        check(ticket.state() == AsyncCommandLane.State.SUCCEEDED, "durable async command");
        return ticket.value();
    }
    private static void retentionAndCheckpoint(Path dir) throws Exception {
        Path original = dir.resolve("original.journal"), compact = dir.resolve("compact.journal");
        var world = new FoundationSuite.World();
        var verified = FoundationSuite.intent(81, 1, cell(1), 0, "air", "stone");
        var conflict = FoundationSuite.intent(82, 1, cell(2), 0, "air", "stone");
        var orphan = FoundationSuite.intent(83, 1, cell(3), 0, "air", "stone");
        var pending = FoundationSuite.intent(84, 1, cell(4), 0, "air", "glass");
        var fenced = FoundationSuite.intent(85, 1, cell(5), 0, "air", "glass");
        var repaired = FoundationSuite.intent(86, 1, cell(6), 0, "air", "stone");
        var resolution = new WorldMutationGateway.Reconciliation(op(87), cell(6), tower(1), 0, "foreign");
        var period = new OccurrenceRegistry.Applied(new OccurrenceRegistry.Key("rent", "room-1", "month-4"), "1000");
        var effect = new EffectOutbox.Effect(new EffectOutbox.Key(op(88), "receiver", "one"), "PAY", "1000");
        var legacy = new DurableScheduler.Job(op(89), tower(9), 0, "legacy");
        var blocked = managed(1, 10000);
        DurableScheduler.Claim stale;
        long base;
        try (var r = new SimulationRoot(new FileJournal(original))) {
            check(r.scheduler.scheduleManagedBatch(List.of(blocked)) == 1, "managed admission");
            rejected(() -> r.scheduler.scheduleManagedBatch(List.of(managed(3, 0))), "gap rejected");
            rejected(() -> r.scheduler.schedule(managed(2, 0)), "reserved namespace cannot bypass admission");
            rejected(() -> r.scheduler.retireManagedBatch(List.of(blocked.id())), "READY not retired");
            int peak = 0;
            for (int round = 0; round < 100; round++) {
                List<DurableScheduler.Job> jobs = new ArrayList<>();
                for (int i = 0; i < 64; i++) jobs.add(managed(2 + 64L * round + i, 0));
                check(r.scheduler.scheduleManagedBatch(jobs) == 64, "contiguous admission");
                peak = Math.max(peak, r.scheduler.retainedEntries());
                var claims = r.scheduler.claimBatch(0, 64, 128, 10);
                check(claims.size() == 64, "64 jobs independent of older blocked job");
                check(claims.stream().noneMatch(c -> c.job().id().equals(blocked.id())), "blocked not claimed");
                rejected(() -> r.scheduler.retireManagedBatch(List.of(claims.getFirst().job().id())), "CLAIMED not retired");
                check(r.scheduler.acknowledgeBatch(claims, 0) == 64, "durable batch ACK");
                check(r.scheduler.retireManagedBatch(jobs.stream().map(DurableScheduler.Job::id).toList()) == 64, "retire ACKED batch");
                check(r.scheduler.retainedEntries() == 1, "only blocked job remains");
                check(r.scheduler.scheduleManagedBatch(jobs) == 0, "retired request never readmitted");
                check(r.scheduler.acknowledgeBatch(claims, 0) == 0, "old claims rejected");
                for (var job : jobs) check(r.scheduler.retired(job.id()), "retirement proof via watermark");
            }
            check(peak == 65 && r.scheduler.admittedThrough() == 6401, "bounded active scheduler records");
            check(r.scheduler.schedule(legacy), "legacy admission");
            check(r.scheduler.acknowledgeBatch(r.scheduler.claimBatch(0, 1, 16, 10), 0) == 1, "legacy ACK");
            check(r.scheduler.scheduleManagedBatch(List.of(managed(6402, 0))) == 1, "claim survives checkpoint");
            stale = r.scheduler.claimBatch(0, 1, 16, 10).getFirst();
            check(r.scheduler.scheduleManagedBatch(List.of(managed(6403, 500))) == 1, "future job survives checkpoint");
            for (var i : List.of(verified, conflict, orphan, pending, fenced, repaired)) {
                check(r.world.claim(i.cell(), i.tower(), "air", world).code() == Code.ACCEPTED, "cell claim");
                check(r.world.stage(i).code() == Code.ACCEPTED, "cell stage");
            }
            check(r.world.advance(verified.id(), world).code() == Code.COMPLETED, "historical physical receipt");
            world.blocks.put(conflict.cell(), "foreign");
            check(r.world.advance(conflict.id(), world).code() == Code.QUARANTINED, "conflict fence");
            world.blocks.put(repaired.cell(), "foreign");
            check(r.world.advance(repaired.id(), world).code() == Code.QUARANTINED, "reconciliation fixture");
            check(r.world.adoptObserved(resolution, world).code() == Code.ACCEPTED, "reconciliation recorded");
            r.resources.markPhysicalFence(fenced.cell(), op(90));
            check(r.outbox.queue(effect) && r.inbox.accept(effect, List.of()) && r.outbox.acknowledge(r.inbox, effect.key()), "consumed effect history");
            check(r.occurrences.applyOnce(period, List.of()), "period applied");
            var lane = r.enableRuntime(4);
            check(run(lane, () -> r.world.planAdvance(orphan.id(), world)).reason().equals("ATTEMPT_DURABLE"), "orphan attempt fixture");
            rejected(() -> r.exportCheckpoint(compact), "no sync checkpoint on runtime lane");
            lane.cancelQueuedForShutdown();
        }
        // A separate handle cannot read a locked journal on Windows. Compare
        // closed files after identical maintenance boots, with and without export.
        Path noExport = dir.resolve("no-export-control.journal");
        Files.copy(original, noExport);
        long controlSequence;
        try (var control = new SimulationRoot(new FileJournal(noExport))) {
            controlSequence = control.sequence();
        }
        try (var r = new SimulationRoot(new FileJournal(original))) {
            base = r.sequence();
            check(base == controlSequence, "equivalent maintenance boot sequence");
            r.exportCheckpoint(compact);
            rejected(() -> r.exportCheckpoint(compact), "no overwrite of checkpoint output");
            rejected(() -> r.exportCheckpoint(original), "no overwrite of source");
        }
        check(Arrays.equals(Files.readAllBytes(noExport), Files.readAllBytes(original)),
                "source journal unchanged by export including rejected overwrite attempts");
        long originalBytes = Files.size(original), compactBytes = Files.size(compact);
        check(compactBytes * 20 < originalBytes, "substantial reduction for retirement workload");
        // Fault samples before normal suffix append; incomplete prefix must not boot or append.
        byte[] snapshot = Files.readAllBytes(compact);
        for (int cut : new int[]{1, 12, snapshot.length / 2, snapshot.length - 1, snapshot.length - 65}) {
            Path bad = dir.resolve("truncated-" + cut);
            Files.write(bad, Arrays.copyOf(snapshot, cut));
            rejected(() -> { try (var ignored = new SimulationRoot(new FileJournal(bad))) {} }, "truncated checkpoint fails closed");
            check(Files.size(bad) == cut, "failed startup appended no boot");
        }
        Path corrupted = dir.resolve("corrupted");
        byte[] changed = snapshot.clone(); changed[30] ^= 1; Files.write(corrupted, changed);
        rejected(() -> { try (var ignored = new SimulationRoot(new FileJournal(corrupted))) {} }, "checksum corruption rejected");
        try (var raw = new FileJournal(compact)) {
            rejected(raw::readAll, "checkpoint must not impersonate transaction history");
        }
        // Compare independently reopened original and compact state before applying identical suffixes.
        try (var a = new SimulationRoot(new FileJournal(original)); var b = new SimulationRoot(new FileJournal(compact))) {
            check(a.sequence() == base + 1 && a.sequence() == b.sequence(), "sequence continues at checkpoint base");
            for (var i : List.of(verified, conflict, orphan, pending, fenced, repaired)) {
                check(a.world.cellState(i.cell()).equals(b.world.cellState(i.cell())), "same cell digest");
                check(a.world.status(i.id()).equals(b.world.status(i.id())), "same operation status");
            }
            check(a.outbox.pending(10).equals(b.outbox.pending(10)), "same pending outbox order");
            for (var r : List.of(a, b)) {
                check(r.scheduler.admittedThrough() == 6403 && r.scheduler.retainedEntries() == 4, "bounded state restored");
                for (long serial = 2; serial <= 6401; serial++) check(r.scheduler.retired(DurableScheduler.managedId(serial)), "all retired IDs remain rejected");
                check(r.scheduler.scheduleManagedBatch(List.of(managed(2, 999))) == 0, "changed retired payload cannot readmit");
                check(!r.scheduler.schedule(legacy), "legacy exact dedupe retained");
                check(!r.scheduler.acknowledge(stale, 0), "old claim rejected");
                check(r.scheduler.entry(blocked.id()).orElseThrow().state() == DurableScheduler.State.READY, "older blocked job retained");
                check(!r.outbox.queue(effect) && !r.inbox.accept(effect, List.of()), "consumed effect cannot replay");
                check(!r.occurrences.applyOnce(period, List.of()), "old occurrence rejected");
                check(r.resources.fenced(fenced.cell()), "physical fence restored");
                check(r.world.stage(FoundationSuite.intent(100, 1, conflict.cell(), 0, "air", "glass")).code() == Code.QUARANTINED, "quarantine blocks new operation");
                check(r.world.adoptObserved(resolution, world).code() == Code.ACCEPTED, "reconciliation ID retained");
                check(r.world.advance(orphan.id(), world).code() == Code.QUARANTINED, "orphan never gets a live mandate");
                check(r.world.status(verified.id()).code() == Code.COMPLETED, "old receipt stays historical");
                check(r.scheduler.acknowledgeBatch(r.scheduler.claimBatch(0, 1, 20, 10), 0) == 1, "recovered current claim completes");
                check(r.scheduler.retireManagedBatch(List.of(DurableScheduler.managedId(6402))) == 1, "retirement suffix");
                check(r.scheduler.scheduleManagedBatch(List.of(managed(6404, 0))) == 1, "new ID after checkpoint");
            }
            check(a.sequence() == b.sequence(), "same suffix sequence");
        }
        try (var r = new SimulationRoot(new FileJournal(compact))) {
            check(r.scheduler.retired(DurableScheduler.managedId(6402)), "suffix retirement survives reopen");
            check(r.scheduler.entry(DurableScheduler.managedId(6404)).isPresent(), "suffix admission survives reopen");
            check(r.world.status(orphan.id()).code() == Code.QUARANTINED, "suffix quarantine survives reopen");
        }
        System.out.printf("PASS real FileJournal: 6400 retired managed jobs, older blocked job retained; peak %d active/retained job records during workload; source %d bytes, checkpoint %d bytes; state, suffix, corruption and stale IDs verified%n", 65, originalBytes, compactBytes);
    }
    private static void coverageAndFailedExport(Path dir) throws Exception {
        Path source = dir.resolve("module-source"), target = dir.resolve("failed-output");
        try (var j = new JournalEngine(new FileJournal(source))) {
            j.registerModule(new CheckpointModule("test", Map.of("test.event", e -> {}), Map.of("test.snapshot", e -> {}),
                    () -> Stream.generate(() -> { throw new IllegalStateException("injected snapshot failure"); })));
            rejected(() -> j.register("test.snapshot", e -> {}), "restore schema cannot become command schema");
            rejected(() -> j.registerModule(new CheckpointModule("test", Map.of("other.event", e -> {}), Map.of("other.snapshot", e -> {}), Stream::empty)), "duplicate module rejected");
            j.open(); j.commit(Event.of("test.event"));
            rejected(() -> j.exportCheckpoint(target), "snapshot generator failure");
            check(!Files.exists(target) && j.healthy(), "failed export publishes no file, healthy source");
            j.commit(Event.of("test.event"));
            check(j.sequence() == 2, "source remains writable");
        }
        try (var j = new JournalEngine(new FileJournal(dir.resolve("uncovered")))) {
            j.register("legacy.event", e -> {}); j.open(); j.commit(Event.of("legacy.event"));
            rejected(() -> j.exportCheckpoint(target), "uncovered reducer cannot checkpoint");
        }
        // A checkpoint is only readable with the exact registered module manifest.
        Path good = dir.resolve("module-checkpoint");
        try (var j = new JournalEngine(new FileJournal(dir.resolve("covered")))) {
            j.registerModule(new CheckpointModule("module-a", Map.of("a.event", e -> {}), Map.of("a.snapshot", e -> {}), () -> Stream.of(Event.of("a.snapshot"))));
            j.open(); j.commit(Event.of("a.event")); j.exportCheckpoint(good);
        }
        try (var j = new JournalEngine(new FileJournal(good))) {
            j.registerModule(new CheckpointModule("module-b", Map.of("b.event", e -> {}), Map.of("b.snapshot", e -> {}), Stream::empty));
            rejected(j::open, "changed module manifest requires explicit migration");
        }
        try (var files = Files.list(dir)) {
            check(files.noneMatch(p -> p.getFileName().toString().startsWith(".sbt-checkpoint-")), "no abandoned temp from handled export failure");
        }
        System.out.println("PASS checkpoint module registration, incomplete coverage, failed export and schema mismatch");
    }
    private static void multiFrameAndRetireFailure(Path dir) throws Exception {
        Path source = dir.resolve("multi-source"), snapshot = dir.resolve("multi-checkpoint");
        var key = new OccurrenceRegistry.Key("rent", "building", "period-0");
        try (var r = new SimulationRoot(new FileJournal(source))) {
            // 130 records forces at least three checkpoint data frames; include non-ASCII fields.
            for (int i = 0; i < 130; i++) {
                var period = new OccurrenceRegistry.Applied(new OccurrenceRegistry.Key("rent", "building", "period-" + i), "åäö-" + i);
                check(r.occurrences.applyOnce(period, List.of()), "legacy period admitted");
            }
            r.exportCheckpoint(snapshot);
        }
        byte[] all = Files.readAllBytes(snapshot);
        // Removing an entire middle frame leaves later checksums individually valid, but sequence must fail.
        java.nio.ByteBuffer buffer = java.nio.ByteBuffer.wrap(all);
        int firstLength = 44 + buffer.getInt(8);
        int secondLength = 44 + buffer.getInt(firstLength + 8);
        check(firstLength + secondLength < all.length, "multiple checkpoint frames");
        byte[] removed = new byte[all.length - secondLength];
        System.arraycopy(all, 0, removed, 0, firstLength);
        System.arraycopy(all, firstLength + secondLength, removed, firstLength, all.length - firstLength - secondLength);
        Path gap = dir.resolve("checkpoint-gap"); Files.write(gap, removed);
        rejected(() -> { try (var ignored = new SimulationRoot(new FileJournal(gap))) {} }, "whole frame gap fails closed");
        try (var r = new SimulationRoot(new FileJournal(snapshot))) {
            for (int i = 0; i < 130; i++) {
                var period = new OccurrenceRegistry.Applied(new OccurrenceRegistry.Key("rent", "building", "period-" + i), "åäö-" + i);
                check(!r.occurrences.applyOnce(period, List.of()), "all multi-frame periods retained");
            }
            check(r.occurrences.contains(key), "unicode period replay");
        }
        for (boolean ambiguous : List.of(false, true)) {
            var store = new FoundationSuite.Disk();
            var job = managed(1, 0);
            try (var r = new SimulationRoot(store)) {
                check(r.scheduler.scheduleManagedBatch(List.of(job)) == 1, "retirement fault fixture");
                check(r.scheduler.acknowledgeBatch(r.scheduler.claimBatch(0, 1, 4, 10), 0) == 1, "durable ACK before retirement fault");
                var lane = r.enableRuntime(4);
                store.ambiguous = ambiguous; store.failOn = store.calls + 1;
                var t = lane.submit(() -> r.scheduler.planRetireManagedBatch(List.of(job.id()))).orElseThrow();
                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                while (!lane.idle()) {
                    if (System.nanoTime() > deadline) throw new AssertionError("retirement failure deadline");
                    lane.pump(); Thread.sleep(1);
                }
                check(t.state() == AsyncCommandLane.State.UNKNOWN && !r.healthy(), "failed retirement has no success ACK");
                lane.cancelQueuedForShutdown();
            }
            store.failOn = -1;
            try (var r = new SimulationRoot(store)) {
                check(r.scheduler.retired(job.id()) == ambiguous, "recover only durable retirement");
                check(r.scheduler.scheduleManagedBatch(List.of(job)) == 0, "no duplicate in either failure outcome");
                check(r.scheduler.retireManagedBatch(List.of(job.id())) == (ambiguous ? 0 : 1), "idempotent retirement retry");
                check(r.scheduler.retainedEntries() == 0 && r.scheduler.retired(job.id()), "no resurrection after retry");
            }
        }
        System.out.println("PASS multi-frame checkpoint, frame omission, unicode records and two async retirement failure windows");
    }
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("sbt-checkpoint-");
        try { retentionAndCheckpoint(dir); coverageAndFailedExport(dir); multiFrameAndRetireFailure(dir); }
        finally {
            try (var files = Files.list(dir)) { for (Path p : files.toList()) Files.deleteIfExists(p); }
            Files.deleteIfExists(dir);
        }
        System.out.println("I0.2d CHECKPOINT PASS_JVM 3 groups / " + checks + " checks; Minecraft NOT_RUN");
    }
}
