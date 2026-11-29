package com.rotabot.core;

/** Resultado de um passo do Navigator. x,y em coordenadas de TELA. */
public final class Decision {
    public enum Tipo { CLICK, ADVANCE, WAIT, SEARCH, NO_CROSS }
    public final Tipo tipo; public final float x, y; public final String motivo; public final String debug;
    public final String fase; public final int alvoId; public final double dist, tolerancia;
    Decision(Tipo t, float x, float y, String motivo, String debug, String fase, int alvoId, double dist, double tol) {
        this.tipo = t; this.x = x; this.y = y; this.motivo = motivo; this.debug = debug; this.fase = fase; this.alvoId = alvoId; this.dist = dist; this.tolerancia = tol;
    }
    @Override public String toString() {
        return String.format("%s %s alvo=#%d dist=%.1f tol=%.1f (%s) %s%s", tipo, fase, alvoId, dist, tolerancia, motivo,
            tipo == Tipo.CLICK ? String.format("clique=(%.0f,%.0f) ", x, y) : "", debug);
    }
}
