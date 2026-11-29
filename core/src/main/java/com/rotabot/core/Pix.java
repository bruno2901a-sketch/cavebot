package com.rotabot.core;

/** Utilidades de pixel (ARGB). */
final class Pix {
    private Pix() { }
    static int r(int p) { return (p >> 16) & 0xFF; }
    static int g(int p) { return (p >> 8) & 0xFF; }
    static int b(int p) { return p & 0xFF; }
    static double gray(int p) { return 0.299 * r(p) + 0.587 * g(p) + 0.114 * b(p); }
    /** Laranja da linha de rota do minimapa (também é a cor da estrela do pino 4). */
    static boolean laranjaRota(int p) { int r = r(p), g = g(p), b = b(p); return r >= 175 && g >= 85 && g <= 165 && b <= 80; }
    static boolean brancoCruz(int p) { return r(p) > 195 && g(p) > 195 && b(p) > 195; }
}
