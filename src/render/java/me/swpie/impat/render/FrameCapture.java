package me.swpie.impat.render;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/** One frozen-tick capture per client process. All state stays on the client thread. */
@EventBusSubscriber(modid = "impmat_render", value = Dist.CLIENT)
public final class FrameCapture {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson JSON = new Gson();
    private static final boolean ENABLED = Boolean.getBoolean("lab.render.capture");
    private static final int SETTLED_FRAMES = 6;
    private static final long SAMPLE_INTERVAL_NS = 100_000_000;
    private static final int MAX_SAMPLES = 20;

    private static Job job;
    private static boolean joined;
    private static boolean posed;
    private static boolean reading;
    private static boolean done;
    private static int settledFrames;
    private static int samples;
    private static long nextSample;
    private static int[] previousPixels;

    public record Camera(double x, double y, double z, float yaw, float pitch, String dimension) {
        Vec3 position() {
            return new Vec3(x, y, z);
        }
    }

    private record Job(long tick, Camera camera, String reference) {}
    private record Comparison(int reference_width, int reference_height, Integer changed_pixels, boolean equal) {}
    private record Result(int width, int height, int stable_samples, Comparison comparison) {}

    public static boolean enabled() {
        return ENABLED;
    }

    public static Camera fixedCamera() {
        return posed ? job.camera() : null;
    }

    @SubscribeEvent
    static void clientTick(ClientTickEvent.Pre event) {
        if (!ENABLED || done) return;
        var mc = Minecraft.getInstance();
        try {
            if (job == null) {
                job = JSON.fromJson(Files.readString(Path.of("job.json")), Job.class);
                configure(mc);
            }
            if (mc.gui.screen() instanceof DisconnectedScreen disconnected) {
                fail(mc, new IOException(disconnected.getNarrationMessage().getString()));
            } else if (!joined && mc.player != null && mc.level != null) {
                Files.createFile(Path.of("joined"));
                joined = true;
            }
            if (joined && !posed && Files.exists(Path.of("posed")) && hasPose(mc)) {
                mc.gui.hud.getChat().clearMessages(true);
                posed = true;
            }
        } catch (Exception error) {
            fail(mc, error);
        }
    }

    private static void configure(Minecraft mc) {
        var options = mc.options;
        options.pauseOnLostFocus = false;
        options.joinedFirstServer = true;
        options.tutorialStep = TutorialSteps.NONE;
        options.setCameraType(CameraType.FIRST_PERSON);
        options.cloudStatus().set(CloudStatus.OFF);
        options.chatVisibility().set(ChatVisiblity.HIDDEN);
        options.bobView().set(false);
        options.fov().set(70);
        options.fovEffectScale().set(0.0);
        options.screenEffectScale().set(0.0);
        options.renderDistance().set(6);
        options.chunkSectionFadeInTime().set(0.0);
        options.showSubtitles().set(false);
        options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.0);
        if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
    }

    private static boolean hasPose(Minecraft mc) {
        if (mc.player == null || mc.level == null || !mc.player.isSpectator()) return false;
        Camera camera = job.camera();
        return mc.level.dimension().identifier().toString().equals(camera.dimension())
                && mc.player.getEyePosition().distanceToSqr(camera.position()) < 1.0e-8
                && Math.abs(mc.player.getYRot() - camera.yaw()) < 0.001
                && Math.abs(mc.player.getXRot() - camera.pitch()) < 0.001;
    }

    @SubscribeEvent
    static void afterFrame(RenderFrameEvent.Post event) {
        if (!posed || reading || done) return;
        var mc = Minecraft.getInstance();
        if (!hasPose(mc) || mc.gui.screen() != null || mc.gui.overlay() != null
                || !mc.level.tickRateManager().isFrozen() || mc.level.getGameTime() != job.tick()
                || !chunksLoaded(mc)
                || mc.level.getLightEngine().hasLightWork()
                || !mc.levelRenderer.isSectionCompiledAndVisible(BlockPos.containing(job.camera().position()), 0)
                || !mc.levelRenderer.hasRenderedAllSections()) {
            settledFrames = 0;
            previousPixels = null;
            return;
        }
        if (++settledFrames < SETTLED_FRAMES || System.nanoTime() < nextSample) return;
        reading = true;
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), image -> readback(mc, image));
    }

    private static boolean chunksLoaded(Minecraft mc) {
        int radius = mc.options.getEffectiveRenderDistance();
        var center = SectionPos.of(BlockPos.containing(job.camera().position()));
        int centerX = center.x();
        int centerZ = center.z();
        var chunks = mc.level.getChunkSource();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int cx = centerX + dx;
                int cz = centerZ + dz;
                if (ChunkTrackingView.isInViewDistance(centerX, centerZ, radius, cx, cz)
                        && !chunks.hasChunk(cx, cz)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void readback(Minecraft mc, NativeImage image) {
        try (image) {
            int[] pixels = image.getPixelsABGR();
            samples++;
            if (Arrays.equals(previousPixels, pixels)) {
                Comparison comparison = compare(image);
                image.writeToFile(Path.of("frame.png"));
                writeAtomically("capture.json", JSON.toJson(new Result(image.getWidth(), image.getHeight(), samples, comparison)));
                done = true;
                mc.stop();
            } else if (samples >= MAX_SAMPLES) {
                fail(mc, new IOException("The frozen scene did not settle to pixel-identical frames"));
            } else {
                previousPixels = pixels;
                nextSample = System.nanoTime() + SAMPLE_INTERVAL_NS;
            }
        } catch (Exception error) {
            fail(mc, error);
        } finally {
            reading = false;
        }
    }

    private static Comparison compare(NativeImage image) throws IOException {
        if (job.reference() == null) return null;
        try (var input = Files.newInputStream(Path.of(job.reference()));
             var reference = NativeImage.read(input)) {
            int width = reference.getWidth();
            int height = reference.getHeight();
            if (image.getWidth() != width || image.getHeight() != height) return new Comparison(width, height, null, false);
            int[] actual = image.getPixelsABGR();
            int[] expected = reference.getPixelsABGR();
            int changed = 0;
            for (int i = 0; i < actual.length; i++) {
                if (actual[i] != expected[i]) changed++;
            }
            return new Comparison(width, height, changed, changed == 0);
        }
    }

    private static void writeAtomically(String file, String content) throws IOException {
        Path temporary = Path.of(file + ".tmp");
        Files.writeString(temporary, content);
        Files.move(temporary, Path.of(file), StandardCopyOption.ATOMIC_MOVE);
    }

    private static void fail(Minecraft mc, Exception error) {
        LOGGER.error("Lab frame capture failed", error);
        try {
            writeAtomically("capture-error.txt", error.getMessage() == null ? error.toString() : error.getMessage());
        } catch (IOException writingError) {
            LOGGER.error("Could not write capture error", writingError);
        }
        done = true;
        mc.stop();
    }
}
