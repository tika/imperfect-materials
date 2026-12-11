package me.swpie.impat.lab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

/** Refreshes a pooled engine's private data resources from the working build. */
final class LabPoolEngine {
    private LabPoolEngine() {
    }

    static void refreshData() throws IOException {
        var sourceName = System.getProperty("lab.engine.poolDataSource");
        if (sourceName == null) return;
        var source = Path.of(sourceName);
        var target = Path.of(System.getProperty("lab.engine.poolDataTarget"));
        if (!Files.isDirectory(source.getParent())) {
            throw new IOException("Missing processed data; run ./gradlew processResources");
        }
        var staging = Files.createTempDirectory(target.getParent(), ".data-");
        var staged = staging.resolve("next");
        var previous = staging.resolve("previous");
        try {
            Files.createDirectory(staged);
            if (Files.exists(source)) {
                try (var paths = Files.walk(source)) {
                    for (var path : paths.skip(1).toList()) {
                        var destination = staged.resolve(source.relativize(path));
                        if (Files.isDirectory(path)) Files.createDirectory(destination);
                        else Files.copy(path, destination);
                    }
                }
            }
            if (Files.exists(target)) Files.move(target, previous);
            try {
                Files.move(staged, target);
            } catch (IOException installFailure) {
                if (Files.exists(previous)) {
                    try {
                        Files.move(previous, target);
                    } catch (IOException restoreFailure) {
                        installFailure.addSuppressed(restoreFailure);
                    }
                }
                throw installFailure;
            }
        } finally {
            // Keep the original files available for recovery if restoring them failed.
            if (!Files.exists(previous) || Files.exists(target)) {
                try (var paths = Files.walk(staging)) {
                    for (var path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
                }
            }
        }
    }
}
