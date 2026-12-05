package com.simblocktower.activationtest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import java.util.UUID;

/** Session-scoped filesystem protocol, used only inside the disposable client. */
final class ActivationSignals {
    static final Path CONTROL = Path.of("sbt-activation-control");
    record Request(String token, int phase, String expectedWorld) {}
    static Request request() throws IOException {
        List<String> lines = Files.readAllLines(CONTROL.resolve("request"), StandardCharsets.UTF_8);
        if (lines.size() != 3 || !UUID.fromString(lines.get(0)).toString().equals(lines.get(0)))
            throw new IOException("Invalid activation session");
        int phase = Integer.parseInt(lines.get(1));
        String world = lines.get(2);
        if ((phase != 1 && phase != 2) || (phase == 1 && !world.equals("-"))
                || (phase == 2 && (world.isBlank() || world.equals(".") || world.equals("..")
                || world.contains("/") || world.contains("\\"))))
            throw new IOException("Invalid activation phase/world");
        return new Request(lines.get(0), phase, world);
    }
    static void publish(String name, String token, String value) throws IOException {
        Path tmp = CONTROL.resolve(name + ".tmp"), dest = CONTROL.resolve(name);
        Files.writeString(tmp, token + "\n" + value + "\n", StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        try { Files.move(tmp, dest, StandardCopyOption.ATOMIC_MOVE); }
        catch (AtomicMoveNotSupportedException e) { Files.move(tmp, dest); }
    }
    static String read(String name, String token) throws IOException {
        Path path = CONTROL.resolve(name);
        if (!Files.isRegularFile(path)) return null;
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        if (lines.size() != 2 || !token.equals(lines.getFirst()))
            throw new IOException("Stale/malformed activation marker: " + name);
        return lines.get(1);
    }
    private ActivationSignals() {}
}
