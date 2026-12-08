package github.amvern.twodimensionalreloaded.client.config;

/**
 * Estilos de fundo. "near" e a cor multiplicada na primeira camada atras do jogador,
 * "far" a cor a partir de fadeDepth blocos de profundidade. Sem dependencias do Minecraft.
 */
public enum VisualStyle {
    //        near                  far                   fade  nevoa: inicio, fim
    LANDSCAPE(0.76f, 0.78f, 0.84f,  0.55f, 0.62f, 0.80f,  24,   2f, 56f),
    JUNGLE   (0.55f, 0.66f, 0.50f,  0.24f, 0.38f, 0.22f,  10,   4f, 40f),
    SWAMP    (0.72f, 0.74f, 0.68f,  0.55f, 0.60f, 0.55f,  16,   1f, 34f),
    OFF      (1f, 1f, 1f,           1f, 1f, 1f,           2,    0f, 0f);

    private final float[] near;
    private final float[] far;
    private final int fadeDepth;
    private final float fogStart;
    private final float fogEnd;

    VisualStyle(float nr, float ng, float nb, float fr, float fg, float fb, int fadeDepth, float fogStart, float fogEnd) {
        this.near = new float[] {nr, ng, nb};
        this.far = new float[] {fr, fg, fb};
        this.fadeDepth = fadeDepth;
        this.fogStart = fogStart;
        this.fogEnd = fogEnd;
    }

    public float fogStart() { return fogStart; }
    public float fogEnd() { return fogEnd; }

    /** Escurece uma cor ARGB conforme a profundidade (1 = primeira camada de fundo). */
    public int shade(int argb, int depth, float strength) {
        if (depth <= 0 || this == OFF) return argb;
        float t = Math.min(1f, (depth - 1) / (float) (fadeDepth - 1));
        int result = argb & 0xFF000000;
        for (int channel = 0; channel < 3; channel++) {
            int shift = 16 - channel * 8;
            float target = near[channel] + (far[channel] - near[channel]) * t;
            float factor = 1f + (target - 1f) * Math.max(0f, Math.min(1f, strength));
            result |= Math.round(((argb >> shift) & 0xFF) * factor) << shift;
        }
        return result;
    }
}
