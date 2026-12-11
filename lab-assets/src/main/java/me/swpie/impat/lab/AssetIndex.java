package me.swpie.impat.lab;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Everything the checks and the manifest read: registrations, lang, blockstates, item definitions, data files. */
public final class AssetIndex {
    public static final String NS = LabContext.NAMESPACE;

    public final LabContext ctx;
    public final Models models;
    public final Registrations registrations;
    public final Map<String, String> lang = new LinkedHashMap<>();
    /** JSON files that failed to parse: path relative to root, error. */
    public final Map<String, String> invalidJson = new TreeMap<>();

    public AssetIndex(LabContext ctx) {
        this.ctx = ctx;
        this.models = new Models(ctx);
        try {
            this.registrations = Registrations.parse(ctx.root().resolve("src/main/java/me/swpie/impat/ImperfectMaterials.java"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        json("assets/" + NS + "/lang/en_us.json").ifPresent(j -> {
            for (Map.Entry<String, JsonElement> e : j.getAsJsonObject().entrySet()) {
                lang.put(e.getKey(), e.getValue().getAsString());
            }
        });
        for (String dir : List.of("assets", "data")) {
            for (Path root : ctx.resourceRoots()) {
                for (String suffix : List.of(".json", ".mcmeta")) {
                    try (var walk = java.nio.file.Files.walk(root.resolve(dir))) {
                        walk.filter(f -> f.toString().endsWith(suffix)).forEach(this::checkJson);
                    } catch (java.nio.file.NoSuchFileException ignored) {
                        // this resource root has no such directory
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                }
            }
        }
    }

    private void checkJson(Path p) {
        try {
            LabContext.parse(p);
        } catch (IOException | RuntimeException e) {
            invalidJson.put(ctx.rel(p), e.getMessage());
        }
    }

    /** A JSON resource (path relative to a resource root), or empty if missing or invalid. */
    public Optional<JsonElement> json(String rel) {
        return ctx.modResource(rel).flatMap(p -> {
            try {
                return Optional.of(LabContext.parse(p));
            } catch (IOException | RuntimeException e) {
                return Optional.empty();
            }
        });
    }

    public Optional<Path> blockstateFile(String id) {
        return ctx.modAsset(NS, "blockstates/" + id + ".json");
    }

    public Optional<Path> itemDefinitionFile(String id) {
        return ctx.modAsset(NS, "items/" + id + ".json");
    }

    public Optional<Path> lootTableFile(String blockId) {
        return ctx.modResource("data/" + NS + "/loot_table/blocks/" + blockId + ".json");
    }

    /** Ids of all blockstate files ({@code impmat} namespace). */
    public List<String> blockstateIds() {
        return stripped(ctx.listResources("assets/" + NS + "/blockstates", ".json"), "assets/" + NS + "/blockstates/");
    }

    public List<String> itemDefinitionIds() {
        return stripped(ctx.listResources("assets/" + NS + "/items", ".json"), "assets/" + NS + "/items/");
    }

    /** Ids such as {@code impmat:block/tin_ore} for every mod model file. */
    public List<ResourceId> modModelIds() {
        List<ResourceId> out = new ArrayList<>();
        for (String s : stripped(ctx.listResources("assets/" + NS + "/models", ".json"), "assets/" + NS + "/models/")) {
            out.add(new ResourceId(NS, s));
        }
        return out;
    }

    private static List<String> stripped(List<String> rels, String prefix) {
        Set<String> out = new TreeSet<>();
        for (String r : rels) {
            out.add(r.substring(prefix.length(), r.length() - ".json".length()));
        }
        return new ArrayList<>(out);
    }

    /** Model ids referenced by a blockstate or item model definition: every {@code "model"} string and special {@code "base"}. */
    public static Set<ResourceId> modelRefs(JsonElement json) {
        Set<ResourceId> out = new LinkedHashSet<>();
        collectModelRefs(json, out);
        return out;
    }

    private static void collectModelRefs(JsonElement e, Set<ResourceId> out) {
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(c -> collectModelRefs(c, out));
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            for (Map.Entry<String, JsonElement> m : o.entrySet()) {
                if ((m.getKey().equals("model") || m.getKey().equals("base")) && m.getValue().isJsonPrimitive()) {
                    out.add(ResourceId.parse(m.getValue().getAsString()));
                } else {
                    collectModelRefs(m.getValue(), out);
                }
            }
        }
    }

    public Set<ResourceId> blockstateModels(String id) {
        return json("assets/" + NS + "/blockstates/" + id + ".json").map(AssetIndex::modelRefs).orElse(Set.of());
    }

    public Set<ResourceId> itemDefinitionModels(String id) {
        return json("assets/" + NS + "/items/" + id + ".json").map(AssetIndex::modelRefs).orElse(Set.of());
    }

    /** Concrete texture ids used by a model after resolving its parent chain. */
    public Set<ResourceId> texturesOf(ResourceId model) {
        Set<ResourceId> out = new TreeSet<>();
        Map<String, String> t = models.chain(model).textures();
        for (String ref : t.values()) {
            String v = Models.resolve(t, ref);
            if (v != null) out.add(ResourceId.parse(v));
        }
        return out;
    }

    /** Model prefixes named in Java string literals (e.g. {@code "block/rich_"} for standalone models). */
    public Set<String> javaModelPrefixes() {
        Set<String> out = new TreeSet<>();
        Path src = ctx.root().resolve("src/main/java");
        if (!src.toFile().isDirectory()) return out;
        try (var walk = java.nio.file.Files.walk(src)) {
            for (Path p : (Iterable<Path>) walk.filter(f -> f.toString().endsWith(".java"))::iterator) {
                var m = java.util.regex.Pattern.compile("\"((?:block|item)/[a-z0-9_/.]*)\"")
                        .matcher(Registrations.stripComments(java.nio.file.Files.readString(p)));
                while (m.find()) out.add(m.group(1));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out;
    }
}
