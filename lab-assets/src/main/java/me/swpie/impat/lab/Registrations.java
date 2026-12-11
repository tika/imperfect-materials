package me.swpie.impat.lab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Registered block, item and sound event ids, read from {@code ImperfectMaterials.java} with regular expressions.
 *
 * <p>Recognised forms (string literal ids only):
 * <ul>
 *   <li>{@code BLOCKS.registerBlock("id", ...)}, {@code BLOCKS.register("id", ...)}, {@code BLOCKS.registerSimpleBlock("id", ...)}</li>
 *   <li>{@code ITEMS.registerItem("id", ...)}, {@code ITEMS.registerSimpleItem("id", ...)}, {@code ITEMS.register("id", ...)}</li>
 *   <li>{@code ITEMS.registerSimpleBlockItem(FIELD)} (id of the block in FIELD) and {@code ITEMS.registerSimpleBlockItem("id", FIELD)}</li>
 *   <li>{@code SOUNDS.register("id", ...)}</li>
 *   <li>one-argument helpers {@code static ... name(String p) { ... BLOCKS|ITEMS|SOUNDS.xxx(["prefix" + ]p ...) }}
 *       called as {@code name("id")}</li>
 * </ul>
 *
 * <p>Limits: ids built from constants, loops or other files are missed; commented-out code is ignored only for
 * {@code //} and {@code /* *}{@code /} comments; a DeferredRegister must be named {@code BLOCKS}, {@code ITEMS} or
 * {@code SOUNDS}. A missed registration shows up as an unreferenced asset in the manifest, not as a test failure.
 */
public final class Registrations {
    public record Block(String id, String field, int line) {}

    public record Item(String id, String field, String blockId, int line) {
        public boolean isBlockItem() {
            return blockId != null;
        }
    }

    public record Sound(String id, String field, int line) {}

    public final Map<String, Block> blocks = new LinkedHashMap<>();
    public final Map<String, Item> items = new LinkedHashMap<>();
    public final Map<String, Sound> sounds = new LinkedHashMap<>();
    public final Path source;

    private static final Pattern HELPER = Pattern.compile(
            "static\\s+[\\w<>?,\\s]+?\\s+(\\w+)\\s*\\(\\s*String\\s+(\\w+)\\s*\\)\\s*\\{");
    private static final Pattern DIRECT = Pattern.compile(
            "(?:(\\w+)\\s*=\\s*)?\\b(BLOCKS|ITEMS|SOUNDS)\\.(register\\w*)\\(\\s*\"([^\"]+)\"\\s*([,)])\\s*(\\w+)?");
    private static final Pattern BLOCK_ITEM_FROM_FIELD = Pattern.compile(
            "(?:(\\w+)\\s*=\\s*)?\\bITEMS\\.registerSimpleBlockItem\\(\\s*(\\w+)\\s*\\)");

    private record Helper(String register, String prefix) {}

    private Registrations(Path source) {
        this.source = source;
    }

    public static Registrations parse(Path javaFile) throws IOException {
        Registrations r = new Registrations(javaFile);
        String src = stripComments(Files.readString(javaFile));

        // Helpers: one-String-parameter static methods that pass that parameter to a register call.
        Map<String, Helper> helpers = new HashMap<>();
        List<int[]> helperBodies = new ArrayList<>();
        Matcher hm = HELPER.matcher(src);
        while (hm.find()) {
            int bodyStart = hm.end() - 1;
            int bodyEnd = matchBrace(src, bodyStart);
            String body = src.substring(bodyStart, bodyEnd);
            Matcher call = Pattern.compile("\\b(BLOCKS|ITEMS|SOUNDS)\\.register\\w*\\(\\s*(?:\"([^\"]*)\"\\s*\\+\\s*)?"
                    + Pattern.quote(hm.group(2)) + "\\s*[,)]").matcher(body);
            if (call.find()) {
                helpers.put(hm.group(1), new Helper(call.group(1), call.group(2) == null ? "" : call.group(2)));
                helperBodies.add(new int[]{bodyStart, bodyEnd});
            }
        }

        Map<String, String> blockByField = new HashMap<>();
        Matcher dm = DIRECT.matcher(src);
        while (dm.find()) {
            String field = dm.group(1);
            String register = dm.group(2);
            String id = dm.group(4);
            int line = lineOf(src, dm.start());
            switch (register) {
                case "BLOCKS" -> {
                    r.blocks.put(id, new Block(id, field, line));
                    if (field != null) blockByField.put(field, id);
                }
                case "ITEMS" -> {
                    String blockField = dm.group(3).equals("registerSimpleBlockItem") && ",".equals(dm.group(5))
                            ? dm.group(6) : null;
                    r.items.put(id, new Item(id, field, blockField == null ? null : "field:" + blockField, line));
                }
                case "SOUNDS" -> r.sounds.put(id, new Sound(id, field, line));
                default -> { }
            }
        }

        for (Map.Entry<String, Helper> h : helpers.entrySet()) {
            Matcher cm = Pattern.compile("(?:(\\w+)\\s*=\\s*)?\\b" + Pattern.quote(h.getKey()) + "\\(\\s*\"([^\"]+)\"\\s*\\)")
                    .matcher(src);
            while (cm.find()) {
                String field = cm.group(1);
                String id = h.getValue().prefix() + cm.group(2);
                int line = lineOf(src, cm.start());
                switch (h.getValue().register()) {
                    case "BLOCKS" -> {
                        r.blocks.put(id, new Block(id, field, line));
                        if (field != null) blockByField.put(field, id);
                    }
                    case "ITEMS" -> r.items.put(id, new Item(id, field, null, line));
                    case "SOUNDS" -> r.sounds.put(id, new Sound(id, field, line));
                    default -> { }
                }
            }
        }

        Matcher bm = BLOCK_ITEM_FROM_FIELD.matcher(src);
        while (bm.find()) {
            String blockId = blockByField.get(bm.group(2));
            if (blockId != null) {
                r.items.put(blockId, new Item(blockId, bm.group(1), blockId, lineOf(src, bm.start())));
            }
        }

        // Resolve "field:" placeholders from registerSimpleBlockItem("id", FIELD).
        for (Map.Entry<String, Item> e : r.items.entrySet()) {
            Item it = e.getValue();
            if (it.blockId() != null && it.blockId().startsWith("field:")) {
                String blockId = blockByField.get(it.blockId().substring(6));
                e.setValue(new Item(it.id(), it.field(), blockId, it.line()));
            }
        }
        return r;
    }

    private static int matchBrace(String s, int open) {
        int depth = 0;
        for (int i = open; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '{') depth++;
            else if (c == '}' && --depth == 0) return i + 1;
        }
        return s.length();
    }

    private static int lineOf(String s, int index) {
        int line = 1;
        for (int i = 0; i < index; i++) {
            if (s.charAt(i) == '\n') line++;
        }
        return line;
    }

    /** Blanks out comments while keeping line breaks, so line numbers still match the file. */
    static String stripComments(String s) {
        StringBuilder out = new StringBuilder(s.length());
        int i = 0;
        boolean inString = false;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (inString) {
                out.append(c);
                if (c == '\\' && i + 1 < s.length()) {
                    out.append(s.charAt(++i));
                } else if (c == '"') {
                    inString = false;
                }
                i++;
            } else if (c == '"') {
                inString = true;
                out.append(c);
                i++;
            } else if (s.startsWith("//", i)) {
                while (i < s.length() && s.charAt(i) != '\n') i++;
            } else if (s.startsWith("/*", i)) {
                int end = s.indexOf("*/", i + 2);
                end = end < 0 ? s.length() : end + 2;
                for (int j = i; j < end; j++) {
                    if (s.charAt(j) == '\n') out.append('\n');
                }
                i = end;
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }
}
