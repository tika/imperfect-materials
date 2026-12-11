package me.swpie.impat.lab;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Runs every asset check against the mod in the root project. A check fails when it has findings that are not
 * in {@code lab-assets/allowlist.txt}; allow-listed findings are printed so they stay visible.
 */
class AssetChecksTest {
    private static LabContext ctx;
    private static AssetChecks checks;
    private static Allowlist allowlist;
    private static final List<Finding> ALL = new ArrayList<>();

    @BeforeAll
    static void load() throws Exception {
        ctx = LabContext.fromEnvironment();
        checks = new AssetChecks(new AssetIndex(ctx));
        allowlist = Allowlist.fromEnvironment(ctx.root());
        ALL.addAll(checks.all());
        System.out.println("[lab] root: " + ctx.root());
        System.out.println("[lab] vanilla jar: " + (ctx.hasVanillaJar() ? ctx.vanillaJarPath()
                : "not found; minecraft: references are allow-listed as unverified"));
    }

    @AfterAll
    static void close() {
        if (!checks.notes.isEmpty()) {
            System.out.println("[lab] unverified references (not failures):");
            checks.notes.forEach(n -> System.out.println("  " + n));
        }
        ctx.close();
    }

    @TestFactory
    Stream<DynamicTest> checks() {
        return AssetChecks.CHECK_IDS.stream().map(id -> DynamicTest.dynamicTest(id, () -> {
            List<Finding> found = ALL.stream().filter(f -> f.check().equals(id)).toList();
            List<Finding> failing = found.stream().filter(f -> !allowlist.allows(f)).toList();
            found.stream().filter(allowlist::allows).forEach(f ->
                    System.out.println("[lab] allow-listed [" + f.check() + "] " + f.subject() + ": "
                            + f.detail().lines().findFirst().orElse("") + "\n      reason: " + allowlist.reason(f)));
            if (!failing.isEmpty()) {
                StringBuilder sb = new StringBuilder(failing.size() + " " + id + " finding(s):\n");
                failing.forEach(f -> sb.append("  ").append(f).append('\n'));
                sb.append("Fix the asset, or add '<check> <subject> -- <reason>' to lab-assets/allowlist.txt.");
                fail(sb.toString());
            }
        }));
    }

    @Test
    void allowlistHasNoStaleEntries() {
        List<String> stale = new ArrayList<>();
        for (String key : allowlist.entries().keySet()) {
            if (ALL.stream().noneMatch(f -> f.key().equals(key))) stale.add(key);
        }
        assertTrue(stale.isEmpty(), "allow-list entries that match no finding (remove them):\n  " + String.join("\n  ", stale));
    }

    @Test
    void registrationParserFindsContent() {
        Registrations r = new AssetIndex(ctx).registrations;
        assertTrue(!r.blocks.isEmpty() && !r.items.isEmpty(),
                "the regex parser found no blocks or items in ImperfectMaterials.java; update Registrations");
    }
}
