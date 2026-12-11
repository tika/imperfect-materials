package me.swpie.impat.lab;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Where a run writes its files, and the check of its summary against the reference kept in the repo.
 * Paths come from system properties set by gradle/lab.gradle.
 */
final class Reference {
    private Reference() {
    }

    static Path runDir(String scenario) {
        return Path.of(System.getProperty("lab.outputDir", "lab-runs")).resolve(scenario);
    }

    private static Path referenceFile(String scenario) {
        return Path.of(System.getProperty("lab.projectDir", ".")).resolve("lab/references").resolve(scenario + ".md");
    }

    /**
     * Returns null when the summary matches the reference (or the reference was rewritten
     * because lab.update is set), otherwise a message with a line diff.
     */
    static String check(String scenario, String summary) {
        Path reference = referenceFile(scenario);
        try {
            if (Boolean.getBoolean("lab.update")) {
                Files.createDirectories(reference.getParent());
                Files.writeString(reference, summary, StandardCharsets.UTF_8);
                return null;
            }
            if (!Files.exists(reference)) {
                return "No reference at " + reference + ". Run with -Plab.update=true to create it.";
            }
            String expected = Files.readString(reference, StandardCharsets.UTF_8);
            if (expected.equals(summary)) return null;
            return "Summary differs from " + reference + " (- reference, + this run):\n"
                    + diff(expected.lines().toList(), summary.lines().toList())
                    + "If the change is intended, rerun with -Plab.update=true.";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A plain line diff from the longest common subsequence. */
    static String diff(List<String> expected, List<String> actual) {
        int[][] common = new int[expected.size() + 1][actual.size() + 1];
        for (int i = expected.size() - 1; i >= 0; i--) {
            for (int j = actual.size() - 1; j >= 0; j--) {
                common[i][j] = expected.get(i).equals(actual.get(j))
                        ? common[i + 1][j + 1] + 1 : Math.max(common[i + 1][j], common[i][j + 1]);
            }
        }
        List<String> lines = new ArrayList<>();
        int i = 0;
        int j = 0;
        while (i < expected.size() || j < actual.size()) {
            if (i < expected.size() && j < actual.size() && expected.get(i).equals(actual.get(j))) {
                i++;
                j++;
            } else if (i < expected.size() && (j == actual.size() || common[i + 1][j] >= common[i][j + 1])) {
                lines.add("- " + expected.get(i++));
            } else {
                lines.add("+ " + actual.get(j++));
            }
        }
        return String.join("\n", lines) + "\n";
    }

    static void write(Path file, String text) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
