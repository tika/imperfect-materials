package me.swpie.impat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.block.CopperCableBlock;
import me.swpie.impat.foundation.block.DynamoBlock;
import me.swpie.impat.foundation.block.TripHammerBlock;
import me.swpie.impat.foundation.block.WaterPumpBlock;
import me.swpie.impat.foundation.block.WaterwheelBlock;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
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
 * Renders soft, pulsing, mystical dotted 3D guide outlines around incomplete or idle workshop machines
 * when targeted, showing visually where water, heat, mechanical drive, gaskets, or cables belong.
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
        float pulse = 0.45F + 0.45F * (float) (0.5 + 0.5 * Math.sin(phase * Math.PI * 2.0));
        int alpha = Math.clamp((int) (pulse * 230.0F), 70, 235);
        float dashScroll = (level.getGameTime() % 40L) / 40.0F;

        event.addCustomRenderer(new DottedGuideOutline(guides, alpha, dashScroll));
    }

    private static List<GuideBox> collectGuides(ClientLevel level, BlockPos pos, BlockState state) {
        List<GuideBox> guides = new ArrayList<>();

        if (state.is(ImperfectMaterials.WATERWHEEL.get())) {
            Direction facing = state.getValue(WaterwheelBlock.FACING);
            if (!state.getValue(WaterwheelBlock.SPINNING)) {
                // Show glowing blue water guide above or beside the wheel (perpendicular to axle)
                BlockPos above = pos.above();
                if (level.getBlockState(above).isAir()) {
                    guides.add(blockBox(above, 0.08, COLOR_WATER));
                }
                Direction sideA = facing.getClockWise();
                if (level.getBlockState(pos.relative(sideA)).isAir()) {
                    guides.add(blockBox(pos.relative(sideA), 0.12, COLOR_WATER));
                }
            }
            if (!hasAdjacentDrivenMachine(level, pos, facing)) {
                BlockPos axleA = pos.relative(facing);
                if (level.getBlockState(axleA).isAir()) {
                    guides.add(blockBox(axleA, 0.10, COLOR_DRIVE));
                }
            }
        } else if (state.is(ImperfectMaterials.WATER_PUMP.get())) {
            Direction facing = state.getValue(WaterPumpBlock.FACING);
            if (!state.getValue(WaterPumpBlock.SEALED)) {
                // Pulsing highlight right around the pump's unsealed center flange seam
                guides.add(new GuideBox(
                        pos.getX() + 0.04, pos.getY() + 0.42, pos.getZ() + 0.04,
                        pos.getX() + 0.96, pos.getY() + 0.58, pos.getZ() + 0.96, COLOR_SEAL));
            }
            if (!hasWaterIntake(level, pos, facing)) {
                BlockPos back = pos.relative(facing.getOpposite());
                if (level.getBlockState(back).isAir()) {
                    guides.add(blockBox(back, 0.10, COLOR_WATER));
                }
            }
            if (!hasAdjacentWaterwheel(level, pos)) {
                BlockPos side = pos.relative(facing.getClockWise());
                if (level.getBlockState(side).isAir()) {
                    guides.add(blockBox(side, 0.10, COLOR_DRIVE));
                }
            }
        } else if (state.is(ImperfectMaterials.DYNAMO.get())) {
            Direction facing = state.getValue(DynamoBlock.FACING);
            if (!state.getValue(DynamoBlock.GENERATING) && !hasAdjacentWaterwheel(level, pos)) {
                BlockPos side = pos.relative(facing.getClockWise());
                if (level.getBlockState(side).isAir()) {
                    guides.add(blockBox(side, 0.10, COLOR_DRIVE));
                }
            }
            if (!hasAdjacentCable(level, pos)) {
                BlockPos top = pos.above();
                if (level.getBlockState(top).isAir()) {
                    guides.add(new GuideBox(
                            top.getX() + 0.30, top.getY() + 0.04, top.getZ() + 0.30,
                            top.getX() + 0.70, top.getY() + 0.44, top.getZ() + 0.70, COLOR_HEAT));
                }
            }
        } else if (state.is(ImperfectMaterials.TRIP_HAMMER.get())) {
            Direction facing = state.getValue(TripHammerBlock.FACING);
            BlockPos anvilPos = state.getValue(TripHammerBlock.EXTENSION) ? pos : pos.relative(facing.getOpposite());
            if (!hasCampfireHeat(level, anvilPos)) {
                BlockPos beside = anvilPos.relative(facing.getOpposite());
                if (level.getBlockState(beside).isAir()) {
                    guides.add(blockBox(beside, 0.10, COLOR_HEAT));
                }
            }
        }
        return guides;
    }

    private static GuideBox blockBox(BlockPos p, double inset, int rgb) {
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

    private record DottedGuideOutline(List<GuideBox> boxes, int alpha, float scroll) implements CustomBlockOutlineRenderer {
        @Override
        public boolean render(
                BlockOutlineRenderState outlineState, SubmitNodeCollector collector,
                PoseStack poseStack, LevelRenderState levelState) {
            Vec3 cam = levelState.cameraRenderState.pos;
            collector.submitCustomGeometry(poseStack, RenderTypes.linesTranslucent(), (pose, consumer) -> {
                for (GuideBox box : boxes) {
                    int r = (box.rgb >> 16) & 0xFF;
                    int g = (box.rgb >> 8) & 0xFF;
                    int b = box.rgb & 0xFF;
                    drawDottedBox(pose, consumer,
                            (float) (box.minX - cam.x), (float) (box.minY - cam.y), (float) (box.minZ - cam.z),
                            (float) (box.maxX - cam.x), (float) (box.maxY - cam.y), (float) (box.maxZ - cam.z),
                            r, g, b, alpha, scroll);
                }
            });
            // Return false so vanilla still renders the normal block selection outline on the targeted machine.
            return false;
        }

        private static void drawDottedBox(
                PoseStack.Pose pose, VertexConsumer vc,
                float x1, float y1, float z1, float x2, float y2, float z2,
                int r, int g, int b, int a, float scroll) {
            // 12 edges of the box drawn as softly scrolling mystical dotted dashes
            drawDottedEdge(pose, vc, x1, y1, z1, x2, y1, z1, r, g, b, a, scroll);
            drawDottedEdge(pose, vc, x1, y2, z1, x2, y2, z1, r, g, b, a, scroll);
            drawDottedEdge(pose, vc, x1, y1, z2, x2, y1, z2, r, g, b, a, scroll);
            drawDottedEdge(pose, vc, x1, y2, z2, x2, y2, z2, r, g, b, a, scroll);

            drawDottedEdge(pose, vc, x1, y1, z1, x1, y2, z1, r, g, b, a, scroll);
            drawDottedEdge(pose, vc, x2, y1, z1, x2, y2, z1, r, g, b, a, scroll);
            drawDottedEdge(pose, vc, x1, y1, z2, x1, y2, z2, r, g, b, a, scroll);
            drawDottedEdge(pose, vc, x2, y1, z2, x2, y2, z2, r, g, b, a, scroll);

            drawDottedEdge(pose, vc, x1, y1, z1, x1, y1, z2, r, g, b, a, scroll);
            drawDottedEdge(pose, vc, x2, y1, z1, x2, y1, z2, r, g, b, a, scroll);
            drawDottedEdge(pose, vc, x1, y2, z1, x1, y2, z2, r, g, b, a, scroll);
            drawDottedEdge(pose, vc, x2, y2, z1, x2, y2, z2, r, g, b, a, scroll);
        }

        private static void drawDottedEdge(
                PoseStack.Pose pose, VertexConsumer vc,
                float x1, float y1, float z1, float x2, float y2, float z2,
                int r, int g, int b, int a, float scroll) {
            float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (len < 1e-4F) return;
            float nx = dx / len, ny = dy / len, nz = dz / len;
            int segments = Math.max(3, Math.round(len * 6.0F));
            float step = 1.0F / segments;
            float dash = step * 0.48F;
            for (int i = 0; i < segments; i++) {
                float t0 = (i * step + scroll * step) % 1.0F;
                float t1 = Math.min(1.0F, t0 + dash);
                if (t1 <= t0) continue;
                vc.addVertex(pose, x1 + dx * t0, y1 + dy * t0, z1 + dz * t0)
                        .setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(2.5F);
                vc.addVertex(pose, x1 + dx * t1, y1 + dy * t1, z1 + dz * t1)
                        .setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(2.5F);
            }
        }
    }
}
