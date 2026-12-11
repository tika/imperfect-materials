package me.swpie.impat.lab;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Where the mod's resources and the optional vanilla jar live.
 *
 * <p>The repository root comes from the {@code impmat.root} system property (set by Gradle), the
 * {@code IMPMAT_ROOT} environment variable, or the nearest parent of the working directory that has
 * {@code src/main/resources/assets}. Resources are read from {@code src/main/resources} and, when present,
 * {@code src/generated/resources} (data generator output, which the root build also packages).
 *
 * <p>The vanilla jar is any jar holding {@code assets/minecraft/...}: {@code impmat.vanillaJar} system property,
 * {@code IMPMAT_VANILLA_JAR} environment variable, or {@code build/moddev/artifacts/minecraft-patched-*.jar}
 * (not {@code -sources}) under the root, which ModDevGradle writes during the root build.
 */
public final class LabContext implements AutoCloseable {
    public static final String NAMESPACE = "impmat";

    private final Path root;
    private final List<Path> resourceRoots;
    private final Path vanillaJarPath;
    private final ZipFile vanillaJar;

    private LabContext(Path root, Path vanillaJarPath) {
        this.root = root.toAbsolutePath().normalize();
        this.resourceRoots = new ArrayList<>();
        for (String dir : List.of("src/main/resources", "src/generated/resources")) {
            Path p = this.root.resolve(dir);
            if (Files.isDirectory(p)) {
                resourceRoots.add(p);
            }
        }
        this.vanillaJarPath = vanillaJarPath;
        ZipFile zip = null;
        if (vanillaJarPath != null) {
            try {
                zip = new ZipFile(vanillaJarPath.toFile());
            } catch (IOException e) {
                System.err.println("[lab] cannot open vanilla jar " + vanillaJarPath + ": " + e.getMessage());
            }
        }
        this.vanillaJar = zip;
    }

    public static LabContext fromEnvironment() {
        Path root = findRoot();
        return new LabContext(root, findVanillaJar(root));
    }

    public static Path findRoot() {
        String prop = firstNonBlank(System.getProperty("impmat.root"), System.getenv("IMPMAT_ROOT"));
        if (prop != null) {
            return Path.of(prop);
        }
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("src/main/resources/assets"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new IllegalStateException("Cannot find the mod root; set -Dimpmat.root=<repo>");
    }

    public static Path findVanillaJar(Path root) {
        String prop = firstNonBlank(System.getProperty("impmat.vanillaJar"), System.getenv("IMPMAT_VANILLA_JAR"));
        if (prop != null) {
            Path p = Path.of(prop);
            return Files.isRegularFile(p) ? p : null;
        }
        Path artifacts = root.resolve("build/moddev/artifacts");
        if (!Files.isDirectory(artifacts)) {
            return null;
        }
        try (Stream<Path> files = Files.list(artifacts)) {
            return files.filter(p -> {
                        String n = p.getFileName().toString();
                        return n.startsWith("minecraft-patched-") && n.endsWith(".jar") && !n.endsWith("-sources.jar");
                    })
                    .sorted() // "-merged.jar" sorts before ".jar"; both carry the client assets
                    .findFirst().orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v;
            }
        }
        return null;
    }

    public Path root() {
        return root;
    }

    public List<Path> resourceRoots() {
        return resourceRoots;
    }

    public boolean hasVanillaJar() {
        return vanillaJar != null;
    }

    public Path vanillaJarPath() {
        return vanillaJarPath;
    }

    /** {@code assets/<ns>/<rel>} in the mod's resource roots. */
    public Optional<Path> modAsset(String ns, String rel) {
        return modResource("assets/" + ns + "/" + rel);
    }

    /** A path relative to a resource root, e.g. {@code data/impmat/loot_table/blocks/x.json}. */
    public Optional<Path> modResource(String rel) {
        for (Path r : resourceRoots) {
            Path p = r.resolve(rel);
            if (Files.isRegularFile(p)) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    /** All files under {@code <root>/<rel dir>} across resource roots, relative to their resource root. */
    public List<String> listResources(String relDir, String suffix) {
        List<String> out = new ArrayList<>();
        for (Path r : resourceRoots) {
            Path d = r.resolve(relDir);
            if (!Files.isDirectory(d)) {
                continue;
            }
            try (Stream<Path> walk = Files.walk(d)) {
                walk.filter(Files::isRegularFile)
                        .filter(p -> p.getFileName().toString().endsWith(suffix))
                        .map(p -> r.relativize(p).toString().replace('\\', '/'))
                        .sorted()
                        .forEach(out::add);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return out;
    }

    public boolean vanillaHas(String entry) {
        return vanillaJar != null && vanillaJar.getEntry(entry) != null;
    }

    public Optional<JsonElement> vanillaJson(String entry) {
        if (vanillaJar == null) {
            return Optional.empty();
        }
        ZipEntry e = vanillaJar.getEntry(entry);
        if (e == null) {
            return Optional.empty();
        }
        try (InputStream in = vanillaJar.getInputStream(e)) {
            return Optional.of(parse(in));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    public String rel(Path p) {
        return root.relativize(p.toAbsolutePath().normalize()).toString().replace('\\', '/');
    }

    /** Strict JSON parsing, as the game rejects malformed resource JSON. */
    public static JsonElement parse(Path p) throws IOException {
        try (InputStream in = Files.newInputStream(p)) {
            return parse(in);
        }
    }

    public static JsonElement parse(InputStream in) {
        JsonReader reader = new JsonReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        reader.setStrictness(Strictness.STRICT);
        return JsonParser.parseReader(reader);
    }

    @Override
    public void close() {
        if (vanillaJar != null) {
            try {
                vanillaJar.close();
            } catch (IOException ignored) {
                // read-only
            }
        }
    }
}
