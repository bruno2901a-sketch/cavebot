package com.rotabot.core;

/** Um quadro do minimapa pré-processado. */
final class FrameData {
    final int[] px; final int w, h; final double[] gray; final boolean[] occl;
    int crossX = -1, crossY = -1;

    FrameData(int[] px, int w, int h, CoreConfig cfg) {
        this.px = px; this.w = w; this.h = h;
        gray = new double[w * h]; occl = new boolean[w * h];
        for (int i = 0; i < px.length; i++) {
            double g = Pix.gray(px[i]);
            gray[i] = Pix.laranjaRota(px[i]) ? g * cfg.FATOR_LARANJA_ROTA : g;
        }
    }

    /** Marca como oclusão os braços da cruz (jogador), para não pontuar pixels que não são do mapa. */
    void setCross(int x, int y, double escala) {
        crossX = x; crossY = y;
        int arm = Math.max(3, (int) (9 * escala)) + 2;
        for (int d = -arm; d <= arm; d++) for (int t = -2; t <= 2; t++) {
            mark(x + d, y + t); mark(x + t, y + d);
        }
    }
    private void mark(int x, int y) { if (x >= 0 && y >= 0 && x < w && y < h) occl[y * w + x] = true; }
}
