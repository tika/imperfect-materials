package me.swpie.impat.lab;

import com.google.gson.JsonObject;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.GameType;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;

/** Reserves an exact frozen tick while a local render client connects and captures it. */
final class LabFrame {
    private static final long RESERVATION_TIME = Duration.ofMinutes(4).toNanos();
    private final DedicatedServer server;
    private volatile Reservation active;

    LabFrame(DedicatedServer server) {
        this.server = server;
    }

    JsonObject begin(JsonObject request, String gameAddress) throws UnknownHostException {
        requireIdle();
        verifyLocalOffline();
        long tick;
        var tickValue = request.get("tick");
        if (tickValue == null || !tickValue.isJsonPrimitive() || !tickValue.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("tick must be an exact nonnegative integer");
        }
        try {
            tick = tickValue.getAsBigDecimal().longValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException("tick must be an exact nonnegative integer");
        }
        if (tick < 0) throw new IllegalArgumentException("tick must be an exact nonnegative integer");
        verifyTick(tick);
        String player = LabEngine.string(request, "player");
        if (!player.matches("LabFrame[0-9a-f]{8}") || server.getPlayerList().getPlayerByName(player) != null) {
            throw new IllegalArgumentException("Expected an unused Lab frame player name");
        }
        if (!request.has("camera") || !request.get("camera").isJsonObject()) {
            throw new IllegalArgumentException("Expected a camera object");
        }
        var camera = request.getAsJsonObject("camera");
        ServerLevel level = camera.has("dimension")
                ? LabInspection.level(server, LabEngine.string(camera, "dimension")) : server.overworld();
        var pose = new Pose(level, coordinate(camera, "x", 30_000_000), coordinate(camera, "y", 20_000_000),
                coordinate(camera, "z", 30_000_000), (float) coordinate(camera, "yaw", 180),
                (float) coordinate(camera, "pitch", 90));
        String id = UUID.randomUUID().toString();
        active = new Reservation(id, player, tick, pose, System.nanoTime() + RESERVATION_TIME);
        var result = new JsonObject();
        result.addProperty("reservation", id);
        result.addProperty("game_address", gameAddress);
        return result;
    }

    JsonObject position(JsonObject request) {
        Reservation reservation = requireReservation(request);
        verifyTick(reservation.tick());
        var result = new JsonObject();
        var player = server.getPlayerList().getPlayerByName(reservation.player());
        result.addProperty("positioned", player != null);
        if (player != null) {
            if (!player.isSpectator() && !player.setGameMode(GameType.SPECTATOR)) {
                throw new IllegalStateException("Cannot switch the render player to spectator mode");
            }
            var pose = reservation.pose();
            if (!player.teleportTo(pose.level(), pose.x(), pose.y() - player.getEyeHeight(), pose.z(),
                    Set.of(), pose.yaw(), pose.pitch(), true)) {
                throw new IllegalStateException("Could not teleport the render player to the camera");
            }
            server.forceGameTimeSynchronization();
        }
        return result;
    }

    JsonObject end(JsonObject request) {
        var reservation = requireReservation(request);
        active = null;
        verifyTick(reservation.tick());
        return new JsonObject();
    }

    void requireIdle() {
        expire();
        if (active != null) throw new IllegalStateException("A frame is being captured at tick " + active.tick());
    }

    boolean allowsPlayer(NameAndId player) {
        Reservation reservation = active;
        return reservation != null && System.nanoTime() - reservation.deadline() < 0
                && player.equals(NameAndId.createOffline(reservation.player()));
    }

    private Reservation requireReservation(JsonObject request) {
        expire();
        if (active == null || !active.id().equals(LabEngine.string(request, "reservation"))) {
            throw new IllegalStateException("Frame reservation expired or was not found");
        }
        return active;
    }

    private void expire() {
        if (active != null && System.nanoTime() - active.deadline() >= 0) active = null;
    }

    private void verifyTick(long tick) {
        long actual = server.overworld().getGameTime();
        if (!server.tickRateManager().isFrozen() || actual != tick) {
            throw new IllegalStateException("Frame requires a frozen world at game tick " + tick + "; current tick is " + actual);
        }
    }

    private void verifyLocalOffline() throws UnknownHostException {
        String ip = server.getLocalIp();
        if (server.usesAuthentication() || ip.isBlank() || !InetAddress.getByName(ip).isLoopbackAddress()) {
            throw new IllegalStateException("Rendering requires a private Lab engine bound to loopback with online-mode=false");
        }
    }

    private static double coordinate(JsonObject camera, String key, double limit) {
        var value = camera.get(key);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            double number = value.getAsDouble();
            if (Double.isFinite(number) && Math.abs(number) <= limit) return number;
        }
        throw new IllegalArgumentException("camera." + key + " must be a number between " + -limit + " and " + limit);
    }

    private record Pose(ServerLevel level, double x, double y, double z, float yaw, float pitch) {}
    private record Reservation(String id, String player, long tick, Pose pose, long deadline) {}
}
