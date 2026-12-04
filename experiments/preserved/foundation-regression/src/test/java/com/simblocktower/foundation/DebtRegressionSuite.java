package com.simblocktower.foundation;

import com.simblocktower.foundation.core.Ids.*;
import com.simblocktower.foundation.journal.*;
import com.simblocktower.foundation.scheduler.DurableScheduler.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.concurrent.TimeUnit;

/** Actual file-journal and bounded logical batch regression. No Minecraft dependencies. */
public final class DebtRegressionSuite {
    private static int checks;
    private static void check(boolean condition, String reason) {
        checks++;
        if (!condition) throw new AssertionError(reason);
    }
    private static final class StreamingStore implements JournalStore {
        final List<Transaction> transactions = new ArrayList<>();
        boolean fail;
        @Override public List<Transaction> readAll() { throw new AssertionError("eager replay called"); }
        @Override public void replay(Consumer<Transaction> consumer) { transactions.forEach(consumer); }
        @Override public void append(Transaction tx) throws IOException {
            if (fail) throw new IOException("injected batch persistence failure");
            transactions.add(tx);
        }
        @Override public void close() {}
    }
    private static Job job(int i) {
        return new Job(new OperationId(new UUID(10, i)), new TowerId(new UUID(20, i % 5)),
                i % 5 == 0 ? 100 : 0, "logical-work");
    }
    private static <T> T execute(AsyncCommandLane lane, java.util.function.Supplier<Transition<T>> plan) throws Exception {
        var ticket = lane.submit(plan).orElseThrow();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (ticket.state() == AsyncCommandLane.State.QUEUED || ticket.state() == AsyncCommandLane.State.PERSISTING) {
            if (System.nanoTime() > end) throw new AssertionError("batch deadline");
            lane.pump();
            Thread.sleep(1);
        }
        return ticket.value();
    }
    private static void drain(AsyncCommandLane lane) {
        lane.stopAccepting();
        check(lane.idle(), "all batches acknowledged");
    }
    private static void actualFile() throws Exception {
        Path dir = Files.createTempDirectory("sbt-debt-");
        Path file = dir.resolve("journal");
        Set<OperationId> acknowledged = new HashSet<>();
        long transactions;
        try {
            try (var root = new SimulationRoot(new FileJournal(file))) {
                var lane = root.enableRuntime(8);
                for (int i = 0; i < 1000; i += 50) {
                    List<Job> jobs = new ArrayList<>();
                    for (int k = i; k < i + 50; k++) jobs.add(job(k));
                    check(execute(lane, () -> root.scheduler.planScheduleBatch(jobs)) == 50, "50 durable admissions");
                    check(execute(lane, () -> root.scheduler.planScheduleBatch(jobs)) == 0, "idempotent admission");
                }
                List<Claim> held = List.of();
                for (int i = 0; i < 20; i++) {
                    var batch = execute(lane, () -> root.scheduler.planClaimBatch(0, 40, 50, 10));
                    check(batch.size() == 40, "40 due claims");
                    check(batch.stream().map(c -> c.job().tower()).distinct().count() == 4, "fair rotation");
                    for (var c : batch) {
                        check(c.job().initialDue() == 0, "no blocked tower claim");
                        check(acknowledged.add(c.job().id()), "unique claim");
                    }
                    check(execute(lane, () -> root.scheduler.planAcknowledgeBatch(batch, 0)) == 40, "40 durable ACKs");
                    held = batch;
                }
                var previous = held;
                check(execute(lane, () -> root.scheduler.planAcknowledgeBatch(previous, 0)) == 0, "no duplicate ACK");
                check(execute(lane, () -> root.scheduler.planClaimBatch(0, 40, 50, 10)).isEmpty(), "delayed tower stays ready");
                check(root.sequence() == 61, "one boot + 20 admissions + 40 claim/ACK frames");
                drain(lane);
            }
            try (var root = new SimulationRoot(new FileJournal(file))) {
                var lane = root.enableRuntime(8);
                for (int i = 0; i < 5; i++) {
                    var batch = execute(lane, () -> root.scheduler.planClaimBatch(100, 40, 50, 10));
                    check(batch.size() == 40, "delayed tower continues after reopen");
                    for (var claim : batch) check(acknowledged.add(claim.job().id()), "no duplicate after reopen");
                    check(execute(lane, () -> root.scheduler.planAcknowledgeBatch(batch, 100)) == 40, "reopened ACK");
                }
                check(acknowledged.size() == 1000, "all jobs exactly once in test");
                check(execute(lane, () -> root.scheduler.planClaimBatch(100, 40, 50, 10)).isEmpty(), "no leftover due job");
                transactions = root.sequence() - 2; // exclude two boot frames
                check(transactions == 70, "70 work transactions");
                drain(lane);
            }
            System.out.printf("PASS real FileJournal: 1000 logical jobs, 800 independent ACKs, 200 after reopen; %d work frames (vs 3000 single-job frames by construction); %d bytes%n", transactions, Files.size(file));
        } finally { Files.deleteIfExists(file); Files.deleteIfExists(dir); }
    }
    private static void batchFailure() throws Exception {
        var store = new StreamingStore();
        try (var root = new SimulationRoot(store)) {
            var lane = root.enableRuntime(8);
            var jobs = List.of(job(1), job(2));
            check(execute(lane, () -> root.scheduler.planScheduleBatch(jobs)) == 2, "durable before injected failure");
            store.fail = true;
            var t = lane.submit(() -> root.scheduler.planClaimBatch(0, 2, 10, 10)).orElseThrow();
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
            while (!lane.idle()) {
                if (System.nanoTime() > end) throw new AssertionError("fault deadline");
                lane.pump(); Thread.sleep(1);
            }
            check(t.state() == AsyncCommandLane.State.UNKNOWN && !root.healthy(), "no success on failed batch");
            drain(lane);
        }
        store.fail = false;
        try (var root = new SimulationRoot(store)) {
            var lane = root.enableRuntime(8);
            var claims = execute(lane, () -> root.scheduler.planClaimBatch(0, 2, 10, 10));
            check(claims.size() == 2, "both jobs recover after failed batch");
            check(execute(lane, () -> root.scheduler.planAcknowledgeBatch(claims, 10)) == 0, "expired claims rejected");
            drain(lane);
        }
        System.out.println("PASS streaming replay contract, failed batch and expired ACKs");
    }
    public static void main(String[] args) throws Exception {
        actualFile(); batchFailure();
        System.out.println("I0.2c DEBT PASS_JVM 2 groups / " + checks + " checks; Minecraft NOT_RUN");
    }
}
