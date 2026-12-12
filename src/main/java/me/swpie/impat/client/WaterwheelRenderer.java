package me.swpie.impat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.swpie.impat.foundation.block.WaterwheelBlock;
import me.swpie.impat.foundation.block.WaterwheelEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Renders the spinning waterwheel smoothly around its axle using frame-interpolated partial ticks. */
public final class WaterwheelRenderer implements BlockEntityRenderer<WaterwheelEntity, WaterwheelRenderer.State> {
    private static final float DEGREES_PER_TICK = 6.0F;
    private static final int[] NO_TINTS = new int[0];

    public static final class State extends BlockEntityRenderState {
        public boolean spinning;
        public Direction facing = Direction.NORTH;
        public float angle;
        public BlockState rotorState;
    }

    public WaterwheelRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(
            WaterwheelEntity entity, State state, float partialTick, Vec3 cameraPos,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(entity, state, breakProgress);
        BlockState blockState = entity.getBlockState();
        state.spinning = blockState.hasProperty(WaterwheelBlock.SPINNING) && blockState.getValue(WaterwheelBlock.SPINNING);
        state.facing = blockState.hasProperty(WaterwheelBlock.FACING) ? blockState.getValue(WaterwheelBlock.FACING) : Direction.NORTH;
        state.rotorState = blockState.hasProperty(WaterwheelBlock.SPINNING)
                ? blockState.setValue(WaterwheelBlock.SPINNING, false)
                : blockState;
        Level level = entity.getLevel();
        float time = level != null ? (level.getGameTime() + partialTick) : partialTick;
        state.angle = (time * DEGREES_PER_TICK) % 360.0F;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.spinning || state.rotorState == null) return;
        List<BlockStateModelPart> parts = new ArrayList<>();
        Minecraft.getInstance().getModelManager().getBlockStateModelSet()
                .get(state.rotorState)
                .collectParts(RandomSource.create(42L), parts);
        if (parts.isEmpty()) return;

        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        if (state.facing.getAxis() == Direction.Axis.Z) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(state.angle));
        } else {
            poseStack.mulPose(Axis.XP.rotationDegrees(state.angle));
        }
        poseStack.translate(-0.5, -0.5, -0.5);
        collector.submitBlockModel(poseStack, RenderTypes.cutoutMovingBlock(), parts, NO_TINTS,
                state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }
}
