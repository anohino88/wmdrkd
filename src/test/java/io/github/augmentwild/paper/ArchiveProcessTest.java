package io.github.augmentwild.paper;

import io.github.augmentwild.domain.AugmentTelemetry.Snapshot;
import io.github.augmentwild.domain.AugmentTelemetry.Metric;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Forces a separate JVM down while it is parked at a real archive boundary. */
final class ArchiveProcessTest {
    private static final Logger LOG = Logger.getAnonymousLogger();
    private static final UUID OLD = new UUID(0,1), NEW = new UUID(0,2), EXPIRED = new UUID(0,3);
    private static final UUID WINNER = new UUID(0,11), OTHER = new UUID(0,12);
    private static final Snapshot STATS = new Snapshot(Map.of("steel_heart",Map.of(Metric.OFFERED,2d,Metric.PICKED,1d)),Map.of());
    @TempDir Path directory;

    @Test void crashBoundariesKeepPriorFilesAndReplayOnce() throws Exception {
        for (String phase : List.of("CREATED","QUEUED","TEMP_WRITING","SYNCED","BEFORE_MOVE","AFTER_MOVE","HISTORY_ONLY","PRUNE")) {
            Path root = Files.createDirectory(directory.resolve(phase));
            var history = root.resolve("match-history");
            var metrics = root.resolve("analytics");
            try (var archive = new MatchArchive(history,90,LOG)) {
                archive.append(result(OLD,Instant.now()));
                if (phase.equals("PRUNE")) archive.append(result(EXPIRED,Instant.now().minusSeconds(10*86_400)));
                assertEquals(OLD,lookup(archive,OLD).id());
            }
            byte[] original = Files.readAllBytes(history.resolve(OLD+".tsv"));
            String classpath = Path.of(ArchiveProcessTest.class.getProtectionDomain().getCodeSource().getLocation().toURI())
                    + java.io.File.pathSeparator + Path.of(MatchArchive.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            var process = new ProcessBuilder(ProcessHandle.current().info().command().orElseThrow(),"-cp",classpath,
                    Fixture.class.getName(),root.toString(),phase).redirectErrorStream(true).redirectOutput(root.resolve("child.log").toFile()).start();
            try {
                long timeout = System.nanoTime()+TimeUnit.SECONDS.toNanos(10);
                while (System.nanoTime()<timeout && process.isAlive() && !Files.exists(root.resolve("checkpoint"))) Thread.sleep(15);
                assertEquals(phase,Files.readString(root.resolve("checkpoint")),()->"Unexpected boundary; "+root);
            } finally {
                process.destroyForcibly();
                assertTrue(process.waitFor(5,TimeUnit.SECONDS),phase);
            }
            boolean committed = phase.equals("AFTER_MOVE") || phase.equals("HISTORY_ONLY");
            assertArrayEquals(original,Files.readAllBytes(history.resolve(OLD+".tsv")),phase);
            assertFalse(Files.exists(metrics.resolve(NEW+".tsv")),phase);
            for (int restart=0;restart<2;restart++) {
                try (var stats = new AugmentHistory(metrics,LOG,3);
                     var archive = new MatchArchive(history,3,LOG,stats)) {
                    assertEquals(OLD,lookup(archive,OLD).id(),phase);
                    if (committed) assertEquals(NEW,lookup(archive,NEW).id(),phase);
                    else assertNull(lookup(archive,NEW),phase);
                }
                assertEquals(committed,Files.isRegularFile(metrics.resolve(NEW+".tsv")),phase);
                if (committed) assertEquals(1,Files.readAllLines(metrics.resolve(NEW+".tsv")).stream()
                        .filter(l -> l.contains("steel_heart\tPICKED\t")).count(),phase);
                try (var files = Files.list(history)) {
                    assertFalse(files.anyMatch(file -> file.getFileName().toString().endsWith(".tmp")),phase);
                }
                assertFalse(Files.exists(history.resolve(EXPIRED+".tsv")),phase);
            }
            System.out.println("AW_ARCHIVE_PROCESS phase="+phase+" previous=preserved new_committed="+committed+" restart_count=2");
        }
    }

    static final class Fixture {
        public static void main(String[] arguments) throws Exception {
            Path root = Path.of(arguments[0]);
            Consumer<String> checkpoint = phase -> {
                if (!phase.equals(arguments[1])) return;
                try {
                    Files.writeString(root.resolve("checkpoint.tmp"),phase);
                    Files.move(root.resolve("checkpoint.tmp"),root.resolve("checkpoint"),StandardCopyOption.ATOMIC_MOVE);
                    new java.util.concurrent.CountDownLatch(1).await();
                } catch (Exception stop) { throw new IllegalStateException(stop); }
            };
            var result = result(NEW,Instant.now());
            checkpoint.accept("CREATED");
            try (var stats = new AugmentHistory(root.resolve("analytics"),LOG,3);
                 var archive = new MatchArchive(root.resolve("match-history"),3,LOG,stats,checkpoint)) {
                archive.append(result,STATS);
                var finished = new CompletableFuture<MatchArchive.Result>();
                if (!archive.lookup(NEW,WINNER,false,finished::complete)) throw new IllegalStateException();
                finished.get(20,TimeUnit.SECONDS);
            }
        }
    }

    private static MatchArchive.Result lookup(MatchArchive archive,UUID id) throws Exception {
        var future = new CompletableFuture<MatchArchive.Result>();
        assertTrue(archive.lookup(id,WINNER,false,future::complete));
        return future.get(5,TimeUnit.SECONDS);
    }

    private static MatchArchive.Result result(UUID id,Instant ended) {
        var roster = new LinkedHashMap<UUID,MatchArchive.PlayerResult>();
        for (UUID player : List.of(WINNER,OTHER)) roster.put(player,new MatchArchive.PlayerResult(player,
                player.equals(WINNER) ? 1 : 2,1,1,1,10,4,3,2,1,4,true,1,0,List.of("steel_heart"),List.of()));
        return new MatchArchive.Result(id,"fixture","fixture",ended.minusSeconds(10),ended,
                MatchArchive.Mode.NORMAL,MatchArchive.Outcome.WIN,WINNER,10,roster,Map.of());
    }
}
