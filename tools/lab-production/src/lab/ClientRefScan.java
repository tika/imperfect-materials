package lab;

import java.io.IOException;
import java.lang.classfile.Annotation;
import java.lang.classfile.AnnotationElement;
import java.lang.classfile.AnnotationValue;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.Utf8Entry;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.NewObjectInstruction;
import java.lang.classfile.instruction.TypeCheckInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodHandleDesc;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Static check: classes that can load on a dedicated server must not reference client-only classes.
 *
 * <p>Usage: {@code ClientRefScan <classesDir> <allowListFile>}
 *
 * <p>A class counts as client-only by design (and may reference anything) when it is
 * <ul>
 *   <li>annotated {@code @Mod(dist = Dist.CLIENT)},</li>
 *   <li>annotated {@code @EventBusSubscriber(value = Dist.CLIENT)},</li>
 *   <li>listed in the allow-list file, or</li>
 *   <li>a nested class whose nest host is one of the above.</li>
 * </ul>
 * Every other class is "server-loadable". A server-loadable class fails the check when it references a
 * class in a client-only package (see {@link #CLIENT_PREFIXES}) or one of the mod's own client-only classes.
 */
public final class ClientRefScan {
    /** Packages that do not exist (or must not be touched) on a dedicated server. Internal names. */
    static final List<String> CLIENT_PREFIXES = List.of(
            "net/minecraft/client/",
            "com/mojang/blaze3d/",
            "com/mojang/realmsclient/",
            "net/neoforged/neoforge/client/",
            "org/lwjgl/");

    private static final String MOD_DESC = "Lnet/neoforged/fml/common/Mod;";
    private static final String SUBSCRIBER_DESC = "Lnet/neoforged/fml/common/EventBusSubscriber;";
    private static final String DIST_DESC = "Lnet/neoforged/api/distmarker/Dist;";
    private static final Pattern DESCRIPTOR_REF = Pattern.compile("L([A-Za-z0-9_$/]+)[;<]");

    private record Violation(String fromClass, String where, String target) {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("usage: ClientRefScan <classesDir> <allowListFile>");
            System.exit(2);
        }
        Path classesDir = Path.of(args[0]);
        Map<String, String> allowList = readAllowList(Path.of(args[1]));

        Map<String, ClassModel> classes = new TreeMap<>();
        try (Stream<Path> files = Files.walk(classesDir)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".class")).toList()) {
                ClassModel model = ClassFile.of().parse(Files.readAllBytes(file));
                classes.put(model.thisClass().asInternalName(), model);
            }
        }
        if (classes.isEmpty()) {
            fail("no classes found under " + classesDir + " (did compileJava run?)");
        }

        // Work out which of the mod's classes are client-only by design.
        Map<String, String> clientOnly = new TreeMap<>();
        for (ClassModel model : classes.values()) {
            String name = model.thisClass().asInternalName();
            String reason = clientOnlyReason(model, allowList);
            if (reason != null) {
                clientOnly.put(name, reason);
            }
        }
        for (ClassModel model : classes.values()) {
            String name = model.thisClass().asInternalName();
            Optional<String> host = model.findAttribute(Attributes.nestHost())
                    .map(a -> a.nestHost().asInternalName());
            if (!clientOnly.containsKey(name) && host.isPresent() && clientOnly.containsKey(host.get())) {
                clientOnly.put(name, "nested in client-only " + dotted(host.get()));
            }
        }
        for (String allowed : allowList.keySet()) {
            if (!classes.containsKey(allowed)) {
                fail("allow-list entry " + dotted(allowed) + " does not match any compiled class; remove it");
            }
        }

        List<Violation> violations = new ArrayList<>();
        int scanned = 0;
        for (ClassModel model : classes.values()) {
            String name = model.thisClass().asInternalName();
            if (clientOnly.containsKey(name)) {
                continue;
            }
            scanned++;
            violations.addAll(scan(model, clientOnly.keySet()));
        }

        System.out.println("[labClientRefs] client-only by design (" + clientOnly.size() + "):");
        clientOnly.forEach((k, v) -> System.out.println("  - " + dotted(k) + "  [" + v + "]"));
        System.out.println("[labClientRefs] scanned " + scanned + " server-loadable classes");

        if (violations.isEmpty()) {
            System.out.println("[labClientRefs] PASS: no client-only references from server-loadable classes");
            return;
        }
        // Collapse duplicates but keep a stable order.
        Map<String, Set<String>> grouped = new LinkedHashMap<>();
        for (Violation v : violations) {
            grouped.computeIfAbsent(dotted(v.fromClass()) + " (" + v.where() + ")", k -> new TreeSet<>())
                    .add(dotted(v.target()));
        }
        System.err.println("[labClientRefs] FAIL: server-loadable classes reference client-only classes.");
        System.err.println("  A dedicated server will throw NoClassDefFoundError (or worse) when these load.");
        grouped.forEach((where, targets) -> targets.forEach(t -> System.err.println("  " + where + " -> " + t)));
        System.err.println("  Fix: move the code into a client-only class (@EventBusSubscriber(value = Dist.CLIENT),");
        System.err.println("  @Mod(dist = Dist.CLIENT)) or, if the class really is client-only, add it to the allow-list");
        System.err.println("  with a reason: " + args[1]);
        System.exit(1);
    }

    private static String clientOnlyReason(ClassModel model, Map<String, String> allowList) {
        String name = model.thisClass().asInternalName();
        if (allowList.containsKey(name)) {
            return "allow-list: " + allowList.get(name);
        }
        Optional<List<Annotation>> annotations = model.findAttribute(Attributes.runtimeVisibleAnnotations())
                .map(a -> a.annotations());
        if (annotations.isEmpty()) {
            return null;
        }
        for (Annotation annotation : annotations.get()) {
            String desc = annotation.className().stringValue();
            if (desc.equals(MOD_DESC) && distIsClientOnly(annotation, "dist")) {
                return "@Mod(dist = Dist.CLIENT)";
            }
            if (desc.equals(SUBSCRIBER_DESC) && distIsClientOnly(annotation, "value")) {
                return "@EventBusSubscriber(value = Dist.CLIENT)";
            }
        }
        return null;
    }

    /** True when the annotation's Dist[] element exists and contains only CLIENT. */
    private static boolean distIsClientOnly(Annotation annotation, String element) {
        for (AnnotationElement e : annotation.elements()) {
            if (!e.name().stringValue().equals(element)) {
                continue;
            }
            List<AnnotationValue> values = e.value() instanceof AnnotationValue.OfArray array
                    ? array.values() : List.of(e.value());
            boolean sawClient = false;
            for (AnnotationValue v : values) {
                if (!(v instanceof AnnotationValue.OfEnum en) || !en.className().stringValue().equals(DIST_DESC)) {
                    return false;
                }
                if (!en.constantName().stringValue().equals("CLIENT")) {
                    return false;
                }
                sawClient = true;
            }
            return sawClient;
        }
        return false; // element absent: defaults to both sides
    }

    private static List<Violation> scan(ClassModel model, Set<String> modClientOnly) {
        String self = model.thisClass().asInternalName();
        List<Violation> out = new ArrayList<>();

        model.superclass().ifPresent(s -> check(out, self, "extends", s.asInternalName(), modClientOnly));
        for (ClassEntry itf : model.interfaces()) {
            check(out, self, "implements", itf.asInternalName(), modClientOnly);
        }
        for (FieldModel field : model.fields()) {
            checkDescriptor(out, self, "field " + field.fieldName().stringValue(),
                    field.fieldType().stringValue(), modClientOnly);
        }
        for (MethodModel method : model.methods()) {
            String where = "method " + method.methodName().stringValue();
            checkDescriptor(out, self, where, method.methodType().stringValue(), modClientOnly);
            method.code().ifPresent(code -> {
                for (CodeElement element : code) {
                    switch (element) {
                        case InvokeInstruction i -> {
                            check(out, self, where, i.owner().asInternalName(), modClientOnly);
                            checkDescriptor(out, self, where, i.type().stringValue(), modClientOnly);
                        }
                        case FieldInstruction f -> {
                            check(out, self, where, f.owner().asInternalName(), modClientOnly);
                            checkDescriptor(out, self, where, f.type().stringValue(), modClientOnly);
                        }
                        case NewObjectInstruction n -> check(out, self, where, n.className().asInternalName(), modClientOnly);
                        case TypeCheckInstruction t -> check(out, self, where, t.type().asInternalName(), modClientOnly);
                        case ConstantInstruction c when c.constantValue() instanceof ClassDesc cd ->
                                checkDescriptor(out, self, where, cd.descriptorString(), modClientOnly);
                        case InvokeDynamicInstruction indy -> {
                            checkDescriptor(out, self, where, indy.typeSymbol().descriptorString(), modClientOnly);
                            for (var arg : indy.bootstrapArgs()) {
                                if (arg instanceof MethodHandleDesc mh) {
                                    checkDescriptor(out, self, where + " (lambda/method ref)",
                                            mh.invocationType().descriptorString(), modClientOnly);
                                    if (mh instanceof java.lang.constant.DirectMethodHandleDesc dmh) {
                                        checkDescriptor(out, self, where + " (lambda/method ref)",
                                                dmh.owner().descriptorString(), modClientOnly);
                                    }
                                }
                            }
                        }
                        default -> {}
                    }
                }
            });
        }
        // Safety net: anything else in the constant pool (signatures, annotations, local variable tables...).
        boolean foundAlready = !out.isEmpty();
        for (PoolEntry entry : model.constantPool()) {
            if (entry instanceof ClassEntry ce) {
                if (!foundAlready) check(out, self, "constant pool", ce.asInternalName(), modClientOnly);
            } else if (entry instanceof Utf8Entry utf && !foundAlready) {
                checkDescriptor(out, self, "constant pool", utf.stringValue(), modClientOnly);
            }
        }
        return out;
    }

    private static void checkDescriptor(List<Violation> out, String self, String where, String descriptor,
                                        Set<String> modClientOnly) {
        Matcher m = DESCRIPTOR_REF.matcher(descriptor);
        while (m.find()) {
            check(out, self, where, m.group(1), modClientOnly);
        }
    }

    private static void check(List<Violation> out, String self, String where, String target, Set<String> modClientOnly) {
        if (target.startsWith("[")) {
            checkDescriptor(out, self, where, target, modClientOnly);
            return;
        }
        if (isClientPackage(target) || modClientOnly.contains(target)) {
            out.add(new Violation(self, where, target));
        }
    }

    static boolean isClientPackage(String internalName) {
        for (String prefix : CLIENT_PREFIXES) {
            if (internalName.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** Lines: {@code fully.qualified.ClassName  # reason}. The reason is required. */
    private static Map<String, String> readAllowList(Path file) throws IOException {
        Map<String, String> out = new TreeMap<>();
        if (!Files.exists(file)) {
            return out;
        }
        int lineNo = 0;
        for (String raw : Files.readAllLines(file)) {
            lineNo++;
            String line = raw.strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int hash = line.indexOf('#');
            if (hash < 0 || line.substring(hash + 1).isBlank()) {
                fail(file + ":" + lineNo + ": allow-list entries need a reason after '#': " + line);
            }
            out.put(line.substring(0, hash).strip().replace('.', '/'), line.substring(hash + 1).strip());
        }
        return out;
    }

    private static String dotted(String internalName) {
        return internalName.replace('/', '.');
    }

    private static void fail(String message) {
        System.err.println("[labClientRefs] FAIL: " + message);
        System.exit(1);
    }

    private ClientRefScan() {}
}
