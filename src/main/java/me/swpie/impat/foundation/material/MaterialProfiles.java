package me.swpie.impat.foundation.material;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/** Central registry mapping items to their Materials Science profile (formula + traits). */
public final class MaterialProfiles {
    public record Profile(@Nullable String formula, List<MaterialTrait> traits) {}

    /** Tooltip payload rendered by {@code MaterialTooltipRenderer} as a quality pip bar + trait pills. */
    public record TooltipData(@Nullable MaterialGrade grade, boolean orHigher, @Nullable String formula,
                              List<MaterialTrait> traits) implements TooltipComponent {}

    private static volatile @Nullable Map<Item, Profile> profiles;

    private MaterialProfiles() {
    }

    public static @Nullable Profile of(ItemStack stack) {
        return table().get(stack.getItem());
    }

    private static Map<Item, Profile> table() {
        Map<Item, Profile> current = profiles;
        if (current != null) return current;
        var map = Map.ofEntries(
                Map.entry(ImperfectMaterials.COPPER_INGOT.get(), new Profile("Cu", List.of(MaterialTrait.DUCTILE, MaterialTrait.CONDUCTIVE))),
                Map.entry(Items.COPPER_INGOT, new Profile("Cu", List.of(MaterialTrait.DUCTILE, MaterialTrait.CONDUCTIVE))),
                Map.entry(ImperfectMaterials.TIN_INGOT.get(), new Profile("Sn", List.of(MaterialTrait.LOW_MELTING))),
                Map.entry(ImperfectMaterials.ZINC_INGOT.get(), new Profile("Zn", List.of(MaterialTrait.VOLATILE))),
                Map.entry(ImperfectMaterials.BRONZE_INGOT.get(), new Profile("Cu-Sn", List.of(MaterialTrait.HARDENED))),
                Map.entry(ImperfectMaterials.BRASS_INGOT.get(), new Profile("Cu-Zn", List.of(MaterialTrait.CORROSION_RESISTANT))),
                Map.entry(Items.IRON_INGOT, new Profile("Fe", List.of())),
                Map.entry(Items.GOLD_INGOT, new Profile("Au", List.of(MaterialTrait.DUCTILE, MaterialTrait.CONDUCTIVE))),
                Map.entry(ImperfectMaterials.CURED_RUBBER.get(), new Profile(null, List.of(MaterialTrait.ELASTIC, MaterialTrait.INSULATING))),
                Map.entry(ImperfectMaterials.RUBBER_GASKET.get(), new Profile(null, List.of(MaterialTrait.ELASTIC))),
                Map.entry(ImperfectMaterials.RAW_MALACHITE.get(), new Profile("Cu2CO3(OH)2", List.of())),
                Map.entry(ImperfectMaterials.RAW_CHALCOPYRITE.get(), new Profile("CuFeS2", List.of())),
                Map.entry(ImperfectMaterials.RAW_NATIVE_COPPER.get(), new Profile("Cu", List.of())),
                Map.entry(ImperfectMaterials.SULFUR.get(), new Profile("S", List.of(MaterialTrait.VOLATILE))),
                Map.entry(ImperfectMaterials.BONE_ASH.get(), new Profile("Ca3(PO4)2", List.of())),
                Map.entry(ImperfectMaterials.CLAY_CRUCIBLE.get(), new Profile("1150 C max", List.of())),
                Map.entry(ImperfectMaterials.FIREBRICK.get(), new Profile("1600 C max", List.of(MaterialTrait.HARDENED))),
                Map.entry(ImperfectMaterials.CRYSTAL_SEED.get(), new Profile("SiO2", List.of(MaterialTrait.PIEZOELECTRIC))),
                Map.entry(ImperfectMaterials.PIEZO_CRYSTAL_ITEM.get(), new Profile("SiO2", List.of(MaterialTrait.PIEZOELECTRIC))),
                Map.entry(ImperfectMaterials.DILATANT_PAD_ITEM.get(), new Profile("Dilatant Gel", List.of(MaterialTrait.NON_NEWTONIAN, MaterialTrait.ELASTIC))),
                Map.entry(ImperfectMaterials.RAW_GALENA.get(), new Profile("PbS (+Ag)", List.of(MaterialTrait.DENSE))),
                Map.entry(ImperfectMaterials.LEAD_INGOT.get(), new Profile("Pb", List.of(MaterialTrait.DENSE, MaterialTrait.LOW_MELTING))),
                Map.entry(ImperfectMaterials.SILVER_INGOT.get(), new Profile("Ag", List.of(MaterialTrait.CONDUCTIVE, MaterialTrait.DUCTILE))),
                Map.entry(ImperfectMaterials.SOLDER_INGOT.get(), new Profile("Sn-Pb · 183 C", List.of(MaterialTrait.EUTECTIC))),
                Map.entry(ImperfectMaterials.KAOLIN_CLAY.get(), new Profile("Al2Si2O5(OH)4", List.of())),
                Map.entry(ImperfectMaterials.PORCELAIN.get(), new Profile("Glazed Ceramic", List.of(MaterialTrait.INSULATING, MaterialTrait.HARDENED))),
                Map.entry(ImperfectMaterials.QUICKLIME.get(), new Profile("CaO", List.of())),
                Map.entry(ImperfectMaterials.SO2_BOTTLE.get(), new Profile("SO2 Gas", List.of(MaterialTrait.VOLATILE))),
                Map.entry(ImperfectMaterials.HYDROGEN_BOTTLE.get(), new Profile("H2 Gas", List.of(MaterialTrait.FLAMMABLE))),
                Map.entry(ImperfectMaterials.SULFURIC_ACID.get(), new Profile("H2SO4", List.of(MaterialTrait.CORROSIVE))),
                Map.entry(ImperfectMaterials.RAW_BITUMEN.get(), new Profile("Hydrocarbon", List.of(MaterialTrait.FLAMMABLE))),
                Map.entry(ImperfectMaterials.TAR_PITCH.get(), new Profile("Waterproof Pitch", List.of(MaterialTrait.FLAMMABLE, MaterialTrait.INSULATING))),
                Map.entry(ImperfectMaterials.NITINOL_INGOT.get(), new Profile("Ni-Ti", List.of(MaterialTrait.SHAPE_MEMORY, MaterialTrait.ELASTIC))),
                Map.entry(ImperfectMaterials.NITINOL_PICKAXE.get(), new Profile("Ni-Ti · Heat to Repair", List.of(MaterialTrait.SHAPE_MEMORY))),
                Map.entry(ImperfectMaterials.COPPER_WIRE.get(), new Profile("Drawn Cu", List.of(MaterialTrait.DUCTILE, MaterialTrait.CONDUCTIVE))),
                Map.entry(ImperfectMaterials.SILVER_WIRE.get(), new Profile("Drawn Ag", List.of(MaterialTrait.DUCTILE, MaterialTrait.CONDUCTIVE))),
                Map.entry(ImperfectMaterials.COAL_COKE.get(), new Profile("Pure Carbon · 3200t", List.of(MaterialTrait.FLAMMABLE))),
                Map.entry(ImperfectMaterials.LAB_GLASS.get(), new Profile("Annealed Borosilicate", List.of(MaterialTrait.HARDENED))),
                Map.entry(ImperfectMaterials.ROMAN_CONCRETE_ITEM.get(), new Profile("Self-Healing when Wet", List.of(MaterialTrait.HARDENED))),
                Map.entry(ImperfectMaterials.SILICA_AEROGEL.get(), new Profile("99.8% Air · Super-Insulator", List.of(MaterialTrait.INSULATING))),
                Map.entry(ImperfectMaterials.AEROGEL_BLOCK_ITEM.get(), new Profile("Frozen Smoke", List.of(MaterialTrait.INSULATING))),
                Map.entry(ImperfectMaterials.GRAPHENE_SHEET.get(), new Profile("2D Carbon Lattice", List.of(MaterialTrait.CONDUCTIVE, MaterialTrait.HARDENED))),
                Map.entry(ImperfectMaterials.FLUX_LEVITATOR_ITEM.get(), new Profile("Meissner Flux Pinning", List.of(MaterialTrait.SUPERCONDUCTING))),
                Map.entry(ImperfectMaterials.SPLIT_OCTAHEDRON.get(), new Profile("Fractured Lattice", List.of(MaterialTrait.METAMATERIAL))),
                Map.entry(ImperfectMaterials.QUASICRYSTAL_CORE.get(), new Profile("Aperiodic Crystal", List.of(MaterialTrait.METAMATERIAL))),
                Map.entry(ImperfectMaterials.MOBIUS_RESONATOR.get(), new Profile("Topological Loop", List.of(MaterialTrait.METAMATERIAL, MaterialTrait.SUPERCONDUCTING))),
                Map.entry(ImperfectMaterials.FLUX_SINGULARITY.get(), new Profile("Stabilized Singularity", List.of(MaterialTrait.METAMATERIAL, MaterialTrait.SUPERCONDUCTING))),
                Map.entry(ImperfectMaterials.FERROFLUID.get(), new Profile("Magnetic Colloid", List.of(MaterialTrait.MAGNETIC))),
                Map.entry(ImperfectMaterials.CERAMIC_MAGNET.get(), new Profile("Sintered Ferrite", List.of(MaterialTrait.MAGNETIC, MaterialTrait.HARDENED))),
                Map.entry(ImperfectMaterials.TUNGSTEN_CARBIDE.get(), new Profile("WC · Sintered", List.of(MaterialTrait.HARDENED, MaterialTrait.DENSE)))
        );
        profiles = map;
        return map;
    }
}
