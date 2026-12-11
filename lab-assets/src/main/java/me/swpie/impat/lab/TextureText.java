package me.swpie.impat.lab;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * "Texture as text": prints a PNG's size, a palette key, a character grid and colour statistics, so an agent can
 * read a texture without an image viewer. Self-contained (JDK only), so it also runs as a single source file:
 *
 * <pre>
 *   java lab-assets/src/main/java/me/swpie/impat/lab/TextureText.java &lt;texture&gt; [--compare &lt;texture&gt;]
 *   ./gradlew :lab-assets:texture -Pfile=&lt;texture&gt; [-Pcompare=&lt;texture&gt;]
 * </pre>
 *
 * A texture is one of:
 * <ul>
 *   <li>a PNG path, relative to the working directory (the repository root under Gradle);</li>
 *   <li>{@code <jar>!/<entry>}, e.g. {@code build/moddev/artifacts/minecraft-patched-26.3.0.103.jar!/assets/minecraft/textures/block/copper_block.png};</li>
 *   <li>a texture id, {@code impmat:block/tin_ore} (mod resources) or {@code minecraft:item/copper_ingot} (vanilla jar).</li>
 * </ul>
 * The vanilla jar is {@code -Dimpmat.vanillaJar}, {@code $IMPMAT_VANILLA_JAR}, or
 * {@code <root>/build/moddev/artifacts/minecraft-patched-*.jar} (written by ModDevGradle during the root build).
 * List vanilla textures with {@code unzip -l <jar> 'assets/minecraft/textures/block/*'}.
 *
 * <p>Colour model: OKLCH (Ottosson's OKLab in polar form). L is perceptual lightness 0..100, C chroma (0 = grey,
 * ~0.3 = most saturated sRGB), H hue in degrees (red ~29, orange ~55, yellow ~110, green ~142, cyan ~195,
 * blue ~264, magenta ~328). Statistics cover pixels with alpha > 0, weighted by alpha; hue statistics use only
 * pixels with C >= 0.02 and are weighted by chroma.
 */
public final class TextureText {
    private static final String KEYS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final double ACHROMATIC = 0.02;

    public static void main(String[] args) throws IOException {
        String file = null, compare = null;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--compare") && i + 1 < args.length) compare = args[++i];
            else if (args[i].equals("--help") || args[i].equals("-h")) { usage(); return; }
            else if (file == null) file = args[i];
        }
        if (file == null || file.isBlank()) {
            usage();
            System.exit(2);
        }
        Texture a = Texture.load(file);
        if (compare == null) {
            System.out.print(describe(a));
        } else {
            System.out.print(compare(a, Texture.load(compare)));
        }
    }

    private static void usage() {
        System.err.println("""
                usage: TextureText <texture> [--compare <texture>]
                  texture: path/to.png | some.jar!/assets/ns/textures/x.png | impmat:block/tin_ore | minecraft:block/copper_ore
                  Gradle:  ./gradlew :lab-assets:texture -Pfile=<texture> [-Pcompare=<texture>]""");
    }

    // ---- Loading --------------------------------------------------------------------------------------------

    /** A decoded texture. {@code mcmeta} is the raw .mcmeta text or null. */
    public record Texture(String name, BufferedImage image, String mcmeta) {
        public static Texture load(String spec) throws IOException {
            int bang = spec.indexOf("!/");
            if (bang > 0) {
                return fromJar(Path.of(spec.substring(0, bang)), spec.substring(bang + 2), spec);
            }
            Path p = Path.of(spec);
            if (Files.isRegularFile(p)) {
                return fromFile(p, spec);
            }
            int colon = spec.indexOf(':');
            if (colon > 0 && !spec.contains("\\") && !spec.endsWith(".png")) {
                String ns = spec.substring(0, colon), path = spec.substring(colon + 1);
                String rel = "assets/" + ns + "/textures/" + path + ".png";
                Path root = root();
                for (String dir : List.of("src/main/resources", "src/generated/resources")) {
                    Path f = root.resolve(dir).resolve(rel);
                    if (Files.isRegularFile(f)) return fromFile(f, spec);
                }
                Path jar = vanillaJar(root);
                if (jar != null) return fromJar(jar, rel, spec);
                throw new IOException("no mod texture " + rel + " and no vanilla jar found (set -Dimpmat.vanillaJar)");
            }
            throw new IOException("no such file: " + p.toAbsolutePath());
        }

        private static Texture fromFile(Path p, String name) throws IOException {
            BufferedImage img = ImageIO.read(p.toFile());
            if (img == null) throw new IOException("not a decodable image: " + p);
            Path meta = Path.of(p + ".mcmeta");
            return new Texture(name, img, Files.isRegularFile(meta) ? Files.readString(meta) : null);
        }

        private static Texture fromJar(Path jar, String entry, String name) throws IOException {
            try (ZipFile zip = new ZipFile(jar.toFile())) {
                ZipEntry e = zip.getEntry(entry);
                if (e == null) throw new IOException(jar.getFileName() + " has no entry " + entry);
                BufferedImage img;
                try (InputStream in = zip.getInputStream(e)) {
                    img = ImageIO.read(new ByteArrayInputStream(in.readAllBytes()));
                }
                if (img == null) throw new IOException("not a decodable image: " + entry);
                ZipEntry m = zip.getEntry(entry + ".mcmeta");
                String meta = null;
                if (m != null) {
                    try (InputStream in = zip.getInputStream(m)) {
                        meta = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    }
                }
                return new Texture(name, img, meta);
            }
        }
    }

    static Path root() {
        String prop = System.getProperty("impmat.root", System.getenv("IMPMAT_ROOT"));
        if (prop != null && !prop.isBlank()) return Path.of(prop);
        for (Path d = Path.of("").toAbsolutePath(); d != null; d = d.getParent()) {
            if (Files.isDirectory(d.resolve("src/main/resources/assets"))) return d;
        }
        return Path.of("").toAbsolutePath();
    }

    static Path vanillaJar(Path root) throws IOException {
        String prop = System.getProperty("impmat.vanillaJar", System.getenv("IMPMAT_VANILLA_JAR"));
        if (prop != null && !prop.isBlank()) return Path.of(prop);
        Path dir = root.resolve("build/moddev/artifacts");
        if (!Files.isDirectory(dir)) return null;
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.getFileName().toString().matches("minecraft-patched-.*\\.jar")
                            && !p.getFileName().toString().endsWith("-sources.jar"))
                    .sorted().findFirst().orElse(null);
        }
    }

    // ---- Colour -----------------------------------------------------------------------------------------------

    /** OKLCH of an sRGB colour: {L 0..100, C, H degrees}. */
    public static double[] oklch(int rgb) {
        double r = lin(((rgb >> 16) & 0xFF) / 255.0), g = lin(((rgb >> 8) & 0xFF) / 255.0), b = lin((rgb & 0xFF) / 255.0);
        double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
        double m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
        double s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
        double L = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s;
        double A = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s;
        double B = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s;
        double h = Math.toDegrees(Math.atan2(B, A));
        return new double[]{L * 100, Math.hypot(A, B), h < 0 ? h + 360 : h};
    }

    private static double lin(double c) {
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    static String hueName(double h) {
        String[] names = {"red", "orange", "yellow", "green", "cyan", "blue", "purple", "magenta", "red"};
        double[] anchors = {29, 55, 110, 142, 195, 264, 300, 328, 389};
        int best = 0;
        for (int i = 1; i < anchors.length; i++) {
            if (Math.abs(h - anchors[i]) < Math.abs(h - anchors[best])) best = i;
        }
        return names[best];
    }

    // ---- Palette and grid ---------------------------------------------------------------------------------------

    record Swatch(int argb, int count, double[] lch, int members) {}

    record Analysis(Texture tex, List<Swatch> palette, Map<Integer, Character> keyOf, int uniqueColours,
                    int transparent, int translucent, int opaque, Stats stats) {}

    record Stats(double meanL, double sdL, double minL, double maxL, double meanC, double hue, double hueStrength,
                 double achromaticShare, double[] lightnessHist, double[] hueHist) {}

    static Analysis analyse(Texture t) {
        BufferedImage img = t.image();
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        int transparent = 0, translucent = 0, opaque = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                int a = argb >>> 24;
                if (a == 0) { transparent++; continue; }
                if (a == 255) opaque++; else translucent++;
                counts.merge(argb, 1, Integer::sum);
            }
        }
        int unique = counts.size();
        // Merge nearest colours (OKLab distance) until the palette fits the key characters.
        List<int[]> groups = new ArrayList<>(); // {representative argb, count, members}
        counts.forEach((c, n) -> groups.add(new int[]{c, n, 1}));
        Map<Integer, Integer> mergedInto = new HashMap<>();
        while (groups.size() > KEYS.length()) {
            int bi = 0, bj = 1;
            double best = Double.MAX_VALUE;
            for (int i = 0; i < groups.size(); i++) {
                for (int j = i + 1; j < groups.size(); j++) {
                    double d = dist(groups.get(i)[0], groups.get(j)[0]);
                    if (d < best) { best = d; bi = i; bj = j; }
                }
            }
            int[] keep = groups.get(bi)[1] >= groups.get(bj)[1] ? groups.get(bi) : groups.get(bj);
            int[] drop = keep == groups.get(bi) ? groups.get(bj) : groups.get(bi);
            mergedInto.put(drop[0], keep[0]);
            keep[1] += drop[1];
            keep[2] += drop[2];
            groups.remove(drop);
        }
        List<Swatch> palette = new ArrayList<>();
        for (int[] g : groups) palette.add(new Swatch(g[0], g[1], oklch(g[0]), g[2]));
        palette.sort(Comparator.comparingDouble((Swatch s) -> s.lch()[0]).thenComparingInt(s -> s.argb() >>> 24));
        Map<Integer, Character> keyOf = new HashMap<>();
        for (int i = 0; i < palette.size(); i++) keyOf.put(palette.get(i).argb(), KEYS.charAt(i));
        for (Integer c : counts.keySet()) {
            int rep = c;
            while (mergedInto.containsKey(rep)) rep = mergedInto.get(rep);
            keyOf.put(c, keyOf.get(rep));
        }
        return new Analysis(t, palette, keyOf, unique, transparent, translucent, opaque, stats(img));
    }

    private static double dist(int a, int b) {
        double[] p = oklab(a), q = oklab(b);
        double da = ((a >>> 24) - (b >>> 24)) / 255.0;
        return Math.sqrt(sq(p[0] - q[0]) + sq(p[1] - q[1]) + sq(p[2] - q[2]) + sq(da));
    }

    private static double[] oklab(int argb) {
        double[] lch = oklch(argb);
        double h = Math.toRadians(lch[2]);
        return new double[]{lch[0] / 100, lch[1] * Math.cos(h), lch[1] * Math.sin(h)};
    }

    private static double sq(double d) {
        return d * d;
    }

    static Stats stats(BufferedImage img) {
        double wSum = 0, lSum = 0, l2Sum = 0, cSum = 0, minL = Double.MAX_VALUE, maxL = -1;
        double hx = 0, hy = 0, chromaW = 0, achro = 0;
        double[] lHist = new double[10], hHist = new double[12];
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                double a = (argb >>> 24) / 255.0;
                if (a == 0) continue;
                double[] lch = oklch(argb);
                wSum += a;
                lSum += a * lch[0];
                l2Sum += a * lch[0] * lch[0];
                cSum += a * lch[1];
                minL = Math.min(minL, lch[0]);
                maxL = Math.max(maxL, lch[0]);
                lHist[Math.min(9, (int) (lch[0] / 10))] += a;
                if (lch[1] < ACHROMATIC) { achro += a; continue; }
                double w = a * lch[1];
                hx += w * Math.cos(Math.toRadians(lch[2]));
                hy += w * Math.sin(Math.toRadians(lch[2]));
                chromaW += w;
                hHist[(int) (lch[2] / 30) % 12] += w;
            }
        }
        if (wSum == 0) return new Stats(0, 0, 0, 0, 0, Double.NaN, 0, 0, lHist, hHist);
        double mean = lSum / wSum;
        double hue = chromaW == 0 ? Double.NaN : (Math.toDegrees(Math.atan2(hy, hx)) + 360) % 360;
        for (int i = 0; i < 10; i++) lHist[i] /= wSum;
        for (int i = 0; i < 12; i++) hHist[i] = chromaW == 0 ? 0 : hHist[i] / chromaW;
        return new Stats(mean, Math.sqrt(Math.max(0, l2Sum / wSum - mean * mean)), minL, maxL, cSum / wSum, hue,
                chromaW == 0 ? 0 : Math.hypot(hx, hy) / chromaW, achro / wSum, lHist, hHist);
    }

    // ---- Output -------------------------------------------------------------------------------------------------

    public static String describe(Texture t) {
        Analysis a = analyse(t);
        StringBuilder sb = new StringBuilder();
        header(sb, a);
        palette(sb, a);
        sb.append("Grid (one character per pixel; '.' = fully transparent):\n");
        for (String line : grid(a)) sb.append(line).append('\n');
        statsBlock(sb, a.stats());
        return sb.toString();
    }

    public static String compare(Texture left, Texture right) {
        Analysis a = analyse(left), b = analyse(right);
        StringBuilder sb = new StringBuilder();
        sb.append("A: ");
        header(sb, a);
        sb.append("B: ");
        header(sb, b);
        sb.append("\nA ");
        palette(sb, a);
        sb.append("B ");
        palette(sb, b);
        sb.append("Grids (A | B):\n");
        List<String> ga = grid(a), gb = grid(b);
        int width = ga.stream().mapToInt(String::length).max().orElse(0);
        for (int i = 0; i < Math.max(ga.size(), gb.size()); i++) {
            String l = i < ga.size() ? ga.get(i) : "";
            String r = i < gb.size() ? gb.get(i) : "";
            sb.append(String.format("%-" + width + "s   |   %s%n", l, r));
        }
        sb.append("\nA ");
        statsBlock(sb, a.stats());
        sb.append("B ");
        statsBlock(sb, b.stats());
        Stats sa = a.stats(), sbb = b.stats();
        sb.append("Difference (B - A):\n");
        sb.append(String.format(Locale.ROOT, "  mean lightness: %+.1f  (A %.1f, B %.1f)%n", sbb.meanL() - sa.meanL(), sa.meanL(), sbb.meanL()));
        sb.append(String.format(Locale.ROOT, "  lightness spread (sd): %+.1f%n", sbb.sdL() - sa.sdL()));
        sb.append(String.format(Locale.ROOT, "  mean chroma: %+.3f%n", sbb.meanC() - sa.meanC()));
        if (Double.isNaN(sa.hue()) || Double.isNaN(sbb.hue())) {
            sb.append("  mean hue: n/a (one texture is achromatic)\n");
        } else {
            double d = ((sbb.hue() - sa.hue() + 540) % 360) - 180;
            sb.append(String.format(Locale.ROOT, "  mean hue: %+.0f deg  (A %.0f %s, B %.0f %s)%n", d,
                    sa.hue(), hueName(sa.hue()), sbb.hue(), hueName(sbb.hue())));
        }
        sb.append(String.format(Locale.ROOT, "  achromatic share: %+.0f%%%n", 100 * (sbb.achromaticShare() - sa.achromaticShare())));
        return sb.toString();
    }

    private static void header(StringBuilder sb, Analysis a) {
        BufferedImage img = a.tex().image();
        int w = img.getWidth(), h = img.getHeight();
        sb.append("Texture: ").append(a.tex().name()).append('\n');
        sb.append("Size: ").append(w).append('x').append(h);
        if (h > w && h % w == 0) {
            sb.append(" (vertical strip of ").append(h / w).append(" frames; .mcmeta ")
                    .append(a.tex().mcmeta() == null ? "MISSING" : "present").append(')');
        } else if (a.tex().mcmeta() != null) {
            sb.append(" (.mcmeta present)");
        }
        sb.append('\n');
        sb.append(String.format("Pixels: %d opaque, %d translucent, %d transparent; %d unique colours%n",
                a.opaque(), a.translucent(), a.transparent(), a.uniqueColours()));
    }

    private static void palette(StringBuilder sb, Analysis a) {
        sb.append("Palette (darkest first; L = OKLCH lightness 0-100, C = chroma, H = hue):\n");
        sb.append(String.format("  %-3s  %-7s  %5s  %5s  %5s  %5s  %-7s  %5s%n", "key", "hex", "alpha", "L", "C", "H", "name", "count"));
        if (a.transparent() > 0) {
            sb.append(String.format("  %-3s  %-46s  %5d%n", ".", "(transparent)", a.transparent()));
        }
        for (int i = 0; i < a.palette().size(); i++) {
            Swatch s = a.palette().get(i);
            double[] lch = s.lch();
            String hue = lch[1] < ACHROMATIC ? String.format("%5s  %-7s", "-", "grey") : String.format(Locale.ROOT, "%5.0f  %-7s", lch[2], hueName(lch[2]));
            sb.append(String.format(Locale.ROOT, "  %-3c  #%06x  %5d  %5.1f  %.3f  %s  %5d%s%n",
                    KEYS.charAt(i), s.argb() & 0xFFFFFF, s.argb() >>> 24, lch[0], lch[1], hue, s.count(),
                    s.members() > 1 ? "  (" + s.members() + " similar colours merged)" : ""));
        }
    }

    private static List<String> grid(Analysis a) {
        BufferedImage img = a.tex().image();
        List<String> lines = new ArrayList<>();
        StringBuilder ruler = new StringBuilder("    ");
        for (int x = 0; x < img.getWidth(); x++) ruler.append(Integer.toHexString(x % 16));
        lines.add(ruler.toString());
        for (int y = 0; y < img.getHeight(); y++) {
            StringBuilder row = new StringBuilder(String.format("%3d ", y));
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                row.append((argb >>> 24) == 0 ? '.' : a.keyOf().get(argb));
            }
            lines.add(row.toString());
        }
        return lines;
    }

    private static void statsBlock(StringBuilder sb, Stats s) {
        sb.append("Statistics (non-transparent pixels, alpha-weighted):\n");
        sb.append(String.format(Locale.ROOT, "  lightness: mean %.1f, sd %.1f, min %.1f, max %.1f%n", s.meanL(), s.sdL(), s.minL(), s.maxL()));
        sb.append(String.format(Locale.ROOT, "  chroma: mean %.3f; achromatic (C < %.2f): %.0f%%%n", s.meanC(), ACHROMATIC, 100 * s.achromaticShare()));
        if (Double.isNaN(s.hue())) {
            sb.append("  hue: none (achromatic)\n");
        } else {
            sb.append(String.format(Locale.ROOT, "  hue: mean %.0f deg (%s), concentration %.2f (1 = single hue)%n",
                    s.hue(), hueName(s.hue()), s.hueStrength()));
        }
        sb.append("  lightness histogram (0-10 .. 90-100): ").append(bars(s.lightnessHist())).append('\n');
        if (!Double.isNaN(s.hue())) {
            sb.append("  hue histogram (30 deg bins from 0):    ").append(bars(s.hueHist())).append('\n');
        }
    }

    private static String bars(double[] shares) {
        StringBuilder sb = new StringBuilder();
        for (double d : shares) sb.append(String.format(Locale.ROOT, "%3.0f ", 100 * d));
        return sb.append("(%)").toString();
    }
}
