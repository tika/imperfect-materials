package me.swpie.impat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.block.DynamoBlock;
import me.swpie.impat.foundation.block.TripHammerBlock;
import me.swpie.impat.foundation.block.WaterPumpBlock;
import me.swpie.impat.foundation.block.WaterwheelBlock;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.CustomBlockOutlineRenderer;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders delicate, softly pulsing corner-bracket guides on the exact missing neighbor slot
 * when targeting an incomplete or idle workshop machine.
 */
public final class WorkshopGuideRenderer {
    private static final int COLOR_WATER = 0x58ACD9;
    private static final int COLOR_HEAT = 0xF28527;
    private static final int COLOR_DRIVE = 0xF2BE49;
    private static final int COLOR_SEAL = 0x9ADCF2;

    private record GuideBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int rgb) {}

    private WorkshopGuideRenderer() {
    }

    public static void onExtractOutline(ExtractBlockOutlineRenderStateEvent event) {
        ClientLevel level = event.getLevel();
        BlockPos pos = event.getBlockPos();
        BlockState state = event.getBlockState();
        List<GuideBox> guides = collectGuides(level, pos, state);
        if (guides.isEmpty()) return;

        float phase = (level.getGameTime() % 60L) / 60.0F;
        float pulse = 0.38F + 0.48F * (float) (0.5 + 0.5 * Math.sin(phase * Math.PI * 2.0));
        int alpha = Math.clamp((int) (pulse * 220.0F), 60, 215);

        event.addCustomRenderer(new CornerBracketOutline(guides, alpha));
    }

    private static List<GuideBox> collectGuides(ClientLevel level, BlockPos pos, BlockState state) {
        List<GuideBox> guides = new ArrayList<>();

        if (state.is(ImperfectMaterials.WATERWHEEL.get())) {
            Direction facing = state.getValue(WaterwheelBlock.FACING);
            if (!state.getValue(WaterwheelBlock.SPINNING)) {
                BlockPos above = pos.above();
                if (level.getBlockState(above).isAir()) {
                    guides.add(insetBox(above, 0.16, COLOR_WATER));
                }
            } else if (!hasAdjacentDrivenMachine(level, pos, facing)) {
                BlockPos axle = pos.relative(facing);
                if (level.getBlockState(axle).isAir()) {
                    guides.add(insetBox(axle, 0.18, COLOR_DRIVE));
                }
            }
        } else if (state.is(ImperfectMaterials.WATER_PUMP.get())) {
            Direction facing = state.getValue(WaterPumpBlock.FACING);
            if (!state.getValue(WaterPumpBlock.SEALED)) {
                // Delicate ring around the pump's unsealed flange seam
                guides.add(new GuideBox(
                        pos.getX() + 0.05, pos.getY() + 0.43, pos.getZ() + 0.05,
                        pos.getX() + 0.95, pos.getY() + 0.57, pos.getZ() + 0.95, COLOR_SEAL));
            } else if (!hasWaterIntake(level, pos, facing)) {
                BlockPos back = pos.relative(facing.getOpposite());
                if (level.getBlockState(back).isAir()) {
                    guides.add(insetBox(back, 0.18, COLOR_WATER));
                }
            } else if (!hasAdjacentWaterwheel(level, pos)) {
                BlockPos side = pos.relative(facing.getClockWise());
                if (level.getBlockState(side).isAir()) {
                    guides.add(insetBox(side, 0.18, COLOR_DRIVE));
                }
            }
        } else if (state.is(ImperfectMaterials.DYNAMO.get())) {
            Direction facing = state.getValue(DynamoBlock.FACING);
            if (!state.getValue(DynamoBlock.GENERATING) && !hasAdjacentWaterwheel(level, pos)) {
                BlockPos side = pos.relative(facing.getClockWise());
                if (level.getBlockState(side).isAir()) {
                    guides.add(insetBox(side, 0.18, COLOR_DRIVE));
                }
            } else if (!hasAdjacentCable(level, pos)) {
                BlockPos top = pos.above();
                if (level.getBlockState(top).isAir()) {
                    guides.add(new GuideBox(
                            top.getX() + 0.34, top.getY() + 0.04, top.getZ() + 0.34,
                            top.getX() + 0.66, top.getY() + 0.36, top.getZ() + 0.66, COLOR_HEAT));
                }
            }
        } else if (state.is(ImperfectMaterials.TRIP_HAMMER.get())) {
            Direction facing = state.getValue(TripHammerBlock.FACING);
            BlockPos anvilPos = state.getValue(TripHammerBlock.EXTENSION) ? pos : pos.relative(facing.getOpposite());
            if (!hasCampfireHeat(level, anvilPos)) {
                // Prefer subtle under-anvil hearth hint if open, otherwise beside anvil
                BlockPos below = anvilPos.below();
                if (level.getBlockState(below).isAir()) {
                    guides.add(insetBox(below, 0.18, COLOR_HEAT));
                } else {
                    BlockPos beside = anvilPos.relative(facing.getOpposite());
                    if (level.getBlockState(beside).isAir()) {
                        guides.add(new GuideBox(
                                beside.getX() + 0.18, beside.getY() + 0.04, beside.getZ() + 0.18,
                                beside.getX() + 0.82, beside.getY() + 0.42, beside.getZ() + 0.82, COLOR_HEAT));
                    }
                }
            }
        }
        return guides;
    }

    private static GuideBox insetBox(BlockPos p, double inset, int rgb) {
        return new GuideBox(
                p.getX() + inset, p.getY() + inset, p.getZ() + inset,
                p.getX() + 1.0 - inset, p.getY() + 1.0 - inset, p.getZ() + 1.0 - inset, rgb);
    }

    private static boolean hasAdjacentDrivenMachine(ClientLevel level, BlockPos pos, Direction facing) {
        for (Direction side : new Direction[]{facing, facing.getOpposite()}) {
            BlockState s = level.getBlockState(pos.relative(side));
            if (s.is(ImperfectMaterials.TRIP_HAMMER.get())
                    || s.is(ImperfectMaterials.WATER_PUMP.get())
                    || s.is(ImperfectMaterials.DYNAMO.get())) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasAdjacentWaterwheel(ClientLevel level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(d)).is(ImperfectMaterials.WATERWHEEL.get())) return true;
        }
        return false;
    }

    private static boolean hasAdjacentCable(ClientLevel level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            BlockState s = level.getBlockState(pos.relative(d));
            if (s.is(ImperfectMaterials.COPPER_CABLE.get()) || s.is(ImperfectMaterials.WORKSHOP_LAMP.get())) return true;
        }
        return false;
    }

    private static boolean hasWaterIntake(ClientLevel level, BlockPos pos, Direction facing) {
        return level.getFluidState(pos.below()).is(FluidTags.WATER)
                || level.getFluidState(pos.relative(facing.getOpposite())).is(FluidTags.WATER);
    }

    private static boolean hasCampfireHeat(ClientLevel level, BlockPos bed) {
        for (Direction d : Direction.values()) {
            if (CampfireBlock.isLitCampfire(level.getBlockState(bed.relative(d)))) return true;
        }
        return false;
    }

    private record CornerBracketOutline(List<GuideBox> boxes, int alpha) implements CustomBlockOutlineRenderer {
        @Override
        public boolean render(
                BlockOutlineRenderState outlineState, MultiBufferSource.BufferSource bufferSource,
                PoseStack poseStack, boolean translucentPass, LevelRenderState levelState) {
            Vec3 cam = levelState.cameraRenderState.pos;
            VertexConsumer consumer = bufferSource.getBuffer(RenderTypes.linesTranslucent());
            PoseStack.Pose pose = poseStack.last();
            for (GuideBox box : boxes) {
                int r = (box.rgb >> 16) & 0xFF;
                int g = (box.rgb >> 8) & 0xFF;
                int b = box.rgb & 0xFF;
                drawCornerBrackets(pose, consumer,
                        (float) (box.minX - cam.x), (float) (box.minY - cam.y), (float) (box.minZ - cam.z),
                        (float) (box.maxX - cam.x), (float) (box.maxY - cam.y), (float) (box.maxZ - cam.z),
                        r, g, b, alpha);
            }
            return false;
        }

        private static void drawCornerBrackets(
                PoseStack.Pose pose, VertexConsumer vc,
                float x1, float y1, float z1, float x2, float y2, float z2,
                int r, int g, int b, int a) {
            float tx = Math.min(0.16F, (x2 - x1) * 0.28F);
            float ty = Math.min(0.16F, (y2 - y1) * 0.28F);
            float tz = Math.min(0.16F, (z2 - z1) * 0.28F);

            float[] xs = {x1, x2};
            float[] ys = {y1, y2};
            float[] zs = {z1, z2};
            for (int ix = 0; ix < 2; ix++) {
                float sx = ix == 0 ? tx : -tx;
                for (int iy = 0; iy < 2; iy++) {
                    float sy = iy == 0 ? ty : -ty;
                    for (int iz = 0; iz < 2; iz++) {
                        float sz = iz == 0 ? tz : -tz;
                        float cx = xs[ix], cy = ys[iy], cz = zs[iz];
                        line(pose, vc, cx, cy, cz, cx + sx, cy, cz, r, g, b, a);
                        line(pose, vc, cx, cy, cz, cx, cy + sy, cz, r, g, b, a);
                        line(pose, vc, cx, cy, cz, cx, cy, cz + sz, r, g, b, a);
                    }
                }
            }
        }

        private static void line(
                PoseStack.Pose pose, VertexConsumer vc,
                float x1, float y1, float z1, float x2, float y2, float z2,
                int r, int g, int b, int a) {
            float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-4F) return;
            float nx = dx / len, ny = dy / len, nz = dz / len;
            vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(2.0F);
            vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(2.0F);
        }
    }
}
