package me.swpie.impat.lab;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Unit tests for the parsers and rules, on synthetic input. */
class ParsersTest {
    @Test
    void uvRuleAcceptsOneTexelPerUnitAndReportsOffenders() {
        var elements = JsonParser.parseString("""
                [{"from": [1, 0, 1], "to": [15, 3, 15], "faces": {
                    "north": {"texture": "#a", "uv": [1, 0, 15, 3]},
                    "east":  {"texture": "#a", "uv": [0, 0, 3, 14], "rotation": 90},
                    "up":    {"texture": "#a", "uv": [0, 0, 16, 16]},
                    "down":  {"texture": "#a"}
                }}]""").getAsJsonArray();
        List<String> problems = AssetChecks.uvProblems(elements);
        assertEquals(1, problems.size(), problems.toString());
        assertTrue(problems.get(0).startsWith("element 0 face up: expected 14x14, uv 16x16"), problems.get(0));
    }

    @Test
    void oggHeaderGivesChannelsRateAndLength() throws Exception {
        byte[] b = new byte[27 + 1 + 30];
        System.arraycopy("OggS".getBytes(StandardCharsets.US_ASCII), 0, b, 0, 4);
        b[6] = (byte) 0x88; b[7] = 0x13; // granule 5000
        b[26] = 1; // one segment
        b[27] = 30; // segment size
        int p = 28;
        b[p] = 1;
        System.arraycopy("vorbis".getBytes(StandardCharsets.US_ASCII), 0, b, p + 1, 6);
        b[p + 11] = 2; // channels
        b[p + 12] = (byte) 0x44; b[p + 13] = (byte) 0xAC; // 44100
        OggVorbis ogg = OggVorbis.parse(b);
        assertEquals(2, ogg.channels());
        assertEquals(44100, ogg.sampleRate());
        assertEquals(5000, ogg.samples());
        assertThrows(java.io.IOException.class, () -> OggVorbis.parse(new byte[64]));
    }

    @Test
    void registrationRegexCoversHelpersAndBlockItems(@TempDir Path dir) throws Exception {
        Path f = dir.resolve("Mod.java");
        Files.writeString(f, """
                class Mod {
                    static final DeferredHolder<SoundEvent, SoundEvent> TAP = SOUNDS.register("block.tap", SoundEvent::createVariableRangeEvent);
                    public static final DeferredHolder<SoundEvent, SoundEvent> HUM = machineSound("oven.hum");
                    public static final DeferredBlock<Block> OVEN = registerOven("oven");
                    public static final DeferredItem<BlockItem> OVEN_ITEM = ITEMS.registerSimpleBlockItem(OVEN);
                    public static final DeferredBlock<Block> ODD = BLOCKS.registerBlock("odd_block", Block::new, p -> p);
                    public static final DeferredItem<BlockItem> ODD_ITEM = ITEMS.registerSimpleBlockItem("odd_item", ODD);
                    public static final DeferredItem<Item> INGOT = ITEMS.registerSimpleItem("ingot");
                    // public static final DeferredItem<Item> GONE = ITEMS.registerSimpleItem("gone");
                    private static DeferredHolder<SoundEvent, SoundEvent> machineSound(String id) {
                        return SOUNDS.register("block." + id, SoundEvent::createVariableRangeEvent);
                    }
                    private static DeferredBlock<Block> registerOven(String name) {
                        return BLOCKS.registerBlock(name, Block::new, p -> p);
                    }
                }""");
        Registrations r = Registrations.parse(f);
        assertEquals(List.of("odd_block", "oven"), r.blocks.keySet().stream().sorted().toList());
        assertEquals(List.of("ingot", "odd_item", "oven"), r.items.keySet().stream().sorted().toList());
        assertEquals("oven", r.items.get("oven").blockId());
        assertEquals("odd_block", r.items.get("odd_item").blockId());
        assertEquals(List.of("block.oven.hum", "block.tap"), r.sounds.keySet().stream().sorted().toList());
    }

    @Test
    void detectsCoplanarOverlappingFaces() {
        var elements = com.google.gson.JsonParser.parseString("""
                [
                  {"from":[0,0,0],"to":[4,4,4],"faces":{"north":{"texture":"#a"},"east":{"texture":"#a"}}},
                  {"from":[2,2,0],"to":[6,6,4],"faces":{"north":{"texture":"#b"}}},
                  {"from":[4,0,0],"to":[8,4,4],"faces":{"west":{"texture":"#c"}}}
                ]""").getAsJsonArray();
        List<String> problems = AssetChecks.coplanarFaceProblems(elements);
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("elements[0] and elements[1] share north face"));
    }
}
