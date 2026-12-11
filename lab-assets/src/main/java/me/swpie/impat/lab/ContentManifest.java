package me.swpie.impat.lab;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Writes {@code content.json} and {@code content.md}: every registered block and item with its blockstate, models,
 * textures, lang name, loot table, recipes that produce or use it, and tags, plus a {@code gaps} list (all check
 * findings, allow-listed or not, and informational gaps such as unreferenced assets).
 *
 * <p>Usage: {@code ContentManifest <output dir>} (default {@code lab-assets/build/lab}).
 */
public final class ContentManifest {
    public static void main(String[] args) throws IOException {
        try (LabContext ctx = LabContext.fromEnvironment()) {
            Path out = args.length > 0 ? Path.of(args[0]) : ctx.root().resolve("lab-assets/build/lab");
            Files.createDirectories(out);
            JsonObject manifest = build(ctx, Allowlist.fromEnvironment(ctx.root()));
            Files.writeString(out.resolve("content.json"),
                    new GsonBuilder().setPrettyPrinting().serializeNulls().disableHtmlEscaping().create().toJson(manifest) + "\n");
            Files.writeString(out.resolve("content.md"), markdown(manifest));
            JsonArray gaps = manifest.getAsJsonArray("gaps");
            System.out.println("Wrote " + out.resolve("content.json") + " and content.md: "
                    + manifest.getAsJsonArray("blocks").size() + " blocks, " + manifest.getAsJsonArray("items").size()
                    + " items, " + gaps.size() + " gaps");
        }
    }

    public static JsonObject build(LabContext ctx, Allowlist allowlist) {
        AssetIndex index = new AssetIndex(ctx);
        DataIndex data = new DataIndex(ctx);
        AssetChecks checks = new AssetChecks(index);
        List<Finding> findings = checks.all();
        Registrations reg = index.registrations;

        JsonObject root = new JsonObject();
        root.addProperty("mod", AssetIndex.NS);
        root.addProperty("registrationSource", ctx.rel(reg.source));
        root.addProperty("vanillaJar", ctx.vanillaJarPath() == null ? null : ctx.rel(ctx.vanillaJarPath()));
        root.add("resourceRoots", strings(ctx.resourceRoots().stream().map(ctx::rel).toList()));

        JsonArray blocks = new JsonArray();
        for (Registrations.Block b : reg.blocks.values()) {
            String id = AssetIndex.NS + ":" + b.id();
            JsonObject o = new JsonObject();
            o.addProperty("id", id);
            o.addProperty("javaField", b.field());
            o.addProperty("registeredAt", "ImperfectMaterials.java:" + b.line());
            o.addProperty("blockstate", index.blockstateFile(b.id()).map(ctx::rel).orElse(null));
            Set<ResourceId> models = index.blockstateModels(b.id());
            o.add("models", ids(models));
            o.add("textures", ids(textures(index, models)));
            String item = reg.items.values().stream().filter(i -> b.id().equals(i.blockId())).map(i -> AssetIndex.NS + ":" + i.id())
                    .findFirst().orElse(null);
            o.addProperty("item", item);
            o.addProperty("langKey", "block.impmat." + b.id());
            o.addProperty("name", index.lang.get("block.impmat." + b.id()));
            Optional<Path> loot = index.lootTableFile(b.id());
            o.addProperty("lootTable", loot.map(ctx::rel).orElse(null));
            JsonObject lootJson = data.lootTables.get(AssetIndex.NS + ":blocks/" + b.id());
            o.add("lootDrops", strings(lootJson == null ? List.of() : DataIndex.drops(lootJson)));
            o.add("blockTags", strings(data.tagsOf("block", id)));
            o.add("gaps", findingsFor(findings, id));
            blocks.add(o);
        }
        root.add("blocks", blocks);

        JsonArray items = new JsonArray();
        List<Finding> info = new ArrayList<>();
        for (Registrations.Item it : reg.items.values()) {
            String id = AssetIndex.NS + ":" + it.id();
            JsonObject o = new JsonObject();
            o.addProperty("id", id);
            o.addProperty("javaField", it.field());
            o.addProperty("registeredAt", "ImperfectMaterials.java:" + it.line());
            o.addProperty("block", it.isBlockItem() ? AssetIndex.NS + ":" + it.blockId() : null);
            o.addProperty("itemDefinition", index.itemDefinitionFile(it.id()).map(ctx::rel).orElse(null));
            Set<ResourceId> models = index.itemDefinitionModels(it.id());
            o.add("models", ids(models));
            o.add("textures", ids(textures(index, models)));
            String langKey = it.isBlockItem() ? "block.impmat." + it.blockId() : "item.impmat." + it.id();
            o.addProperty("langKey", langKey);
            o.addProperty("name", index.lang.get(langKey));
            Set<String> itemTags = data.tagsOf("item", id);
            o.add("itemTags", strings(itemTags));

            JsonArray produced = new JsonArray();
            JsonArray used = new JsonArray();
            for (Map.Entry<String, JsonObject> r : data.recipes.entrySet()) {
                JsonObject recipe = r.getValue();
                String type = recipe.has("type") ? recipe.get("type").getAsString() : null;
                if (id.equals(Optional.ofNullable(DataIndex.resultOf(recipe)).map(s -> ResourceId.parse(s).toString()).orElse(null))) {
                    JsonObject p = new JsonObject();
                    p.addProperty("recipe", r.getKey());
                    p.addProperty("type", type);
                    JsonElement res = recipe.get("result");
                    p.addProperty("count", res.isJsonObject() && res.getAsJsonObject().has("count") ? res.getAsJsonObject().get("count").getAsInt() : 1);
                    produced.add(p);
                }
                Set<String> via = new LinkedHashSet<>();
                for (String ing : DataIndex.ingredientsOf(recipe)) {
                    if (ing.startsWith("#") ? itemTags.contains(ResourceId.parse(ing.substring(1)).toString())
                            : ResourceId.parse(ing).toString().equals(id)) {
                        via.add(ing.startsWith("#") ? ing : "direct");
                    }
                }
                if (!via.isEmpty()) {
                    JsonObject u = new JsonObject();
                    u.addProperty("recipe", r.getKey());
                    u.addProperty("type", type);
                    u.add("via", strings(via));
                    used.add(u);
                }
            }
            o.add("recipesProducing", produced);
            o.add("recipesUsing", used);
            Set<String> droppedBy = new TreeSet<>();
            data.lootTables.forEach((tid, json) -> {
                if (DataIndex.drops(json).contains(id)) droppedBy.add(tid);
            });
            o.add("droppedBy", strings(droppedBy));
            if (produced.isEmpty() && droppedBy.isEmpty()) {
                info.add(new Finding("no-data-source", id, "no recipe produces it and no loot table drops it"
                        + " (it may come from Java code, e.g. a machine or loot modifier)"));
            }
            o.add("gaps", findingsFor(findings, id));
            items.add(o);
        }
        root.add("items", items);

        info.addAll(unreferenced(index, checks, reg));
        JsonArray gaps = new JsonArray();
        for (Finding f : findings) gaps.add(gap(f, allowlist.allows(f) ? "allow-listed" : "error", allowlist.reason(f)));
        for (Finding f : info) gaps.add(gap(f, "info", null));
        root.add("gaps", gaps);
        root.add("unverified", strings(checks.notes));
        return root;
    }

    private static List<Finding> unreferenced(AssetIndex index, AssetChecks checks, Registrations reg) {
        List<Finding> out = new ArrayList<>();
        Set<ResourceId> used = new TreeSet<>(checks.concreteModels());
        for (ResourceId m : new ArrayList<>(used)) {
            for (Models.Model link : index.models.chain(m).models()) used.add(link.id());
        }
        Set<ResourceId> usedTextures = new TreeSet<>();
        for (ResourceId m : index.modModelIds()) {
            index.models.load(m).ifPresent(model -> {
                JsonObject t = model.json().getAsJsonObject("textures");
                if (t != null) t.entrySet().forEach(e -> {
                    String v = Models.textureValue(e.getValue());
                    if (v != null && !v.startsWith("#")) usedTextures.add(ResourceId.parse(v));
                });
            });
        }
        for (ResourceId m : index.modModelIds()) {
            if (!used.contains(m)) {
                out.add(new Finding("unreferenced-model", m.toString(),
                        "not used by any blockstate, item definition, parent chain or Java model path"));
            }
        }
        for (String rel : index.ctx.listResources("assets/impmat/textures", ".png")) {
            ResourceId t = new ResourceId(AssetIndex.NS, rel.substring("assets/impmat/textures/".length(), rel.length() - 4));
            if (!usedTextures.contains(t)) {
                out.add(new Finding("unreferenced-texture", t.toString(), "no mod model names this texture (Java code may still use it)"));
            }
        }
        for (String id : index.blockstateIds()) {
            if (!reg.blocks.containsKey(id)) {
                out.add(new Finding("unregistered-asset", AssetIndex.NS + ":" + id, "blockstate without a block registration found by the parser"));
            }
        }
        for (String id : index.itemDefinitionIds()) {
            if (!reg.items.containsKey(id)) {
                out.add(new Finding("unregistered-asset", AssetIndex.NS + ":" + id, "item definition without an item registration found by the parser"));
            }
        }
        return out;
    }

    private static Set<ResourceId> textures(AssetIndex index, Collection<ResourceId> models) {
        Set<ResourceId> out = new TreeSet<>();
        for (ResourceId m : models) out.addAll(index.texturesOf(m));
        return out;
    }

    private static JsonArray findingsFor(List<Finding> findings, String id) {
        JsonArray a = new JsonArray();
        for (Finding f : findings) {
            if (f.subject().equals(id) || f.subject().startsWith(id + " ")) a.add(f.toString());
        }
        return a;
    }

    private static JsonObject gap(Finding f, String severity, String reason) {
        JsonObject g = new JsonObject();
        g.addProperty("severity", severity);
        g.addProperty("check", f.check());
        g.addProperty("subject", f.subject());
        g.addProperty("detail", f.detail());
        if (reason != null) g.addProperty("allowlistReason", reason);
        return g;
    }

    private static JsonArray ids(Collection<ResourceId> ids) {
        return strings(ids.stream().map(ResourceId::toString).toList());
    }

    private static JsonArray strings(Collection<String> values) {
        JsonArray a = new JsonArray();
        values.forEach(v -> a.add(new JsonPrimitive(v)));
        return a;
    }

    // ---- Markdown ---------------------------------------------------------------------------------------------

    static String markdown(JsonObject m) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Imperfect Materials content manifest\n\n");
        sb.append("Generated by `./gradlew :lab-assets:manifest` from `").append(m.get("registrationSource").getAsString())
                .append("` and ").append(join(m.getAsJsonArray("resourceRoots"))).append(". Vanilla jar: ")
                .append(m.get("vanillaJar").isJsonNull() ? "not found (minecraft: references unverified)" : "`" + m.get("vanillaJar").getAsString() + "`")
                .append(".\n\n");

        sb.append("## Blocks\n\n| Block | Name | Blockstate | Models | Textures | Loot table (drops) | Tags | Gaps |\n|---|---|---|---|---|---|---|---|\n");
        for (JsonElement e : m.getAsJsonArray("blocks")) {
            JsonObject b = e.getAsJsonObject();
            sb.append("| `").append(str(b, "id")).append("` | ").append(orMissing(b, "name")).append(" | ")
                    .append(present(b, "blockstate")).append(" | ").append(short_(b.getAsJsonArray("models"))).append(" | ")
                    .append(short_(b.getAsJsonArray("textures"))).append(" | ")
                    .append(b.get("lootTable").isJsonNull() ? "**missing**" : "yes (" + short_(b.getAsJsonArray("lootDrops")) + ")")
                    .append(" | ").append(short_(b.getAsJsonArray("blockTags"))).append(" | ").append(b.getAsJsonArray("gaps").size())
                    .append(" |\n");
        }

        sb.append("\n## Items\n\n| Item | Name | Item model definition | Models | Textures | Made by | Used in | Dropped by | Tags | Gaps |\n|---|---|---|---|---|---|---|---|---|---|\n");
        for (JsonElement e : m.getAsJsonArray("items")) {
            JsonObject i = e.getAsJsonObject();
            List<String> made = new ArrayList<>();
            for (JsonElement r : i.getAsJsonArray("recipesProducing")) made.add(r.getAsJsonObject().get("recipe").getAsString());
            List<String> usedIn = new ArrayList<>();
            for (JsonElement r : i.getAsJsonArray("recipesUsing")) usedIn.add(r.getAsJsonObject().get("recipe").getAsString());
            sb.append("| `").append(str(i, "id")).append("` | ").append(orMissing(i, "name")).append(" | ")
                    .append(present(i, "itemDefinition")).append(" | ").append(short_(i.getAsJsonArray("models"))).append(" | ")
                    .append(short_(i.getAsJsonArray("textures"))).append(" | ").append(made.isEmpty() ? "-" : String.join(", ", made))
                    .append(" | ").append(usedIn.isEmpty() ? "-" : String.join(", ", usedIn)).append(" | ")
                    .append(short_(i.getAsJsonArray("droppedBy"))).append(" | ").append(short_(i.getAsJsonArray("itemTags")))
                    .append(" | ").append(i.getAsJsonArray("gaps").size()).append(" |\n");
        }

        sb.append("\n## Gaps\n\n");
        for (String severity : List.of("error", "allow-listed", "info")) {
            List<JsonObject> list = new ArrayList<>();
            for (JsonElement e : m.getAsJsonArray("gaps")) {
                if (e.getAsJsonObject().get("severity").getAsString().equals(severity)) list.add(e.getAsJsonObject());
            }
            sb.append("### ").append(severity).append(" (").append(list.size()).append(")\n\n");
            if (list.isEmpty()) sb.append("None.\n");
            for (JsonObject g : list) {
                sb.append("- **").append(str(g, "check")).append("** `").append(str(g, "subject")).append("`: ")
                        .append(str(g, "detail").replace("\n      ", "\n  - "));
                if (g.has("allowlistReason")) sb.append("\n  - allow-list: ").append(str(g, "allowlistReason"));
                sb.append('\n');
            }
            sb.append('\n');
        }
        JsonArray unverified = m.getAsJsonArray("unverified");
        sb.append("## Unverified references (").append(unverified.size()).append(")\n\n");
        if (unverified.isEmpty()) sb.append("None.\n");
        for (JsonElement e : unverified) sb.append("- ").append(e.getAsString()).append('\n');
        return sb.toString();
    }

    private static String str(JsonObject o, String k) {
        return o.get(k) == null || o.get(k).isJsonNull() ? "" : o.get(k).getAsString();
    }

    private static String orMissing(JsonObject o, String k) {
        return o.get(k).isJsonNull() ? "**missing**" : o.get(k).getAsString();
    }

    private static String present(JsonObject o, String k) {
        return o.get(k).isJsonNull() ? "**missing**" : "yes";
    }

    private static String join(JsonArray a) {
        List<String> s = new ArrayList<>();
        a.forEach(e -> s.add("`" + e.getAsString() + "`"));
        return String.join(", ", s);
    }

    private static String short_(JsonArray a) {
        if (a.isEmpty()) return "-";
        List<String> s = new ArrayList<>();
        a.forEach(e -> s.add(e.getAsString().replace("impmat:", "")));
        return String.join(", ", s);
    }
}
