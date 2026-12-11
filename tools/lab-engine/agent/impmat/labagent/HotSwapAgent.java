package impmat.labagent;

import java.lang.instrument.ClassDefinition;
import java.lang.instrument.Instrumentation;
import java.util.ArrayList;
import java.util.Map;

/** Installed at startup so clients can redefine classes without attaching to arbitrary JVMs. */
public final class HotSwapAgent {
    private static Instrumentation instrumentation;

    private HotSwapAgent() {
    }

    public static void premain(String args, Instrumentation instrument) {
        instrumentation = instrument;
        long owner = Long.getLong("lab.engine.poolPid", 0);
        if (owner != 0) {
            // Pooled JVMs must exit if their supervisor disappears, even while booting.
            var supervisor = ProcessHandle.current().parent().filter(parent -> parent.pid() == owner);
            if (supervisor.isPresent()) {
                supervisor.get().onExit().thenRun(() -> System.exit(0));
            } else {
                System.exit(0);
            }
        }
    }

    public static void redefine(ClassLoader modLoader, Map<String, byte[]> replacements)
            throws ClassNotFoundException, java.lang.instrument.UnmodifiableClassException {
        var definitions = new ArrayList<ClassDefinition>();
        for (var loaded : instrumentation.getAllLoadedClasses()) {
            if (loaded.getClassLoader() != modLoader) continue;
            var bytes = replacements.get(loaded.getName());
            if (bytes != null) {
                definitions.add(new ClassDefinition(loaded, bytes));
            }
        }
        if (definitions.size() != replacements.size()) {
            var missing = new java.util.LinkedHashSet<>(replacements.keySet());
            for (var definition : definitions) {
                missing.remove(definition.getDefinitionClass().getName());
            }
            throw new ClassNotFoundException("Classes not loaded in the mod: " + missing
                    + ". Restart if the edit adds classes or changes registrations.");
        }
        instrumentation.redefineClasses(definitions.toArray(ClassDefinition[]::new));
    }
}
