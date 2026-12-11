package me.swpie.impat.lab;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Tags, recipes and loot tables from the mod's data packs (all namespaces under {@code data/}). */
public final class DataIndex {
    /** type ("block" or "item") -> tag id -> raw values ({@code "#ns:tag"} for nested tags). */
    public final Map<String, Map<String, List<String>>> tags = new TreeMap<>();
    public final Map<String, JsonObject> recipes = new TreeMap<>();
    public final Map<String, JsonObject> lootTables = new TreeMap<>();

    public DataIndex(LabContext ctx) {
        for (String rel : ctx.listResources("data", ".json")) {
            String[] parts = rel.split("/", 4); // data, ns, kind, rest
            if (parts.length < 4) continue;
            String ns = parts[1], kind = parts[2], rest = parts[3];
            JsonElement json;
            try {
                json = LabContext.parse(ctx.modResource(rel).orElseThrow());
            } catch (IOException | RuntimeException e) {
                continue; // reported by json-valid
            }
            if (!json.isJsonObject()) continue;
            String path = rest.substring(0, rest.length() - ".json".length());
            switch (kind) {
                case "tags" -> {
                    int slash = path.indexOf('/');
                    if (slash < 0) continue;
                    String type = path.substring(0, slash);
                    List<String> values = new ArrayList<>();
                    if (json.getAsJsonObject().has("values")) {
                        for (JsonElement v : json.getAsJsonObject().getAsJsonArray("values")) {
                            values.add(v.isJsonObject() ? v.getAsJsonObject().get("id").getAsString() : v.getAsString());
                        }
                    }
                    tags.computeIfAbsent(type, k -> new TreeMap<>()).put(ns + ":" + path.substring(slash + 1), values);
                }
                case "recipe" -> recipes.put(ns + ":" + path, json.getAsJsonObject());
                case "loot_table" -> lootTables.put(ns + ":" + path, json.getAsJsonObject());
                default -> { }
            }
        }
    }

    /** Tags of the given type that contain the id, directly or through nested tags (mod data only). */
    public Set<String> tagsOf(String type, String id) {
        Set<String> out = new TreeSet<>();
        Map<String, List<String>> byTag = tags.getOrDefault(type, Map.of());
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Map.Entry<String, List<String>> e : byTag.entrySet()) {
                if (out.contains(e.getKey())) continue;
                for (String v : e.getValue()) {
                    if (v.equals(id) || (v.startsWith("#") && out.contains(v.substring(1)))) {
                        out.add(e.getKey());
                        changed = true;
                        break;
                    }
                }
            }
        }
        return out;
    }

    /** The item a recipe produces: {@code result.id}, {@code result.item} or a string {@code result}. */
    public static String resultOf(JsonObject recipe) {
        JsonElement r = recipe.get("result");
        if (r == null) return null;
        if (r.isJsonPrimitive()) return r.getAsString();
        if (r.isJsonObject()) {
            JsonObject o = r.getAsJsonObject();
            if (o.has("id")) return o.get("id").getAsString();
            if (o.has("item")) return o.get("item").getAsString();
        }
        return null;
    }

    /** Every item id or {@code #tag} string in a recipe outside its result. */
    public static Set<String> ingredientsOf(JsonObject recipe) {
        Set<String> out = new LinkedHashSet<>();
        for (Map.Entry<String, JsonElement> e : recipe.entrySet()) {
            if (e.getKey().equals("result") || e.getKey().equals("type") || e.getKey().equals("category")
                    || e.getKey().equals("group") || e.getKey().equals("pattern")) continue;
            strings(e.getValue(), out, null);
        }
        return out;
    }

    private static void strings(JsonElement e, Set<String> out, String key) {
        if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
            String s = e.getAsString();
            if ("tag".equals(key) && !s.startsWith("#")) s = "#" + s;
            if (s.contains(":") || s.startsWith("#")) out.add(s);
        } else if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(c -> strings(c, out, key));
        } else if (e.isJsonObject()) {
            e.getAsJsonObject().entrySet().forEach(m -> strings(m.getValue(), out, m.getKey()));
        }
    }

    /** Item ids named by {@code minecraft:item} loot entries. */
    public static Set<String> drops(JsonElement e) {
        Set<String> out = new TreeSet<>();
        collectDrops(e, out);
        return out;
    }

    private static void collectDrops(JsonElement e, Set<String> out) {
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(c -> collectDrops(c, out));
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("type") && o.get("type").getAsString().matches("(minecraft:)?item") && o.has("name")) {
                out.add(ResourceId.parse(o.get("name").getAsString()).toString());
            }
            o.entrySet().forEach(m -> collectDrops(m.getValue(), out));
        }
    }
}
