package me.swpie.impat.foundation.item;

import me.swpie.impat.foundation.utils.MaterialGrade;

public final class GradePurity {
    private GradePurity() {}

    public static PurityBand band(MaterialGrade g) {
        return switch (g) {
            case D -> new PurityBand(30, 49);
            case C -> new PurityBand(50, 69);
            case B -> new PurityBand(70, 84);
            case A -> new PurityBand(85, 94);
            case S -> new PurityBand(95, 99);
        };
    }
}
