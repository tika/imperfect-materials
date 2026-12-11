package me.swpie.impat.lab;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.Channels;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.function.Function;

/** One newline-delimited JSON request and response per connection, in an owner-only directory. */
final class LabSocket implements AutoCloseable {
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).serializeNulls().create();
    private static final int MAX_REQUEST_BYTES = 64 * 1024;
    private final Path path;
    private final ServerSocketChannel listener;
    private final Set<SocketChannel> clients = ConcurrentHashMap.newKeySet();
    private final Semaphore slots = new Semaphore(16);

    LabSocket(Path path, Function<JsonObject, JsonObject> handler) throws IOException {
        var privateMode = PosixFilePermissions.fromString("rwx------");
        Path directory = path.getParent();
        if (!Files.exists(directory, LinkOption.NOFOLLOW_LINKS)) {
            Files.createDirectory(directory, PosixFilePermissions.asFileAttribute(privateMode));
        }
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)
                || !Files.getPosixFilePermissions(directory).equals(privateMode)) {
            throw new IOException("Lab socket directory must be a private (0700) directory: " + directory);
        }
        // ServerStartedEvent fires only after this dedicated world's session lock is held.
        if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
            int fileType = (int) Files.getAttribute(path, "unix:mode", LinkOption.NOFOLLOW_LINKS) & 0170000;
            if (fileType != 0140000) throw new IOException("Refusing to replace a non-socket file: " + path);
            Files.delete(path);
        }
        this.path = path;
        listener = ServerSocketChannel.open(StandardProtocolFamily.UNIX);
        try {
            listener.bind(UnixDomainSocketAddress.of(path));
        } catch (IOException | RuntimeException e) {
            listener.close();
            throw e;
        }
        Thread.ofVirtual().name("lab-socket").start(() -> accept(handler));
    }

    private void accept(Function<JsonObject, JsonObject> handler) {
        while (listener.isOpen()) {
            try {
                var client = listener.accept();
                if (!slots.tryAcquire()) {
                    client.close();
                    continue;
                }
                clients.add(client);
                if (!listener.isOpen()) client.close();
                Thread.ofVirtual().name("lab-request").start(() -> {
                    try (client) {
                        respond(client, handler);
                    } catch (IOException ignored) {
                        // The caller may have disconnected while an operation was in flight.
                    } finally {
                        clients.remove(client);
                        slots.release();
                    }
                });
            } catch (IOException e) {
                if (listener.isOpen()) LabEngine.LOGGER.error("Lab socket accept failed", e);
                return;
            }
        }
    }

    private static void respond(SocketChannel client, Function<JsonObject, JsonObject> handler) throws IOException {
        var input = new BufferedInputStream(Channels.newInputStream(client));
        var bytes = new ByteArrayOutputStream();
        String response;
        try {
            int next;
            while ((next = input.read()) != '\n') {
                if (next == -1) throw new IllegalArgumentException("Expected one newline-terminated JSON request");
                if (bytes.size() == MAX_REQUEST_BYTES) throw new IllegalArgumentException("Request exceeds 64 KiB");
                bytes.write(next);
            }
            var request = JSON.fromJson(bytes.toString(StandardCharsets.UTF_8), JsonObject.class);
            if (request == null) throw new IllegalArgumentException("Expected a JSON object");
            var success = new JsonObject();
            success.addProperty("ok", true);
            success.add("result", handler.apply(request));
            // Serialize strictly before sending any part of the response.
            response = JSON.toJson(success);
        } catch (RuntimeException e) {
            var failure = new JsonObject();
            failure.addProperty("ok", false);
            failure.addProperty("error", LabEngine.message(e));
            response = JSON.toJson(failure);
        }
        Channels.newOutputStream(client).write((response + "\n").getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void close() throws IOException {
        listener.close();
        for (var client : clients) {
            client.close();
        }
        Files.deleteIfExists(path);
    }
}
