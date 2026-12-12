package me.swpie.impat.integration;

import guideme.Guide;
import guideme.GuidesCommon;
import me.swpie.impat.ImperfectMaterials;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/** Optional GuideME integration; only loaded when GuideME is present at runtime. */
public final class ImperfectMaterialsGuide {
    public static final Identifier GUIDE_ID = Identifier.fromNamespaceAndPath(ImperfectMaterials.MODID, "guide");
    private static boolean registered;

    private ImperfectMaterialsGuide() {
    }

    public static void register() {
        if (registered) return;
        registered = true;
        Guide.builder(GUIDE_ID)
                .defaultNamespace(ImperfectMaterials.MODID)
                .folder("guide")
                .build();
    }

    public static void open(Player player) {
        GuidesCommon.openGuide(player, GUIDE_ID);
    }
}
