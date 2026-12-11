package lab;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Boots a dedicated server headless, waits for "Done (", sends "stop" on stdin and checks the log.
 *
 * <pre>
 * ServerSmoke dev      --launch-script F --game-dir D --report-dir R [common options]
 * ServerSmoke released --mod-jar F --neoforge-version V --cache-dir C --game-dir D --report-dir R [common options]
 *
 * common options:
 *   --timeout SECONDS          time allowed from launch to "Done (" (default 300)
 *   --stop-timeout SECONDS     time allowed from "stop" to process exit (default 60)
 *   --ignore-file F            regexes for log lines that must not fail the run (one per line, "# reason" required)
 *   --variant NAME             a boot variant; repeatable. Followed by zero or more
 *   --file REL=CONTENT         files to write into the game dir before boot ("\n" is a newline)
 *   --expect REGEX             latest.log must contain a matching line (proves a toggle took effect)
 *   --reject REGEX             latest.log must not contain a matching line
 * </pre>
 * With no --variant, one "default" variant is run. Exit code 0 only when every variant passes.
 */
public final class ServerSmoke {
    private static final Pattern ANSI = Pattern.compile("\u001B\\[[;\\d]*[A-Za-z]");
    private static final Pattern DONE = Pattern.compile("Done \\(\\d+[.,]\\d+s\\)!");
    private static final Pattern ERROR_LEVEL = Pattern.compile("\\[[^\\[\\]]*/(ERROR|FATAL)]");
    /**
     * A stack frame, or the "... 19 more" line that ends a cause. Frames may carry a module prefix
     * ("TRANSFORMER/minecraft@26.3/") and NeoForge's jar suffix ("~[minecraft.jar:?] {}").
     */
    private static final Pattern STACK_FRAME = Pattern.compile("^\\s+(at \\S+\\(.*\\).*|\\.\\.\\. \\d+ more)$");
    private static final Pattern CAUSED_BY = Pattern.compile("^(Caused by: |Exception in thread )");
    private static final Pattern THROWABLE_HEADLINE = Pattern.compile("^[\\w$.]+(Exception|Error|Throwable)(: .*)?$");

    private record Variant(String name, Map<String, String> files, List<Pattern> expect, List<Pattern> reject) {
        Variant(String name) {
            this(name, new LinkedHashMap<>(), new ArrayList<>(), new ArrayList<>());
        }
    }

    private record Result(boolean passed, List<String> problems) {}

    private static final List<Process> LIVE = new ArrayList<>();

    public static void main(String[] argv) throws Exception {
        if (argv.length == 0) {
            usage();
        }
        String mode = argv[0];
        Map<String, String> opts = new LinkedHashMap<>();
        List<Variant> variants = new ArrayList<>();
        for (int i = 1; i < argv.length; i++) {
            String key = argv[i];
            if (i + 1 >= argv.length) {
                usage();
            }
            String value = argv[++i];
            switch (key) {
                case "--variant" -> variants.add(new Variant(value));
                case "--file", "--expect", "--reject" -> {
                    if (variants.isEmpty()) variants.add(new Variant("default"));
                    Variant v = variants.getLast();
                    switch (key) {
                        case "--file" -> {
                            int eq = value.indexOf('=');
                            v.files().put(value.substring(0, eq), value.substring(eq + 1).replace("\\n", "\n"));
                        }
                        case "--expect" -> v.expect().add(Pattern.compile(value));
                        default -> v.reject().add(Pattern.compile(value));
                    }
                }
                default -> opts.put(key, value);
            }
        }
        if (variants.isEmpty()) {
            variants.add(new Variant("default"));
        }
        Runtime.getRuntime().addShutdownHook(new Thread(ServerSmoke::killAll));

        Path gameDir = Path.of(require(opts, "--game-dir")).toAbsolutePath();
        Path reportDir = Path.of(require(opts, "--report-dir")).toAbsolutePath();
        int timeout = Integer.parseInt(opts.getOrDefault("--timeout", "300"));
        int stopTimeout = Integer.parseInt(opts.getOrDefault("--stop-timeout", "60"));
        List<Pattern> ignores = readIgnores(opts.get("--ignore-file"));
        String tag = "[" + (mode.equals("dev") ? "labServerSmoke" : "labReleasedJar") + "]";

        List<String> command;
        Path installedServer = null;
        String neoVersion = null;
        switch (mode) {
            case "dev" -> {
                Path script = Path.of(require(opts, "--launch-script")).toAbsolutePath();
                // The MDG launch script cds into the run's gameDirectory, which must be our --game-dir.
                String text = Files.readString(script);
                if (!text.contains(gameDir.toString())) {
                    throw new IllegalStateException("launch script " + script + " does not run in " + gameDir);
                }
                command = List.of("/bin/sh", script.toString());
            }
            case "released" -> {
                neoVersion = require(opts, "--neoforge-version");
                installedServer = ensureInstalledServer(tag, Path.of(require(opts, "--cache-dir")).toAbsolutePath(), neoVersion);
                String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
                String argsFile = "libraries/net/neoforged/neoforge/" + neoVersion + "/"
                        + (isWindows() ? "win_args.txt" : "unix_args.txt");
                command = List.of(java, "@user_jvm_args.txt", "@" + argsFile, "nogui");
            }
            default -> {
                usage();
                return;
            }
        }

        Files.createDirectories(reportDir);
        boolean allPassed = true;
        for (Variant variant : variants) {
            System.out.println(tag + " ===== variant '" + variant.name() + "' =====");
            deleteTree(gameDir);
            Files.createDirectories(gameDir);
            if (installedServer != null) {
                stageReleasedServer(installedServer, gameDir, Path.of(require(opts, "--mod-jar")).toAbsolutePath());
            }
            Files.writeString(gameDir.resolve("eula.txt"), "eula=true\n");
            Files.writeString(gameDir.resolve("server.properties"), String.join("\n",
                    "server-port=" + freePort(),
                    "enable-rcon=false",
                    "enable-query=false",
                    "online-mode=false",
                    // On Linux, formatting the failed KQueue availability probe can break the debug appender.
                    "use-native-transport=false",
                    "") );
            for (var file : variant.files().entrySet()) {
                Path target = gameDir.resolve(file.getKey());
                Files.createDirectories(target.getParent());
                Files.writeString(target, file.getValue());
                System.out.println(tag + " wrote " + file.getKey() + ": " + file.getValue().strip().replace("\n", " | "));
            }

            Path variantReport = reportDir.resolve(variant.name());
            deleteTree(variantReport);
            Files.createDirectories(variantReport);
            Result result = boot(tag, command, gameDir, variantReport.resolve("console.log"), timeout, stopTimeout, ignores);
            result = checkMarkers(variant, gameDir.resolve("logs/latest.log"), result);
            copyIfExists(gameDir.resolve("logs"), variantReport.resolve("logs"));
            copyIfExists(gameDir.resolve("crash-reports"), variantReport.resolve("crash-reports"));
            copyIfExists(gameDir.resolve("config"), variantReport.resolve("config"));

            if (result.passed()) {
                System.out.println(tag + " PASS variant '" + variant.name() + "'");
            } else {
                allPassed = false;
                // stdout, not stderr, so the report stays in order with the server output in Gradle's console.
                System.out.println(tag + " FAIL variant '" + variant.name() + "':");
                result.problems().stream().limit(40).forEach(p -> System.out.println("  " + p));
                if (result.problems().size() > 40) {
                    System.out.println("  ... " + (result.problems().size() - 40) + " more");
                }
            }
            System.out.println(tag + " logs: " + variantReport);
        }
        if (!allPassed) {
            System.exit(1);
        }
    }

    private static Result boot(String tag, List<String> command, Path gameDir, Path consoleLog, int timeout,
                               int stopTimeout, List<Pattern> ignores) throws Exception {
        System.out.println(tag + " launching: " + String.join(" ", command));
        ProcessBuilder pb = new ProcessBuilder(command).directory(gameDir.toFile()).redirectErrorStream(true);
        pb.environment().put("TERM", "dumb");
        long start = System.nanoTime();
        Process process = pb.start();
        synchronized (LIVE) {
            LIVE.add(process);
        }
        List<String> problems = new ArrayList<>();
        CountDownLatch done = new CountDownLatch(1);
        AtomicBoolean sawDone = new AtomicBoolean();
        List<String> lines = new ArrayList<>();

        Thread pump = Thread.ofPlatform().daemon().start(() -> {
            try (var reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
                 var log = new PrintWriter(Files.newBufferedWriter(consoleLog, StandardCharsets.UTF_8))) {
                String raw;
                while ((raw = reader.readLine()) != null) {
                    String line = ANSI.matcher(raw).replaceAll("");
                    System.out.println(line);
                    log.println(line);
                    synchronized (lines) {
                        lines.add(line);
                    }
                    if (!sawDone.get() && DONE.matcher(line).find()) {
                        sawDone.set(true);
                        done.countDown();
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            } finally {
                done.countDown();
            }
        });

        boolean finishedEarly = false;
        if (!done.await(timeout, TimeUnit.SECONDS)) {
            problems.add("no 'Done (' line within " + timeout + "s; killed the server");
            kill(process);
        } else if (!sawDone.get()) {
            finishedEarly = true;
            process.waitFor(10, TimeUnit.SECONDS);
            problems.add("server exited before 'Done (' (exit code " + (process.isAlive() ? "?" : process.exitValue()) + ")");
        } else {
            System.out.printf("%s saw 'Done' after %.1fs, sending 'stop'%n", tag, (System.nanoTime() - start) / 1e9);
            try {
                OutputStream stdin = process.getOutputStream();
                stdin.write("stop\n".getBytes(StandardCharsets.UTF_8));
                stdin.flush();
            } catch (IOException e) {
                problems.add("could not send 'stop': " + e);
            }
            if (!process.waitFor(stopTimeout, TimeUnit.SECONDS)) {
                problems.add("server did not exit within " + stopTimeout + "s of 'stop'; killed it");
                kill(process);
            } else if (process.exitValue() != 0) {
                problems.add("server exited with code " + process.exitValue() + " after 'stop'");
            }
        }
        if (process.isAlive()) {
            kill(process);
        }
        pump.join(TimeUnit.SECONDS.toMillis(10));
        synchronized (LIVE) {
            LIVE.remove(process);
        }

        List<String> snapshot;
        synchronized (lines) {
            snapshot = List.copyOf(lines);
        }
        problems.addAll(scanLog(snapshot, ignores));
        Path crashes = gameDir.resolve("crash-reports");
        if (Files.isDirectory(crashes)) {
            try (Stream<Path> s = Files.list(crashes)) {
                s.forEach(p -> problems.add("crash report written: " + p.getFileName()));
            }
        }
        if (finishedEarly && problems.size() == 1) {
            problems.add("(no error line captured; see " + consoleLog + ")");
        }
        return new Result(problems.isEmpty(), problems);
    }

    /** Proves a config toggle took effect: --expect lines must appear in latest.log, --reject lines must not. */
    private static Result checkMarkers(Variant variant, Path latestLog, Result result) throws IOException {
        if (variant.expect().isEmpty() && variant.reject().isEmpty()) {
            return result;
        }
        List<String> problems = new ArrayList<>(result.problems());
        List<String> log = Files.exists(latestLog) ? Files.readAllLines(latestLog) : List.of();
        for (Pattern p : variant.expect()) {
            if (log.stream().noneMatch(l -> p.matcher(l).find())) {
                problems.add("expected a log line matching /" + p + "/ (toggle did not take effect?)");
            }
        }
        for (Pattern p : variant.reject()) {
            log.stream().filter(l -> p.matcher(l).find()).findFirst()
                    .ifPresent(l -> problems.add("log line should not appear for this variant: " + l.strip()));
        }
        return new Result(problems.isEmpty(), problems);
    }

    /** Flags ERROR/FATAL log lines and anything that looks like an exception, minus ignored lines. */
    static List<String> scanLog(List<String> lines, List<Pattern> ignores) {
        List<String> problems = new ArrayList<>();
        boolean previousIgnored = false;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            boolean errorLevel = ERROR_LEVEL.matcher(line).find();
            boolean frame = STACK_FRAME.matcher(line).matches();
            boolean exceptionLine = CAUSED_BY.matcher(line).find() || THROWABLE_HEADLINE.matcher(line).matches();
            if (!errorLevel && !frame && !exceptionLine) {
                previousIgnored = false;
                continue;
            }
            boolean ignored = ignores.stream().anyMatch(p -> p.matcher(line).find());
            // Stack frames belong to the line above: inherit its ignore status.
            if ((frame || line.startsWith("Caused by: ")) && previousIgnored) {
                ignored = true;
            }
            previousIgnored = ignored;
            if (ignored || frame) {
                // Report the headline, not each frame (frames are visible in the log file).
                if (frame && !ignored && (i == 0 || !STACK_FRAME.matcher(lines.get(i - 1)).matches())
                        && !isReported(lines.get(Math.max(0, i - 1)))) {
                    problems.add("exception at log line " + (i + 1) + ": " + lines.get(Math.max(0, i - 1)).strip());
                }
                continue;
            }
            problems.add((errorLevel ? "error line " : "exception line ") + (i + 1) + ": " + line.strip());
        }
        return problems;
    }

    private static boolean isReported(String line) {
        return ERROR_LEVEL.matcher(line).find() || CAUSED_BY.matcher(line).find()
                || THROWABLE_HEADLINE.matcher(line).matches();
    }

    // ---- released-jar install ----

    private static Path ensureInstalledServer(String tag, Path cacheDir, String version) throws Exception {
        Path base = cacheDir.resolve("neoforge-" + version);
        Path server = base.resolve("server");
        Path marker = server.resolve(".lab-installed");
        if (Files.exists(marker)) {
            System.out.println(tag + " using cached NeoForge " + version + " server: " + server);
            return server;
        }
        Files.createDirectories(base);
        // https://docs.neoforged.net/user/docs/server/ — installer pattern on the official NeoForged maven.
        String url = "https://maven.neoforged.net/releases/net/neoforged/neoforge/" + version
                + "/neoforge-" + version + "-installer.jar";
        Path installer = base.resolve("neoforge-" + version + "-installer.jar");
        if (!Files.exists(installer)) {
            System.out.println(tag + " downloading " + url);
            HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                    .connectTimeout(Duration.ofSeconds(30)).build();
            Path partial = base.resolve(installer.getFileName() + ".part");
            HttpResponse<Path> response = http.send(HttpRequest.newBuilder(URI.create(url)).build(),
                    HttpResponse.BodyHandlers.ofFile(partial));
            if (response.statusCode() != 200) {
                throw new IllegalStateException("download failed: HTTP " + response.statusCode() + " for " + url);
            }
            HttpResponse<String> sha = http.send(HttpRequest.newBuilder(URI.create(url + ".sha1")).build(),
                    HttpResponse.BodyHandlers.ofString());
            if (sha.statusCode() == 200) {
                String expected = sha.body().strip().split("\\s+")[0];
                String actual = HexFormat.of().formatHex(
                        MessageDigest.getInstance("SHA-1").digest(Files.readAllBytes(partial)));
                if (!expected.equalsIgnoreCase(actual)) {
                    throw new IllegalStateException("installer SHA-1 mismatch: expected " + expected + ", got " + actual);
                }
                System.out.println(tag + " installer SHA-1 verified: " + actual);
            } else {
                System.out.println(tag + " no .sha1 published (HTTP " + sha.statusCode() + "); skipping hash check");
            }
            Files.move(partial, installer, StandardCopyOption.REPLACE_EXISTING);
        }
        deleteTree(server);
        Files.createDirectories(server);
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        List<String> cmd = List.of(java, "-jar", installer.toString(), "--install-server", server.toString());
        System.out.println(tag + " installing: " + String.join(" ", cmd));
        Process p = new ProcessBuilder(cmd).directory(base.toFile()).redirectErrorStream(true)
                .redirectOutput(base.resolve("installer-output.log").toFile()).start();
        synchronized (LIVE) {
            LIVE.add(p);
        }
        boolean finished = p.waitFor(15, TimeUnit.MINUTES);
        if (!finished) {
            kill(p);
            throw new IllegalStateException("installer timed out; see " + base.resolve("installer-output.log"));
        }
        if (p.exitValue() != 0) {
            throw new IllegalStateException("installer exited " + p.exitValue() + "; see " + base.resolve("installer-output.log"));
        }
        Path args = server.resolve("libraries/net/neoforged/neoforge/" + version + "/unix_args.txt");
        if (!Files.exists(args)) {
            throw new IllegalStateException("installer did not produce " + args);
        }
        Files.writeString(marker, version + "\n");
        System.out.println(tag + " installed NeoForge " + version + " server into " + server);
        return server;
    }

    /** A fresh production-shaped game dir: shared libraries, launcher files, and only our jar in mods/. */
    private static void stageReleasedServer(Path installed, Path gameDir, Path modJar) throws IOException {
        Path libs = gameDir.resolve("libraries");
        try {
            Files.createSymbolicLink(libs, installed.resolve("libraries"));
        } catch (UnsupportedOperationException | IOException e) {
            copyIfExists(installed.resolve("libraries"), libs);
        }
        try (Stream<Path> s = Files.list(installed)) {
            for (Path p : s.toList()) {
                if (Files.isRegularFile(p) && !p.getFileName().toString().startsWith(".lab")) {
                    Files.copy(p, gameDir.resolve(p.getFileName()));
                }
            }
        }
        Path mods = Files.createDirectories(gameDir.resolve("mods"));
        if (!Files.isRegularFile(modJar)) {
            throw new IllegalStateException("mod jar not found: " + modJar);
        }
        Files.copy(modJar, mods.resolve(modJar.getFileName()));
    }

    // ---- helpers ----

    private static List<Pattern> readIgnores(String file) throws IOException {
        List<Pattern> out = new ArrayList<>();
        if (file == null || !Files.exists(Path.of(file))) {
            return out;
        }
        for (String raw : Files.readAllLines(Path.of(file))) {
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            int hash = line.lastIndexOf("  #");
            if (hash < 0) {
                throw new IllegalArgumentException(file + ": ignore entries need a reason after '  #': " + line);
            }
            out.add(Pattern.compile(line.substring(0, hash).strip()));
        }
        return out;
    }

    private static void kill(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
        try {
            process.waitFor(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void killAll() {
        synchronized (LIVE) {
            for (Process p : LIVE) {
                if (p.isAlive()) {
                    System.err.println("[lab] killing leftover process " + p.pid());
                    kill(p);
                }
            }
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static void copyIfExists(Path from, Path to) throws IOException {
        if (!Files.exists(from)) return;
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(to.resolve(from.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.copy(file, to.resolve(from.relativize(file).toString()), StandardCopyOption.REPLACE_EXISTING);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** Deletes a tree without following symlinks (the shared libraries link stays untouched). */
    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root, LinkOption.NOFOLLOW_LINKS)) return;
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                Files.delete(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase().contains("win");
    }

    private static String require(Map<String, String> opts, String key) {
        String v = opts.get(key);
        if (v == null) {
            System.err.println("missing " + key);
            usage();
        }
        return v;
    }

    private static void usage() {
        System.err.println("usage: ServerSmoke dev|released --game-dir D --report-dir R [...]; see class javadoc");
        System.exit(2);
    }

    private ServerSmoke() {}
}
