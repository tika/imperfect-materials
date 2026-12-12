package me.swpie.impat.lab;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Static checks over the mod's assets. Each method returns findings for one check id; {@link #notes} collects
 * references that could not be verified (for example {@code minecraft:} refs when no vanilla jar is found).
 */
public final class AssetChecks {
    public static final List<String> CHECK_IDS = List.of(
            "json-valid", "blockstate-model", "item-definition-model", "model-parent", "model-texture",
            "uv-density", "coplanar-faces", "registration", "sound-file", "sound-mono", "sound-registered",
            "sound-subtitle", "texture-png", "texture-size", "texture-animation");

    private static final double EPS = 1e-4;

    private final AssetIndex index;
    private final Models models;
    public final Set<String> notes = new TreeSet<>();

    public AssetChecks(AssetIndex index) {
        this.index = index;
        this.models = index.models;
    }

    public List<Finding> all() {
        List<Finding> out = new ArrayList<>();
        for (String id : CHECK_IDS) out.addAll(run(id));
        return out;
    }

    public List<Finding> run(String check) {
        return switch (check) {
            case "json-valid" -> jsonValid();
            case "blockstate-model" -> blockstateModels();
            case "item-definition-model" -> itemDefinitionModels();
            case "model-parent" -> modelParents();
            case "model-texture" -> modelTextures();
            case "uv-density" -> uvDensity();
            case "coplanar-faces" -> coplanarFaces();
            case "registration" -> registrations();
            case "sound-file", "sound-mono", "sound-registered", "sound-subtitle" ->
                    sounds().stream().filter(f -> f.check().equals(check)).toList();
            case "texture-png", "texture-size", "texture-animation" ->
                    textures().stream().filter(f -> f.check().equals(check)).toList();
            default -> throw new IllegalArgumentException(check);
        };
    }

    // ---- JSON ---------------------------------------------------------------------------------------------

    List<Finding> jsonValid() {
        List<Finding> out = new ArrayList<>();
        index.invalidJson.forEach((file, err) -> out.add(new Finding("json-valid", file, err)));
        return out;
    }

    // ---- Blockstates and item model definitions ----------------------------------------------------------

    List<Finding> blockstateModels() {
        List<Finding> out = new ArrayList<>();
        for (String id : index.blockstateIds()) {
            for (ResourceId model : index.blockstateModels(id)) {
                checkModelRef("blockstate-model", "assets/impmat/blockstates/" + id + ".json", NSid(id), model, out);
            }
        }
        return out;
    }

    List<Finding> itemDefinitionModels() {
        List<Finding> out = new ArrayList<>();
        for (String id : index.itemDefinitionIds()) {
            Set<ResourceId> refs = index.itemDefinitionModels(id);
            if (refs.isEmpty()) {
                out.add(new Finding("item-definition-model", NSid(id) + " -> (none)",
                        "assets/impmat/items/" + id + ".json references no model"));
            }
            for (ResourceId model : refs) {
                checkModelRef("item-definition-model", "assets/impmat/items/" + id + ".json", NSid(id), model, out);
            }
        }
        return out;
    }

    private void checkModelRef(String check, String file, String owner, ResourceId model, List<Finding> out) {
        switch (models.status(model)) {
            case MISSING -> out.add(new Finding(check, owner + " -> " + model,
                    file + " references model " + model + " but "
                            + (model.isMod() ? "assets/" + model.namespace() + "/models/" + model.path() + ".json does not exist"
                            : "the vanilla jar has no assets/minecraft/models/" + model.path() + ".json")));
            case UNVERIFIED -> notes.add("unverified model ref " + model + " in " + file
                    + (model.isVanilla() ? " (no vanilla jar found)" : " (namespace " + model.namespace() + " not checked)"));
            case FOUND -> { }
        }
    }

    private static String NSid(String id) {
        return AssetIndex.NS + ":" + id;
    }

    // ---- Models -------------------------------------------------------------------------------------------

    List<Finding> modelParents() {
        List<Finding> out = new ArrayList<>();
        for (ResourceId id : index.modModelIds()) {
            Models.Chain chain = models.chain(id);
            if (chain.models().isEmpty()) continue; // invalid JSON, reported by json-valid
            if (chain.brokenParent() != null && chain.brokenStatus() == Models.Status.MISSING) {
                out.add(new Finding("model-parent", id.toString(), "parent chain reaches missing model " + chain.brokenParent()));
            } else if (chain.brokenParent() != null) {
                notes.add("unverified parent " + chain.brokenParent() + " of " + id);
            }
        }
        return out;
    }

    /** Models that the game renders directly: referenced by blockstates, item definitions, or Java string prefixes. */
    public Set<ResourceId> concreteModels() {
        Set<ResourceId> out = new TreeSet<>();
        for (String id : index.blockstateIds()) out.addAll(index.blockstateModels(id));
        for (String id : index.itemDefinitionIds()) out.addAll(index.itemDefinitionModels(id));
        Set<String> prefixes = index.javaModelPrefixes();
        for (ResourceId m : index.modModelIds()) {
            for (String p : prefixes) {
                if (m.path().startsWith(p)) out.add(m);
            }
        }
        return out;
    }

    public Set<ResourceId> blockstateModelSet() {
        Set<ResourceId> out = new TreeSet<>();
        for (String id : index.blockstateIds()) out.addAll(index.blockstateModels(id));
        return out;
    }

    List<Finding> modelTextures() {
        List<Finding> out = new ArrayList<>();
        // 1. Every literal texture in a mod model file exists.
        for (ResourceId id : index.modModelIds()) {
            Optional<Models.Model> m = models.load(id);
            if (m.isEmpty()) continue;
            JsonObject textures = m.get().json().getAsJsonObject("textures");
            if (textures == null) continue;
            for (Map.Entry<String, JsonElement> e : textures.entrySet()) {
                String v = Models.textureValue(e.getValue());
                if (v == null || v.startsWith("#")) continue;
                ResourceId tex = ResourceId.parse(v);
                switch (models.textureStatus(tex)) {
                    case MISSING -> out.add(new Finding("model-texture", id + " " + e.getKey(),
                            index.ctx.rel(m.get().file()) + " texture \"" + e.getKey() + "\" = " + tex
                                    + " but assets/" + tex.namespace() + "/textures/" + tex.path() + ".png does not exist"));
                    case UNVERIFIED -> notes.add("unverified texture " + tex + " in " + id);
                    case FOUND -> { }
                }
            }
        }
        // 2. In models the game renders, every face variable (and particle, for block models) resolves.
        Set<ResourceId> blockModels = blockstateModelSet();
        for (ResourceId id : concreteModels()) {
            if (!id.isMod()) continue;
            Models.Chain chain = models.chain(id);
            if (chain.models().isEmpty()) continue;
            boolean complete = chain.brokenParent() == null;
            Map<String, String> tex = chain.textures();
            Set<String> needed = new LinkedHashSet<>();
            JsonArray elements = chain.elements();
            if (elements != null) {
                for (JsonElement el : elements) {
                    JsonObject faces = el.getAsJsonObject().getAsJsonObject("faces");
                    if (faces == null) continue;
                    for (Map.Entry<String, JsonElement> f : faces.entrySet()) {
                        JsonElement t = f.getValue().getAsJsonObject().get("texture");
                        if (t != null) needed.add(t.getAsString());
                    }
                }
            }
            if (chain.isGenerated() && !tex.containsKey("layer0")) {
                out.add(new Finding("model-texture", id + " layer0", "generated item model defines no layer0 texture"));
            }
            if (blockModels.contains(id)) needed.add("#particle");
            for (String ref : needed) {
                String resolved = ref.startsWith("#") ? Models.resolve(tex, ref) : ref;
                if (resolved == null) {
                    if (complete) {
                        out.add(new Finding("model-texture", id + " " + ref,
                                "texture variable " + ref + " does not resolve through the parent chain " + chainNames(chain)));
                    } else {
                        notes.add("cannot resolve " + ref + " in " + id + ": parent " + chain.brokenParent() + " unverified");
                    }
                } else if (models.textureStatus(ResourceId.parse(resolved)) == Models.Status.MISSING) {
                    out.add(new Finding("model-texture", id + " " + ref, ref + " resolves to missing texture " + resolved));
                }
            }
        }
        return out;
    }

    private static String chainNames(Models.Chain chain) {
        List<String> names = new ArrayList<>();
        for (Models.Model m : chain.models()) names.add(m.id().toString());
        return String.join(" -> ", names);
    }

    // ---- UV density ---------------------------------------------------------------------------------------

    /**
     * README rule: at 16x16 density, one texture pixel per model unit on each axis, so a face's UV rectangle has the
     * face's size. Face size: north/south = x by y, east/west = z by y, up/down = x by z. A face rotation of 90 or
     * 270 swaps the UV axes. Faces without explicit {@code uv} are auto-mapped by the game and skipped.
     */
    List<Finding> uvDensity() {
        List<Finding> out = new ArrayList<>();
        for (ResourceId id : index.modModelIds()) {
            Optional<Models.Model> m = models.load(id);
            if (m.isEmpty() || !m.get().json().has("elements")) continue;
            List<String> problems = uvProblems(m.get().json().getAsJsonArray("elements"));
            if (!problems.isEmpty()) {
                out.add(new Finding("uv-density", id.toString(), index.ctx.rel(m.get().file()) + ": "
                        + problems.size() + " face(s) off 1 texel per unit:\n      " + String.join("\n      ", problems)));
            }
        }
        return out;
    }

    // ---- Coplanar overlapping faces (Z-fighting) ----------------------------------------------------------

    List<Finding> coplanarFaces() {
        List<Finding> out = new ArrayList<>();
        for (ResourceId id : index.modModelIds()) {
            Optional<Models.Model> m = models.load(id);
            if (m.isEmpty() || !m.get().json().has("elements")) continue;
            List<String> problems = coplanarFaceProblems(m.get().json().getAsJsonArray("elements"));
            if (!problems.isEmpty()) {
                out.add(new Finding("coplanar-faces", id.toString(), index.ctx.rel(m.get().file()) + ": "
                        + problems.size() + " overlapping coplanar face pair(s):\n      " + String.join("\n      ", problems)));
            }
        }
        return out;
    }

    private record FaceRect(int element, String rotKey, String dir, double plane, double u1, double v1, double u2, double v2) {}

    private static String rotationKey(JsonObject el) {
        if (!el.has("rotation")) return "";
        JsonObject rot = el.getAsJsonObject("rotation");
        double angle = rot.has("angle") ? rot.get("angle").getAsDouble() : 0.0;
        if (Math.abs(angle) <= EPS) return "";
        String axis = rot.has("axis") ? rot.get("axis").getAsString() : "";
        double[] origin = rot.has("origin") ? vec(rot.getAsJsonArray("origin")) : new double[]{0, 0, 0};
        return String.format(Locale.ROOT, "%s:%.4f:%.4f,%.4f,%.4f", axis, angle, origin[0], origin[1], origin[2]);
    }

    public static List<String> coplanarFaceProblems(JsonArray elements) {
        List<FaceRect> rects = new ArrayList<>();
        for (int i = 0; i < elements.size(); i++) {
            JsonObject el = elements.get(i).getAsJsonObject();
            String rotKey = rotationKey(el);
            double[] from = vec(el.getAsJsonArray("from"));
            double[] to = vec(el.getAsJsonArray("to"));
            double x1 = Math.min(from[0], to[0]), x2 = Math.max(from[0], to[0]);
            double y1 = Math.min(from[1], to[1]), y2 = Math.max(from[1], to[1]);
            double z1 = Math.min(from[2], to[2]), z2 = Math.max(from[2], to[2]);
            JsonObject faces = el.getAsJsonObject("faces");
            if (faces == null) continue;
            for (String dir : faces.keySet()) {
                FaceRect r = switch (dir) {
                    case "north" -> new FaceRect(i, rotKey, dir, z1, x1, y1, x2, y2);
                    case "south" -> new FaceRect(i, rotKey, dir, z2, x1, y1, x2, y2);
                    case "west"  -> new FaceRect(i, rotKey, dir, x1, z1, y1, z2, y2);
                    case "east"  -> new FaceRect(i, rotKey, dir, x2, z1, y1, z2, y2);
                    case "down"  -> new FaceRect(i, rotKey, dir, y1, x1, z1, x2, z2);
                    case "up"    -> new FaceRect(i, rotKey, dir, y2, x1, z1, x2, z2);
                    default -> null;
                };
                if (r != null) rects.add(r);
            }
        }
        List<String> problems = new ArrayList<>();
        for (int a = 0; a < rects.size(); a++) {
            FaceRect fa = rects.get(a);
            for (int b = a + 1; b < rects.size(); b++) {
                FaceRect fb = rects.get(b);
                if (fa.element() == fb.element() || !fa.rotKey().equals(fb.rotKey()) || !fa.dir().equals(fb.dir())) continue;
                if (Math.abs(fa.plane() - fb.plane()) > EPS) continue;
                double ou = Math.min(fa.u2(), fb.u2()) - Math.max(fa.u1(), fb.u1());
                double ov = Math.min(fa.v2(), fb.v2()) - Math.max(fa.v1(), fb.v1());
                if (ou > EPS && ov > EPS) {
                    problems.add(String.format(Locale.ROOT,
                            "elements[%d] and elements[%d] share %s face at %.2f (overlap %.2f x %.2f)",
                            fa.element(), fb.element(), fa.dir(), fa.plane(), ou, ov));
                }
            }
        }
        return problems;
    }

    public static List<String> uvProblems(JsonArray elements) {
        List<String> problems = new ArrayList<>();
        for (int i = 0; i < elements.size(); i++) {
            JsonObject el = elements.get(i).getAsJsonObject();
            double[] from = vec(el.getAsJsonArray("from"));
            double[] to = vec(el.getAsJsonArray("to"));
            double dx = Math.abs(to[0] - from[0]), dy = Math.abs(to[1] - from[1]), dz = Math.abs(to[2] - from[2]);
            JsonObject faces = el.getAsJsonObject("faces");
            if (faces == null) continue;
            for (Map.Entry<String, JsonElement> f : faces.entrySet()) {
                JsonObject face = f.getValue().getAsJsonObject();
                if (!face.has("uv")) continue;
                double[] uv = vec(face.getAsJsonArray("uv"));
                double w, h;
                switch (f.getKey()) {
                    case "north", "south" -> { w = dx; h = dy; }
                    case "east", "west" -> { w = dz; h = dy; }
                    case "up", "down" -> { w = dx; h = dz; }
                    default -> { continue; }
                }
                int rot = face.has("rotation") ? face.get("rotation").getAsInt() : 0;
                if (rot == 90 || rot == 270) { double t = w; w = h; h = t; }
                double uw = Math.abs(uv[2] - uv[0]), uh = Math.abs(uv[3] - uv[1]);
                if (Math.abs(uw - w) > EPS || Math.abs(uh - h) > EPS) {
                    problems.add(String.format(Locale.ROOT, "element %d face %s: expected %sx%s, uv %sx%s %s%s",
                            i, f.getKey(), num(w), num(h), num(uw), num(uh), face.getAsJsonArray("uv"),
                            rot != 0 ? " (rotation " + rot + ")" : ""));
                }
            }
        }
        return problems;
    }

    private static double[] vec(JsonArray a) {
        double[] v = new double[a.size()];
        for (int i = 0; i < v.length; i++) v[i] = a.get(i).getAsDouble();
        return v;
    }

    private static String num(double d) {
        return d == Math.rint(d) ? Long.toString((long) d) : String.format(Locale.ROOT, "%.3f", d).replaceAll("0+$", "");
    }

    // ---- Registrations ------------------------------------------------------------------------------------

    List<Finding> registrations() {
        List<Finding> out = new ArrayList<>();
        Registrations r = index.registrations;
        for (Registrations.Block b : r.blocks.values()) {
            String id = NSid(b.id());
            String where = "registered at ImperfectMaterials.java:" + b.line();
            if (index.blockstateFile(b.id()).isEmpty()) {
                out.add(new Finding("registration", id + " blockstate", "no assets/impmat/blockstates/" + b.id() + ".json (" + where + ")"));
            }
            if (!index.lang.containsKey("block.impmat." + b.id())) {
                out.add(new Finding("registration", id + " lang", "no en_us entry block.impmat." + b.id() + " (" + where + ")"));
            }
            if (index.lootTableFile(b.id()).isEmpty()) {
                out.add(new Finding("registration", id + " loot-table", "no data/impmat/loot_table/blocks/" + b.id() + ".json (" + where + ")"));
            }
        }
        for (Registrations.Item it : r.items.values()) {
            String id = NSid(it.id());
            String where = "registered at ImperfectMaterials.java:" + it.line();
            if (index.itemDefinitionFile(it.id()).isEmpty()) {
                out.add(new Finding("registration", id + " item-definition", "no assets/impmat/items/" + it.id() + ".json (" + where + ")"));
            } else if (index.itemDefinitionModels(it.id()).isEmpty()) {
                out.add(new Finding("registration", id + " item-definition", "assets/impmat/items/" + it.id() + ".json names no model"));
            }
            String key = it.isBlockItem() ? "block.impmat." + it.blockId() : "item.impmat." + it.id();
            if (!it.isBlockItem() && !index.lang.containsKey(key)) {
                out.add(new Finding("registration", id + " lang", "no en_us entry " + key + " (" + where + ")"));
            }
        }
        return out;
    }

    // ---- Sounds -------------------------------------------------------------------------------------------

    private List<Finding> soundsCache;

    /**
     * Every sound in {@code sounds.json} must exist as {@code assets/<ns>/sounds/<path>.ogg}, be Ogg Vorbis, and be
     * mono: the game only attenuates mono sounds by distance. All events are treated as positional except those whose
     * name starts with {@code music.} or {@code ui.}, and entries marked {@code "stream": true}.
     */
    List<Finding> sounds() {
        if (soundsCache != null) return soundsCache;
        List<Finding> out = new ArrayList<>();
        Optional<JsonElement> json = index.json("assets/impmat/sounds.json");
        Set<String> events = new TreeSet<>();
        if (json.isPresent() && json.get().isJsonObject()) {
            for (Map.Entry<String, JsonElement> ev : json.get().getAsJsonObject().entrySet()) {
                String event = ev.getKey();
                events.add(event);
                JsonObject def = ev.getValue().getAsJsonObject();
                if (def.has("subtitle") && !index.lang.containsKey(def.get("subtitle").getAsString())) {
                    out.add(new Finding("sound-subtitle", event, "subtitle key " + def.get("subtitle").getAsString() + " missing from en_us.json"));
                }
                JsonArray list = def.has("sounds") ? def.getAsJsonArray("sounds") : new JsonArray();
                for (JsonElement s : list) {
                    String name;
                    boolean stream = false;
                    String type = "file";
                    if (s.isJsonObject()) {
                        name = s.getAsJsonObject().get("name").getAsString();
                        stream = s.getAsJsonObject().has("stream") && s.getAsJsonObject().get("stream").getAsBoolean();
                        if (s.getAsJsonObject().has("type")) type = s.getAsJsonObject().get("type").getAsString();
                    } else {
                        name = s.getAsString();
                    }
                    if (type.equals("event")) continue;
                    ResourceId rid = ResourceId.parse(name);
                    if (!rid.isMod()) {
                        notes.add("unverified sound file " + rid + " in event " + event + " (vanilla sounds live in the asset index, not the jar)");
                        continue;
                    }
                    Optional<Path> file = index.ctx.modAsset(rid.namespace(), "sounds/" + rid.path() + ".ogg");
                    String subject = event + " " + rid;
                    if (file.isEmpty()) {
                        out.add(new Finding("sound-file", subject, "assets/" + rid.namespace() + "/sounds/" + rid.path() + ".ogg does not exist"));
                        continue;
                    }
                    try {
                        OggVorbis ogg = OggVorbis.read(file.get());
                        boolean positional = !stream && !event.startsWith("music.") && !event.startsWith("ui.");
                        if (positional && ogg.channels() != 1) {
                            out.add(new Finding("sound-mono", subject, index.ctx.rel(file.get()) + " has " + ogg.channels()
                                    + " channels; positional sounds must be mono"));
                        }
                    } catch (IOException e) {
                        out.add(new Finding("sound-file", subject, index.ctx.rel(file.get()) + ": " + e.getMessage()));
                    }
                }
            }
        }
        for (Registrations.Sound s : index.registrations.sounds.values()) {
            if (!events.contains(s.id())) {
                out.add(new Finding("sound-registered", s.id(), "registered at ImperfectMaterials.java:" + s.line() + " but not in sounds.json"));
            }
        }
        soundsCache = out;
        return out;
    }

    // ---- Textures -----------------------------------------------------------------------------------------

    private List<Finding> texturesCache;

    /** PNG validity, 16-multiple dimensions, and a {@code .mcmeta} for vertical animation strips. */
    List<Finding> textures() {
        if (texturesCache != null) return texturesCache;
        List<Finding> out = new ArrayList<>();
        for (String rel : index.ctx.listResources("assets/impmat/textures", ".png")) {
            Path p = index.ctx.modResource(rel).orElseThrow();
            String id = "impmat:" + rel.substring("assets/impmat/textures/".length(), rel.length() - 4);
            BufferedImage img;
            try {
                img = readPng(p);
            } catch (IOException e) {
                out.add(new Finding("texture-png", id, index.ctx.rel(p) + ": " + e.getMessage()));
                continue;
            }
            int w = img.getWidth(), h = img.getHeight();
            if (w % 16 != 0 || h % 16 != 0) {
                out.add(new Finding("texture-size", id, index.ctx.rel(p) + " is " + w + "x" + h + "; width and height must be multiples of 16"));
            }
            boolean strip = h > w && h % w == 0;
            boolean hasMeta = Files.isRegularFile(Path.of(p + ".mcmeta"));
            if (strip && !hasMeta) {
                out.add(new Finding("texture-animation", id, index.ctx.rel(p) + " is a " + (h / w) + "-frame vertical strip ("
                        + w + "x" + h + ") without " + p.getFileName() + ".mcmeta"));
            }
        }
        texturesCache = out;
        return out;
    }

    /** Checks the PNG signature, then decodes with ImageIO. */
    public static BufferedImage readPng(Path p) throws IOException {
        byte[] sig = new byte[8];
        try (InputStream in = Files.newInputStream(p)) {
            if (in.readNBytes(sig, 0, 8) != 8 || (sig[0] & 0xFF) != 0x89 || sig[1] != 'P' || sig[2] != 'N' || sig[3] != 'G') {
                throw new IOException("not a PNG (bad signature)");
            }
        }
        BufferedImage img = ImageIO.read(p.toFile());
        if (img == null) throw new IOException("PNG could not be decoded");
        return img;
    }
}
