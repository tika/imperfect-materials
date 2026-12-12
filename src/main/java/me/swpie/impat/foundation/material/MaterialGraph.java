package me.swpie.impat.foundation.material;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.fluid.ModFluids;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Single source of truth for the Imperfect Materials dependency graph.
 * Computes column layout and parent/child adjacency lists automatically so
 * {@code FieldManualScreen} (and any future exporter) stays 100% in sync.
 */
public final class MaterialGraph {
    public record Node(String id, int col, String label, String station, ItemStack icon) {}
    public record Edge(String from, String to) {}

    private final List<Node> nodes;
    private final Map<String, Node> byId;
    private final List<Edge> edges;
    private final Map<String, List<String>> parents;
    private final Map<String, List<String>> children;

    private MaterialGraph(List<Node> nodes, List<Edge> edges) {
        this.nodes = List.copyOf(nodes);
        Map<String, Node> map = new LinkedHashMap<>();
        Map<String, List<String>> p = new HashMap<>();
        Map<String, List<String>> c = new HashMap<>();
        for (Node n : nodes) {
            map.put(n.id, n);
            p.put(n.id, new ArrayList<>());
            c.put(n.id, new ArrayList<>());
        }
        List<Edge> validEdges = new ArrayList<>();
        for (Edge e : edges) {
            if (map.containsKey(e.from) && map.containsKey(e.to)) {
                validEdges.add(e);
                c.get(e.from).add(e.to);
                p.get(e.to).add(e.from);
            }
        }
        this.byId = Collections.unmodifiableMap(map);
        this.edges = List.copyOf(validEdges);
        this.parents = p;
        this.children = c;
    }

    public List<Node> nodes() { return nodes; }
    public Map<String, Node> byId() { return byId; }
    public List<Edge> edges() { return edges; }
    public List<String> parentsOf(String id) { return parents.getOrDefault(id, List.of()); }
    public List<String> childrenOf(String id) { return children.getOrDefault(id, List.of()); }

    public static MaterialGraph build() {
        Builder b = new Builder();

        // Col 0: Natural World (ores, surface reserves, trees, biological)
        b.node("malachite",   0, "Malachite",     "Shallow Vein",   stack(ImperfectMaterials.RAW_MALACHITE.get()));
        b.node("chalco",      0, "Chalcopyrite",  "Sulfide Vein",   stack(ImperfectMaterials.RAW_CHALCOPYRITE.get()));
        b.node("tin_ore",     0, "Tin / Gravel",  "Y 24..96",       stack(ImperfectMaterials.TIN_ORE_ITEM.get()));
        b.node("zinc_ore",    0, "Zinc Ore",      "Y -32..32",      stack(ImperfectMaterials.ZINC_ORE_ITEM.get()));
        b.node("galena_ore",  0, "Galena Ore",    "Y -48..16",      stack(ImperfectMaterials.GALENA_ORE_ITEM.get()));
        b.node("clay",        0, "River Clay",    "Surface",        stack(Items.CLAY_BALL));
        b.node("kaolin_ore",  0, "Kaolin Clay",   "Y 48..112",      stack(ImperfectMaterials.KAOLIN_ORE_ITEM.get()));
        b.node("limestone",   0, "Limestone",     "Y 16..72",       stack(ImperfectMaterials.LIMESTONE_ITEM.get()));
        b.node("bone",        0, "Bone",          "Biological",     stack(Items.BONE));
        b.node("quartz",      0, "Quartz",        "Silica",         stack(Items.QUARTZ));
        b.node("coal",        0, "Coal",          "Carbon",         stack(Items.COAL));
        b.node("rubber_tree", 0, "Rubber Tree",   "Jungle/Swamp",   stack(ImperfectMaterials.RUBBER_LOG_ITEM.get()));
        b.node("oil_shale",   0, "Oil Shale",     "Tar Seep/Deep",  stack(ImperfectMaterials.OIL_SHALE_ITEM.get()));
        b.node("sulfur_vent", 0, "Sulfur Vent",   "Spring/Deep",    stack(ImperfectMaterials.SULFUR_VENT_ITEM.get()));

        // Col 1: Extraction & First Precursors
        b.node("roasted_cu",  1, "Roasted Cu",    "Roasting Oven",  stack(ImperfectMaterials.ROASTED_COPPER_DUST.get()));
        b.node("cu_bloom",    1, "Copper Bloom",  "Bloomery",       stack(ImperfectMaterials.COPPER_BLOOM.get()));
        b.node("raw_tin",     1, "Raw Tin",       "Mine / Pan",     stack(ImperfectMaterials.RAW_TIN.get()));
        b.node("raw_zinc",    1, "Raw Zinc",      "Mine",           stack(ImperfectMaterials.RAW_ZINC.get()));
        b.node("raw_galena",  1, "Raw Galena",    "PbS (+Ag)",      stack(ImperfectMaterials.RAW_GALENA.get()));
        b.node("unfired_c",   1, "Unfired Pot",   "Hand Shape",     stack(ImperfectMaterials.UNFIRED_CRUCIBLE.get()));
        b.node("kaolin",      1, "Kaolin Ball",   "Mined",          stack(ImperfectMaterials.KAOLIN_CLAY.get()));
        b.node("quicklime",   1, "Quicklime",     "Calcined CaO",   stack(ImperfectMaterials.QUICKLIME.get()));
        b.node("bone_ash",    1, "Bone Ash",      "Calcined Flux",  stack(ImperfectMaterials.BONE_ASH.get()));
        b.node("cryst_seed",  1, "Crystal Seed",  "SiO2 + Flux",    stack(ImperfectMaterials.CRYSTAL_SEED.get()));
        b.node("coal_coke",   1, "Coal Coke",     "3200t Fuel",     stack(ImperfectMaterials.COAL_COKE.get()));
        b.node("raw_latex",   1, "Raw Latex",     "Latex Tap",      stack(ImperfectMaterials.RAW_LATEX.get()));
        b.node("bitumen",     1, "Raw Bitumen",   "Hydrocarbon",    stack(ImperfectMaterials.RAW_BITUMEN.get()));
        b.node("sulfur",      1, "Sulfur",        "Roast / Vent",   stack(ImperfectMaterials.SULFUR.get()));

        // Col 2: Refined Metals, Ceramics & Gases
        b.node("copper",      2, "Copper Ingot",  "Trip Hammer",    graded(ImperfectMaterials.COPPER_INGOT.get()));
        b.node("tin",         2, "Tin Ingot",     "232 C Melt",     graded(ImperfectMaterials.TIN_INGOT.get()));
        b.node("zinc",        2, "Zinc Ingot",    "907 C Boil!",    graded(ImperfectMaterials.ZINC_INGOT.get()));
        b.node("lead",        2, "Lead Ingot",    "Dense Pb",       graded(ImperfectMaterials.LEAD_INGOT.get()));
        b.node("clay_cruc",   2, "Clay Crucible", "1150 C Max",     stack(ImperfectMaterials.CLAY_CRUCIBLE.get()));
        b.node("firebrick",   2, "Firebrick",     "1600 C Lining",  stack(ImperfectMaterials.FIREBRICK.get()));
        b.node("porcelain",   2, "Porcelain",     "Insulator",      stack(ImperfectMaterials.PORCELAIN.get()));
        b.node("lab_glass",   2, "Lab Glass",     "Annealed SiO2",  stack(ImperfectMaterials.LAB_GLASS.get()));
        b.node("cured_rub",   2, "Cured Rubber",  "Vulcanized",     stack(ImperfectMaterials.CURED_RUBBER.get()));
        b.node("tar_pitch",   2, "Tar Pitch",     "2400t Fuel",     stack(ImperfectMaterials.TAR_PITCH.get()));
        b.node("gas_bottle",  2, "Gas Bottle",    "Rubber Stopper", stack(ImperfectMaterials.GAS_BOTTLE.get()));
        b.node("so2",         2, "SO2 Gas",       "Sulfur / Vent",  stack(ImperfectMaterials.SO2_BOTTLE.get()));
        b.node("h2so4",       2, "Sulfuric Acid", "Quench Bubble",  stack(ImperfectMaterials.SULFURIC_ACID.get()));
        b.node("h2",          2, "Hydrogen H2",   "+400 C Flare",   stack(ImperfectMaterials.HYDROGEN_BOTTLE.get()));

        // Col 3: Alloys, Wires & Workshop Stations
        b.node("crucible",    3, "Alloy Crucible","Age 1 Hearth",   stack(ImperfectMaterials.ALLOY_CRUCIBLE_ITEM.get()));
        b.node("bronze",      3, "Bronze Ingot",  "3 Cu + 1 Sn",    graded(ImperfectMaterials.BRONZE_INGOT.get()));
        b.node("brass",       3, "Brass Ingot",   "Sealed Cu+Zn",   graded(ImperfectMaterials.BRASS_INGOT.get()));
        b.node("silver",      3, "Silver Ingot",  "Cupelled Ag",    graded(ImperfectMaterials.SILVER_INGOT.get()));
        b.node("solder",      3, "Tin-Pb Solder", "Eutectic 183 C", stack(ImperfectMaterials.SOLDER_INGOT.get()));
        b.node("drawplate",   3, "Drawplate",     "Wire Die",       stack(ImperfectMaterials.BRONZE_DRAWPLATE.get()));
        b.node("cu_wire",     3, "Copper Wire",   "Drawn Cu",       stack(ImperfectMaterials.COPPER_WIRE.get()));
        b.node("ag_wire",     3, "Silver Wire",   "Drawn Ag",       stack(ImperfectMaterials.SILVER_WIRE.get()));
        b.node("nitinol",     3, "Nitinol Ni-Ti", "Shape-Memory",   stack(ImperfectMaterials.NITINOL_INGOT.get()));
        b.node("casting",     3, "Casting Basin", "Tool Molds",     stack(ImperfectMaterials.CASTING_BASIN_ITEM.get()));
        b.node("gasket",      3, "Rubber Gasket", "Pressure Seal",  stack(ImperfectMaterials.RUBBER_GASKET.get()));
        b.node("ceramic_jar", 3, "Ceramic Jar",   "16x Storage",    stack(ImperfectMaterials.CERAMIC_JAR_ITEM.get()));
        b.node("quench",      3, "Quench Trough", "Pan/Cool/Acid",  stack(ImperfectMaterials.QUENCH_TROUGH_ITEM.get()));

        // Col 4: Payoffs, Logistics & Greenfield Instruments
        b.node("bronze_pick", 4, "Bronze Pick",   "Cast/Forged",    stack(ImperfectMaterials.BRONZE_PICKAXE.get()));
        b.node("nitinol_pick",4, "Nitinol Pick",  "Heat to Repair", stack(ImperfectMaterials.NITINOL_PICKAXE.get()));
        b.node("pyrometer",   4, "Pyrometer",     "Live C Gauge",   stack(ImperfectMaterials.PYROMETER.get()));
        b.node("thermostat",  4, "Thermostat",    "Bimetallic",     stack(ImperfectMaterials.BIMETALLIC_SWITCH_ITEM.get()));
        b.node("cryst_dish",  4, "Crystal Dish",  "Acid Growth",    stack(ImperfectMaterials.CRYSTALLIZING_DISH_ITEM.get()));
        b.node("roman_conc",  4, "Roman Concrete","Self-Healing",   stack(ImperfectMaterials.ROMAN_CONCRETE_ITEM.get()));
        b.node("piezo",       4, "Piezo Crystal", "Shock->Redstone",stack(ImperfectMaterials.PIEZO_CRYSTAL_ITEM.get()));
        b.node("dilatant",    4, "Dilatant Pad",  "0 Fall Damage",  stack(ImperfectMaterials.DILATANT_PAD_ITEM.get()));
        b.node("fluid_tank",  4, "Fluid Tank",    "16,000 mB",      stack(ImperfectMaterials.FLUID_TANK_ITEM.get()));
        b.node("fluid_pipe",  4, "Brass Pipe",    "6-Way Fluid",    stack(ImperfectMaterials.FLUID_PIPE_ITEM.get()));
        b.node("gas_tank",    4, "Gas Cylinder",  "64x Pressurized",stack(ImperfectMaterials.GAS_TANK_ITEM.get()));
        b.node("water_pump",  4, "Water Pump",    "Sealed Lift",    stack(ImperfectMaterials.WATER_PUMP_ITEM.get()));
        b.node("dynamo",      4, "Electrical Grid","120 FE/t",      stack(ImperfectMaterials.DYNAMO_ITEM.get()));
        b.node("naphtha",     4, "Liquid Naphtha","4000t Distill",  stack(ModFluids.NAPHTHA_BUCKET.get()));
        b.node("aerogel",     4, "Silica Aerogel","99.8% Air",      stack(ImperfectMaterials.AEROGEL_BLOCK_ITEM.get()));
        b.node("prec_coil",   4, "Precision Coil","Lost-Wax Cast",  stack(ImperfectMaterials.PRECISION_COIL.get()));
        b.node("graphene",    4, "CVD Graphene",  "CVD Plasma",     stack(ImperfectMaterials.GRAPHENE_SHEET.get()));
        b.node("magnet",      4, "Ceramic Magnet","Sintered Press", stack(ImperfectMaterials.CERAMIC_MAGNET.get()));
        b.node("levitator",   4, "Flux Levitator","Flux Pinning",   stack(ImperfectMaterials.FLUX_LEVITATOR_ITEM.get()));
        b.node("singularity", 4, "Flux Singularity","Endgame Core", stack(ImperfectMaterials.FLUX_SINGULARITY.get()));

        // Edges
        b.link("malachite", "cu_bloom")
         .link("chalco", "roasted_cu").link("chalco", "sulfur").link("chalco", "cu_bloom")
         .link("roasted_cu", "cu_bloom").link("cu_bloom", "copper")
         .link("tin_ore", "raw_tin").link("quench", "raw_tin").link("raw_tin", "tin")
         .link("zinc_ore", "raw_zinc").link("raw_zinc", "zinc")
         .link("galena_ore", "raw_galena").link("raw_galena", "lead")
         .link("clay", "unfired_c").link("unfired_c", "clay_cruc").link("clay_cruc", "crucible")
         .link("clay", "firebrick").link("bone_ash", "firebrick").link("firebrick", "crucible")
         .link("kaolin_ore", "kaolin").link("kaolin", "porcelain").link("bone_ash", "porcelain").link("quartz", "porcelain")
         .link("porcelain", "ceramic_jar").link("porcelain", "gas_tank")
         .link("limestone", "quicklime").link("quicklime", "lab_glass").link("quartz", "lab_glass")
         .link("quicklime", "roman_conc").link("sulfur", "roman_conc")
         .link("lab_glass", "cryst_dish").link("h2so4", "cryst_dish").link("cryst_seed", "cryst_dish")
         .link("coal", "coal_coke")
         .link("bone", "bone_ash").link("quartz", "cryst_seed").link("bone_ash", "cryst_seed")
         .link("rubber_tree", "raw_latex").link("raw_latex", "cured_rub").link("sulfur", "cured_rub")
         .link("oil_shale", "bitumen").link("bitumen", "tar_pitch")
         .link("sulfur_vent", "sulfur").link("sulfur_vent", "so2")
         .link("cured_rub", "gas_bottle").link("gas_bottle", "so2").link("sulfur", "so2")
         .link("so2", "h2so4").link("quench", "h2so4").link("h2so4", "h2").link("zinc", "h2").link("gas_bottle", "h2")
         .link("h2", "crucible").link("so2", "gas_tank").link("h2", "gas_tank")
         .link("copper", "bronze").link("tin", "bronze").link("crucible", "bronze")
         .link("copper", "brass").link("zinc", "brass").link("crucible", "brass")
         .link("raw_galena", "silver").link("bone_ash", "silver").link("crucible", "silver")
         .link("lead", "solder").link("tin", "solder").link("crucible", "solder")
         .link("bronze", "drawplate").link("drawplate", "cu_wire").link("copper", "cu_wire")
         .link("drawplate", "ag_wire").link("silver", "ag_wire")
         .link("cu_wire", "thermostat").link("brass", "thermostat")
         .link("silver", "nitinol").link("bronze", "nitinol").link("cryst_seed", "nitinol").link("solder", "nitinol")
         .link("nitinol", "nitinol_pick").link("cured_rub", "nitinol_pick")
         .link("clay", "casting").link("bronze", "casting").link("casting", "bronze_pick")
         .link("cured_rub", "gasket").link("gasket", "fluid_tank").link("gasket", "gas_tank")
         .link("brass", "fluid_pipe").link("cured_rub", "fluid_pipe").link("fluid_tank", "fluid_pipe")
         .link("raw_latex", "ceramic_jar").link("h2so4", "ceramic_jar").link("tar_pitch", "ceramic_jar")
         .link("bronze", "bronze_pick").link("brass", "pyrometer").link("copper", "pyrometer")
         .link("cryst_seed", "piezo").link("brass", "piezo").link("quartz", "piezo")
         .link("cured_rub", "dilatant").link("bone_ash", "dilatant").link("clay", "dilatant")
         .link("gasket", "water_pump").link("copper", "water_pump").link("water_pump", "fluid_tank")
         .link("copper", "dynamo").link("cured_rub", "dynamo")
         .link("bitumen", "naphtha").link("naphtha", "graphene").link("h2", "graphene").link("coal_coke", "graphene")
         .link("lab_glass", "aerogel").link("h2so4", "aerogel").link("quicklime", "aerogel")
         .link("kaolin", "prec_coil").link("ag_wire", "prec_coil").link("cu_wire", "prec_coil")
         .link("graphene", "levitator").link("prec_coil", "levitator").link("aerogel", "levitator")
         .link("levitator", "singularity").link("graphene", "singularity").link("nitinol", "singularity");

        return b.finish();
    }

    private static ItemStack stack(ItemLike item) { return new ItemStack(item); }

    private static ItemStack graded(ItemLike item) {
        ItemStack s = new ItemStack(item);
        GradeStacks.setGrade(s, MaterialGrade.B);
        return s;
    }

    private static final class Builder {
        private final List<Node> nodes = new ArrayList<>();
        private final List<Edge> edges = new ArrayList<>();

        void node(String id, int col, String label, String station, ItemStack icon) {
            nodes.add(new Node(id, col, label, station, icon));
        }

        Builder link(String from, String to) {
            edges.add(new Edge(from, to));
            return this;
        }

        MaterialGraph finish() {
            return new MaterialGraph(nodes, edges);
        }
    }
}
