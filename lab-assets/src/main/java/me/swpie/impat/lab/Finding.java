package me.swpie.impat.lab;

/**
 * One problem found by a check.
 *
 * @param check   check id, e.g. {@code uv-density}; matches the first word of an allow-list line
 * @param subject what the allow-list matches, e.g. {@code impmat:block/bloomery_inventory}
 * @param detail  human-readable explanation (file, element, expected and actual values)
 */
public record Finding(String check, String subject, String detail) {
    public String key() {
        return check + " " + subject;
    }

    @Override
    public String toString() {
        return "[" + check + "] " + subject + ": " + detail;
    }
}
