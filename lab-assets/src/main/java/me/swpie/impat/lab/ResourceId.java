package me.swpie.impat.lab;

/** A namespaced id such as {@code impmat:block/tin_ore}. A missing namespace means {@code minecraft}, as in game. */
public record ResourceId(String namespace, String path) implements Comparable<ResourceId> {
    public static ResourceId parse(String s) {
        int i = s.indexOf(':');
        return i < 0 ? new ResourceId("minecraft", s) : new ResourceId(s.substring(0, i), s.substring(i + 1));
    }

    public boolean isMod() {
        return LabContext.NAMESPACE.equals(namespace);
    }

    public boolean isVanilla() {
        return "minecraft".equals(namespace);
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }

    @Override
    public int compareTo(ResourceId o) {
        return toString().compareTo(o.toString());
    }
}
