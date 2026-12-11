package me.swpie.impat.lab;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Loads block/item models from the mod's resources or the vanilla jar and resolves parents and texture variables. */
public final class Models {
    public enum Status { FOUND, MISSING, UNVERIFIED }

    /** A loaded model; {@code file} is null for models read from the vanilla jar. */
    public record Model(ResourceId id, Path file, JsonObject json) {
        public boolean fromMod() {
            return file != null;
        }
    }

    /** The parent chain, child first. {@code brokenParent} names a parent that is missing or could not be checked. */
    public record Chain(List<Model> models, ResourceId brokenParent, Status brokenStatus) {
        public Map<String, String> textures() {
            Map<String, String> merged = new LinkedHashMap<>();
            for (int i = models.size() - 1; i >= 0; i--) {
                JsonObject t = models.get(i).json().getAsJsonObject("textures");
                if (t == null) continue;
                for (Map.Entry<String, JsonElement> e : t.entrySet()) {
                    String v = textureValue(e.getValue());
                    if (v != null) merged.put(e.getKey(), v);
                }
            }
            return merged;
        }

        /** Elements of the nearest model in the chain that declares them, or null. */
        public JsonArray elements() {
            for (Model m : models) {
                if (m.json().has("elements")) return m.json().getAsJsonArray("elements");
            }
            return null;
        }

        public boolean isGenerated() {
            for (Model m : models) {
                String id = m.id().toString();
                if (id.equals("minecraft:item/generated") || id.equals("minecraft:builtin/generated")) return true;
            }
            return brokenParent != null && (brokenParent.toString().equals("minecraft:item/generated")
                    || brokenParent.toString().equals("minecraft:builtin/generated"));
        }
    }

    private final LabContext ctx;
    private final Map<ResourceId, Optional<Model>> cache = new HashMap<>();

    public Models(LabContext ctx) {
        this.ctx = ctx;
    }

    /** Texture values are strings or, since 1.21.x, objects with a {@code sprite} field. */
    public static String textureValue(JsonElement e) {
        if (e.isJsonPrimitive()) return e.getAsString();
        if (e.isJsonObject() && e.getAsJsonObject().has("sprite")) return e.getAsJsonObject().get("sprite").getAsString();
        return null;
    }

    public Status status(ResourceId id) {
        if (load(id).isPresent()) return Status.FOUND;
        if (id.isMod()) return Status.MISSING;
        if (id.isVanilla() && ctx.hasVanillaJar()) {
            // Built-in pseudo-models have no JSON file.
            return id.path().startsWith("builtin/") ? Status.FOUND : Status.MISSING;
        }
        return Status.UNVERIFIED;
    }

    public Optional<Model> load(ResourceId id) {
        return cache.computeIfAbsent(id, this::read);
    }

    private Optional<Model> read(ResourceId id) {
        String rel = "models/" + id.path() + ".json";
        Optional<Path> modFile = ctx.modAsset(id.namespace(), rel);
        if (modFile.isPresent()) {
            try {
                JsonElement e = LabContext.parse(modFile.get());
                return e.isJsonObject() ? Optional.of(new Model(id, modFile.get(), e.getAsJsonObject())) : Optional.empty();
            } catch (IOException | RuntimeException ex) {
                return Optional.empty();
            }
        }
        return ctx.vanillaJson("assets/" + id.namespace() + "/" + rel)
                .filter(JsonElement::isJsonObject)
                .map(e -> new Model(id, null, e.getAsJsonObject()));
    }

    public Chain chain(ResourceId id) {
        List<Model> list = new ArrayList<>();
        ResourceId current = id;
        for (int depth = 0; depth < 32 && current != null; depth++) {
            Optional<Model> m = load(current);
            if (m.isEmpty()) {
                return new Chain(list, current, status(current));
            }
            list.add(m.get());
            JsonElement parent = m.get().json().get("parent");
            current = parent == null ? null : ResourceId.parse(parent.getAsString());
            if (current != null && current.path().startsWith("builtin/")) {
                return new Chain(list, null, null);
            }
        }
        return new Chain(list, null, null);
    }

    /** Follows {@code #var} references; returns the texture id, or null when a variable is undefined or loops. */
    public static String resolve(Map<String, String> textures, String ref) {
        String v = ref;
        for (int i = 0; i < 16 && v != null && v.startsWith("#"); i++) {
            v = textures.get(v.substring(1));
        }
        return v == null || v.startsWith("#") ? null : v;
    }

    public Status textureStatus(ResourceId tex) {
        String rel = "textures/" + tex.path() + ".png";
        if (ctx.modAsset(tex.namespace(), rel).isPresent()) return Status.FOUND;
        if (tex.isMod()) return Status.MISSING;
        if (tex.isVanilla() && ctx.hasVanillaJar()) {
            return ctx.vanillaHas("assets/minecraft/" + rel) ? Status.FOUND : Status.MISSING;
        }
        return Status.UNVERIFIED;
    }
}
