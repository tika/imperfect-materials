package me.swpie.impat.lab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Known failures accepted until a human decides, read from {@code lab-assets/allowlist.txt}.
 *
 * <p>One entry per line: {@code <check> <subject> -- <reason>}. Blank lines and lines starting with {@code #}
 * are ignored. An entry matches findings with exactly that check id and subject. Entries that no longer match
 * anything fail the {@code allowlist-stale} test, so the list shrinks when assets are fixed.
 */
public final class Allowlist {
    private final Map<String, String> entries = new LinkedHashMap<>();

    public static Allowlist load(Path file) throws IOException {
        Allowlist a = new Allowlist();
        if (file == null || !Files.isRegularFile(file)) {
            return a;
        }
        for (String raw : Files.readAllLines(file)) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int sep = line.indexOf(" -- ");
            String key = (sep < 0 ? line : line.substring(0, sep)).strip().replaceAll("\\s+", " ");
            a.entries.put(key, sep < 0 ? "" : line.substring(sep + 4).strip());
        }
        return a;
    }

    public static Allowlist fromEnvironment(Path root) throws IOException {
        String prop = System.getProperty("impmat.allowlist");
        return load(prop != null && !prop.isBlank() ? Path.of(prop) : root.resolve("lab-assets/allowlist.txt"));
    }

    public boolean allows(Finding f) {
        return entries.containsKey(f.key());
    }

    public String reason(Finding f) {
        return entries.get(f.key());
    }

    public Map<String, String> entries() {
        return entries;
    }
}
