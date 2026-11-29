package com.rotabot.core;

/** Modelo de um pino (ícone 26x26 ARGB). Cinza com máscara circular + atenuação do laranja; cor com máscara circular menor. */
public final class PinModel {
    public final int id, w, h;
    final int[] gx, gy; final double[] gv; final int gN;       // pixels do NCC em cinza
    final int[] cx, cy; final int[] cr, cg, cb; final int cN;   // pixels do NCC em cor

    public PinModel(int id, int[] argb, int w, int h, CoreConfig cfg) {
        this.id = id; this.w = w; this.h = h;
        double cxm = (w - 1) / 2.0, cym = (h - 1) / 2.0;
        double rg = w * cfg.PINO_MASCARA_CINZA_FRAC / 2.0, rc = w * cfg.PINO_MASCARA_FRAC / 2.0;
        int ng = 0, nc = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int p = argb[y * w + x];
            if (((p >>> 24) & 0xFF) < 32) continue;
            double d2 = (x - cxm) * (x - cxm) + (y - cym) * (y - cym);
            if (d2 <= rg * rg) ng++;
            if (d2 <= rc * rc) nc++;
        }
        gx = new int[ng]; gy = new int[ng]; gv = new double[ng]; gN = ng;
        cx = new int[nc]; cy = new int[nc]; cr = new int[nc]; cg = new int[nc]; cb = new int[nc]; cN = nc;
        int a = 0, c = 0;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int p = argb[y * w + x];
            if (((p >>> 24) & 0xFF) < 32) continue;
            double d2 = (x - cxm) * (x - cxm) + (y - cym) * (y - cym);
            if (d2 <= rg * rg) {
                double v = Pix.gray(p);
                if (Pix.laranjaRota(p)) v *= cfg.FATOR_LARANJA_ROTA;
                gx[a] = x; gy[a] = y; gv[a] = v; a++;
            }
            if (d2 <= rc * rc) { cx[c] = x; cy[c] = y; cr[c] = Pix.r(p); cg[c] = Pix.g(p); cb[c] = Pix.b(p); c++; }
        }
    }
}
