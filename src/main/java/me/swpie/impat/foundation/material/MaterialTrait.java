package me.swpie.impat.foundation.material;

/**
 * First-class Materials Science traits rendered as custom pixel-art tooltip pills.
 * Each trait carries a clean 7x7 monochrome pixel mask rendered in its accent color.
 */
public enum MaterialTrait {
    DUCTILE("Ductile", 0xFFDFA483, 0xFF2D201B, new String[]{
            ".......",
            ".##....",
            "#..#..#",
            "....##.",
            ".##....",
            "#..#..#",
            "......."
    }),
    CONDUCTIVE("Conductive", 0xFFF2BE49, 0xFF2E2616, new String[]{
            "...##..",
            "..##...",
            ".#####.",
            "...##..",
            "..##...",
            ".##....",
            "......."
    }),
    LOW_MELTING("Low-Melting", 0xFFC8D4DE, 0xFF1F252B, new String[]{
            "...#...",
            "..###..",
            ".#####.",
            ".##.##.",
            "..###..",
            "...#...",
            "......."
    }),
    VOLATILE("Volatile", 0xFF94B4D8, 0xFF1C232E, new String[]{
            "..#..#.",
            ".#..#..",
            "..#..#.",
            ".#####.",
            "#######",
            ".#####.",
            "......."
    }),
    HARDENED("Hardened", 0xFFCF9A5E, 0xFF2B2219, new String[]{
            "...#...",
            "..###..",
            ".#####.",
            "#######",
            ".#####.",
            "..###..",
            "...#..."
    }),
    CORROSION_RESISTANT("Corrosion-Proof", 0xFFF2BE49, 0xFF2B2518, new String[]{
            ".#####.",
            "#######",
            "##.#.##",
            "##.#.##",
            ".#####.",
            "..###..",
            "...#..."
    }),
    ELASTIC("Elastic", 0xFF7FA8B8, 0xFF1B2428, new String[]{
            "..###..",
            ".##.##.",
            "##...##",
            "##...##",
            ".##.##.",
            "..###..",
            "......."
    }),
    INSULATING("Insulating", 0xFF98A6B8, 0xFF1E2228, new String[]{
            ".#####.",
            "#.....#",
            "#..#..#",
            "#.###.#",
            "#..#..#",
            "#.....#",
            ".#####."
    }),
    PIEZOELECTRIC("Piezoelectric", 0xFF7CE0F5, 0xFF172730, new String[]{
            "...#...",
            "..###..",
            ".##.##.",
            "##.#.##",
            ".##.##.",
            "..###..",
            "...#..."
    }),
    NON_NEWTONIAN("Shear-Thickening", 0xFF9ADCF2, 0xFF18242E, new String[]{
            ".......",
            "##...##",
            ".##.##.",
            "..###..",
            "#######",
            "#######",
            "......."
    }),
    DENSE("Dense", 0xFF8C97A8, 0xFF1D2026, new String[]{
            "..###..",
            ".#####.",
            "#######",
            "#######",
            "#######",
            ".#####.",
            "......."
    }),
    EUTECTIC("Low-Melt Alloy", 0xFFB8C8D4, 0xFF1E242B, new String[]{
            ".......",
            ".##.##.",
            "#######",
            ".#####.",
            "..###..",
            "...#...",
            "......."
    }),
    CORROSIVE("Corrosive", 0xFFF2BE49, 0xFF2E2614, new String[]{
            "...#...",
            "..###..",
            ".##.##.",
            ".#####.",
            "..###..",
            ".#.#.#.",
            "......."
    }),
    FLAMMABLE("Flammable", 0xFF7CE0F5, 0xFF162730, new String[]{
            "...#...",
            "..###..",
            ".##.##.",
            "###.###",
            ".#####.",
            "..###..",
            "......."
    }),
    SHAPE_MEMORY("Shape-Memory", 0xFF52DDD6, 0xFF13262A, new String[]{
            ".#####.",
            "#.....#",
            "#..###.",
            "#.#....",
            "#..###.",
            "#.....#",
            ".#####."
    }),
    SUPERCONDUCTING("Superconducting", 0xFF7CF7FF, 0xFF142436, new String[]{
            "..###..",
            ".#...#.",
            "#..#..#",
            "#.###.#",
            "#..#..#",
            ".#...#.",
            "..###.."
    }),
    METAMATERIAL("Metamaterial", 0xFFB66BFF, 0xFF221636, new String[]{
            "...#...",
            "..#.#..",
            ".#.#.#.",
            "###.###",
            ".#.#.#.",
            "..#.#..",
            "...#..."
    }),
    MAGNETIC("Magnetic", 0xFF58ACD9, 0xFF1A222E, new String[]{
            ".##.##.",
            "#.....#",
            "#.....#",
            "#.....#",
            "##...##",
            ".#####.",
            "......."
    });

    private final String label;
    private final int accentColor;
    private final int bgColor;
    private final String[] iconMask;

    MaterialTrait(String label, int accentColor, int bgColor, String[] iconMask) {
        this.label = label;
        this.accentColor = accentColor;
        this.bgColor = bgColor;
        this.iconMask = iconMask;
    }

    public String label() {
        return label;
    }

    public int accentColor() {
        return accentColor;
    }

    public int bgColor() {
        return bgColor;
    }

    public String[] iconMask() {
        return iconMask;
    }
}
