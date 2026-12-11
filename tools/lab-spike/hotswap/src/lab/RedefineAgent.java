package lab;

import java.io.FileWriter;
import java.io.PrintWriter;
import java.lang.instrument.ClassDefinition;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Java agent loaded at runtime. Args: "fqcn|/path/to/New.class|/path/to/result.txt".
 * Redefines the class with the given bytes, then probes it (static fields and
 * MaterialGrade.fromPurity(1.0f) if present) and writes everything to the result file.
 */
public final class RedefineAgent {
    public static void agentmain(String args, Instrumentation inst) throws Exception {
        String[] a = args.split("\\|");
        try (PrintWriter out = new PrintWriter(new FileWriter(a[2], true))) {
            Class<?> target = null;
            for (Class<?> c : inst.getAllLoadedClasses()) {
                if (c.getName().equals(a[0])) { target = c; break; }
            }
            if (target == null) {
                // Load it through the mod's class loader if it isn't loaded yet.
                for (Class<?> c : inst.getAllLoadedClasses()) {
                    if (c.getName().equals("me.swpie.impat.ImperfectMaterials")) {
                        target = Class.forName(a[0], true, c.getClassLoader());
                        out.println("loaded target via mod class loader " + c.getClassLoader());
                        break;
                    }
                }
            }
            if (target == null) { out.println("FAIL target class not found: " + a[0]); return; }
            out.println("java.vm.version=" + System.getProperty("java.vm.version")
                + " vendor=" + System.getProperty("java.vm.vendor"));
            out.println("canRedefine=" + inst.isRedefineClassesSupported()
                + " modifiable=" + inst.isModifiableClass(target));
            probe(out, "before", target);
            byte[] bytes = Files.readAllBytes(Path.of(a[1]));
            long t0 = System.nanoTime();
            try {
                inst.redefineClasses(new ClassDefinition(target, bytes));
                out.printf("OK redefineClasses took %.1f ms%n", (System.nanoTime() - t0) / 1e6);
            } catch (Throwable t) {
                out.printf("FAIL after %.1f ms: %s%n", (System.nanoTime() - t0) / 1e6, t);
            }
            // Re-resolve: with enhanced redefinition the Class object stays the same.
            probe(out, "after", target);
        }
    }

    private static void probe(PrintWriter out, String when, Class<?> c) {
        StringBuilder sb = new StringBuilder(when + ": fields=[");
        for (Field f : c.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) && !f.isEnumConstant() && !f.isSynthetic()) {
                try { f.setAccessible(true); sb.append(f.getName()).append('=').append(f.get(null)).append(' '); }
                catch (Throwable t) { sb.append(f.getName()).append("=<").append(t).append("> "); }
            }
        }
        sb.append("]");
        try {
            Method m = c.getMethod("fromPurity", float.class);
            sb.append(" fromPurity(1.0)=").append(m.invoke(null, 1.0f));
        } catch (Throwable t) { sb.append(" fromPurity: ").append(t); }
        for (Method m : c.getDeclaredMethods()) {
            if (m.getName().equals("labProbe")) {
                try { m.setAccessible(true); sb.append(" labProbe()=").append(m.invoke(null)); }
                catch (Throwable t) { sb.append(" labProbe: ").append(t); }
            }
        }
        out.println(sb);
    }
}
