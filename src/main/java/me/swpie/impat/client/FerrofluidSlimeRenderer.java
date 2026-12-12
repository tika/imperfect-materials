package me.swpie.impat.client;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SlimeRenderer;
import net.minecraft.client.renderer.entity.state.SlimeRenderState;
import net.minecraft.resources.Identifier;

/** Client renderer for {@link me.swpie.impat.foundation.entity.FerrofluidSlime}. */
public final class FerrofluidSlimeRenderer extends SlimeRenderer {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            ImperfectMaterials.MODID, "textures/entity/ferrofluid_slime.png");

    public FerrofluidSlimeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public Identifier getTextureLocation(SlimeRenderState state) {
        return TEXTURE;
    }
}
