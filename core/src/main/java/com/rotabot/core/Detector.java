package com.rotabot.core;

import java.util.ArrayList;
import java.util.List;

/** Detecção pura (sem Android): cruz, pino verde, template branco. */
public final class Detector {
    private Detector() { }

    // ------------------------------------------------------------------ cruz
    /** Porta de acharCruz. Retorna {x,y} relativo ao recorte, ou null. */
    public static int[] findCross(int[] px, int w, int h, double escalaTela) {
        return findCross(px, w, h, escalaTela, -1);
    }

    /**
     * Igual ao anterior, mas só aceita a cruz com |x - centro do recorte| <= raioJanela (px de tela x escala).
     * O minimapa centraliza o personagem na horizontal (x ~178 em todos os prints), mas na vertical a cruz pode sair do centro
     * (ex.: andar -1), então só a horizontal é limitada. Ícones brancos de pinos vizinhos (a ~100 px para os lados) ficam de fora.
     * raioJanela <= 0 desliga a janela.
     */
    public static int[] findCross(int[] px, int w, int h, double escalaTela, double raioJanela) {
        if (w < 20 || h < 20) return null;
        double cxJ = w / 2.0, rJ = raioJanela > 0 ? raioJanela * Math.min(1.5, Math.max(0.35, escalaTela)) : -1;
        boolean[] br = new boolean[w * h];
        for (int i = 0; i < px.length; i++) br[i] = Pix.brancoCruz(px[i]);
        double escala = Math.min(1.5, Math.max(0.35, escalaTela));
        int raioArm = Math.max(3, (int) (9 * escala));
        int minScore = Math.max(16, (int) (62 * escala));
        int margemY = Math.min(raioArm + 1, h / 2 - 1), margemX = Math.min(raioArm + 1, w / 2 - 1);
        int melhor = 0, bx = -1, by = -1;
        for (int y = margemY; y < h - margemY; y++) for (int x = margemX; x < w - margemX; x++) {
            if (rJ > 0 && Math.abs(x - cxJ) > rJ) continue;
            if (!br[y * w + x] || !br[y * w + x + 1] || !br[(y + 1) * w + x] || !br[(y + 1) * w + x + 1]) continue;
            int s = 0;
            for (int d = -raioArm; d <= raioArm; d++) {
                if (br[(y + d) * w + x]) s++;
                if (br[(y + d) * w + x + 1]) s++;
                if (br[y * w + x + d]) s++;
                if (br[(y + 1) * w + x + d]) s++;
            }
            if (s > melhor) { melhor = s; bx = x; by = y; }
        }
        return melhor >= minScore ? new int[]{bx + 1, by + 1} : null;
    }

    // ------------------------------------------------------------------ verde
    public static final class Green {
        public double cx, cy; public int area, vivos, bw, bh, minX, minY;
        public double fracVivos() { return area == 0 ? 0 : (double) vivos / area; }
    }

    /**
     * Componentes verdes que parecem o pino ATIVO: balão 100% verde (g~240) — grama é g~204 e não tem verde vivo.
     * A forma vem da máscara frouxa (o ícone escuro parte o verde vivo); o filtro de "verde vivo" separa pino de grama.
     * rastreio=true usa limites mais soltos (a cruz pode cobrir parte do balão).
     */
    public static List<Green> findGreens(int[] px, int w, int h, double escala, CoreConfig c, boolean rastreio) {
        boolean[] loose = new boolean[w * h], vivid = new boolean[w * h];
        for (int i = 0; i < px.length; i++) {
            int p = px[i], r = Pix.r(p), g = Pix.g(p), b = Pix.b(p);
            loose[i] = g >= c.VERDE_G_MIN && r < c.VERDE_R_MAX && b < c.VERDE_B_MAX;
            vivid[i] = g >= c.VERDE_VIVO_G_MIN && r < c.VERDE_VIVO_R_MAX && b < c.VERDE_VIVO_B_MAX;
        }
        double e2 = escala * escala;
        int areaMin = (int) ((rastreio ? c.VERDE_AREA_RASTREIO_MIN : c.VERDE_AREA_MIN) * e2);
        int areaMax = (int) ((rastreio ? c.VERDE_AREA_RASTREIO_MAX : c.VERDE_AREA_MAX) * e2);
        int largMin = (int) (c.VERDE_LARG_MIN * escala), largMax = (int) Math.ceil(c.VERDE_LARG_MAX * escala);
        int altMin = (int) (c.VERDE_ALT_MIN * escala), altMax = (int) Math.ceil(c.VERDE_ALT_MAX * escala);
        double fillMin = rastreio ? c.VERDE_PREENCHIMENTO_RASTREIO_MIN : c.VERDE_PREENCHIMENTO_MIN;
        double vivFrac = rastreio ? c.VERDE_VIVO_FRAC_RASTREIO : c.VERDE_VIVO_FRAC_MIN;
        int vivMin = (int) ((rastreio ? c.VERDE_VIVO_MIN_RASTREIO : c.VERDE_VIVO_MIN) * e2);

        boolean[] vis = new boolean[w * h];
        int[] fila = new int[w * h];
        List<Green> out = new ArrayList<>();
        for (int s = 0; s < w * h; s++) {
            if (!loose[s] || vis[s]) continue;
            int ini = 0, fim = 0; fila[fim++] = s; vis[s] = true;
            int cnt = 0, viv = 0, mnx = w, mxx = 0, mny = h, mxy = 0; double sx = 0, sy = 0;
            while (ini < fim) {
                int i = fila[ini++]; int x = i % w, y = i / w;
                cnt++; sx += x; sy += y; if (vivid[i]) viv++;
                if (x < mnx) mnx = x; if (x > mxx) mxx = x; if (y < mny) mny = y; if (y > mxy) mxy = y;
                if (x > 0 && loose[i - 1] && !vis[i - 1]) { vis[i - 1] = true; fila[fim++] = i - 1; }
                if (x < w - 1 && loose[i + 1] && !vis[i + 1]) { vis[i + 1] = true; fila[fim++] = i + 1; }
                if (y > 0 && loose[i - w] && !vis[i - w]) { vis[i - w] = true; fila[fim++] = i - w; }
                if (y < h - 1 && loose[i + w] && !vis[i + w]) { vis[i + w] = true; fila[fim++] = i + w; }
            }
            int bw = mxx - mnx + 1, bh = mxy - mny + 1;
            if (cnt < areaMin || cnt > areaMax) continue;
            if (bw < largMin || bw > largMax || bh < altMin || bh > altMax) continue;
            if ((double) cnt / (bw * bh) < fillMin) continue;
            if (viv < vivMin || (double) viv / cnt < vivFrac) continue;
            Green g = new Green(); g.cx = sx / cnt; g.cy = sy / cnt; g.area = cnt; g.vivos = viv; g.bw = bw; g.bh = bh; g.minX = mnx; g.minY = mny;
            out.add(g);
        }
        return out;
    }

    /** Pixels de verde vivo dentro de um raio de um ponto (sobra do balão ao lado da cruz). */
    public static int vividNear(int[] px, int w, int h, double cx, double cy, double raio, CoreConfig c) {
        int n = 0;
        int x0 = Math.max(0, (int) (cx - raio)), x1 = Math.min(w - 1, (int) (cx + raio));
        int y0 = Math.max(0, (int) (cy - raio)), y1 = Math.min(h - 1, (int) (cy + raio));
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
            if ((x - cx) * (x - cx) + (y - cy) * (y - cy) > raio * raio) continue;
            int p = px[y * w + x];
            if (Pix.g(p) >= c.VERDE_VIVO_G_MIN && Pix.r(p) < c.VERDE_VIVO_R_MAX && Pix.b(p) < c.VERDE_VIVO_B_MAX) n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ NCC
    static double nccGray(FrameData f, PinModel m, int x, int y, CoreConfig c) {
        int n = 0; double sa = 0, sb = 0, saa = 0, sbb = 0, sab = 0;
        for (int i = 0; i < m.gN; i++) {
            int idx = (y + m.gy[i]) * f.w + x + m.gx[i];
            if (f.occl[idx]) continue;
            double a = f.gray[idx], b = m.gv[i];
            n++; sa += a; sb += b; saa += a * a; sbb += b * b; sab += a * b;
        }
        if (n < m.gN * c.COBERTURA_MIN_PINO) return -2;
        double va = saa - sa * sa / n, vb = sbb - sb * sb / n;
        if (va < 50) return -1;
        if (vb < 1e-3) return -2;
        return (sab - sa * sb / n) / Math.sqrt(va * vb);
    }

    static double nccColor(FrameData f, PinModel m, int x, int y, CoreConfig c) {
        int n = 0; double sa = 0, sb = 0, saa = 0, sbb = 0, sab = 0;
        for (int i = 0; i < m.cN; i++) {
            int idx = (y + m.cy[i]) * f.w + x + m.cx[i];
            if (f.occl[idx]) continue;
            int p = f.px[idx];
            double a0 = Pix.r(p), a1 = Pix.g(p), a2 = Pix.b(p);
            double b0 = m.cr[i], b1 = m.cg[i], b2 = m.cb[i];
            n += 3; sa += a0 + a1 + a2; sb += b0 + b1 + b2;
            saa += a0 * a0 + a1 * a1 + a2 * a2; sbb += b0 * b0 + b1 * b1 + b2 * b2; sab += a0 * b0 + a1 * b1 + a2 * b2;
        }
        if (n < m.cN * 3 * c.COBERTURA_MIN_PINO) return -2;
        double va = saa - sa * sa / n, vb = sbb - sb * sb / n;
        if (va < 50) return -2;
        if (vb < 1e-3) return -2;
        return (sab - sa * sb / n) / Math.sqrt(va * vb);
    }

    private static double melhorCor(FrameData f, PinModel m, int x, int y, int jan, CoreConfig c, int[] melhorPos) {
        double best = -3;
        for (int dy = -jan; dy <= jan; dy++) for (int dx = -jan; dx <= jan; dx++) {
            int xx = x + dx, yy = y + dy;
            if (xx < 0 || yy < 0 || xx + m.w > f.w || yy + m.h > f.h) continue;
            double s = nccColor(f, m, xx, yy, c);
            if (s > best) { best = s; if (melhorPos != null) { melhorPos[0] = xx; melhorPos[1] = yy; } }
        }
        return best;
    }

    // ------------------------------------------------------------------ template branco
    public static final class TemplateResult {
        public boolean achado; public double cx, cy, scoreCinza, corAlvo, margem; public int rivalId = -1; public String motivo = "sem candidato";
    }

    /** Procura o pino alvo (branco) no minimapa inteiro: cinza gera candidatos, cor valida contra os outros pinos. */
    public static TemplateResult findTemplate(FrameData f, PinModel alvo, List<PinModel> todos, CoreConfig c) {
        TemplateResult res = new TemplateResult();
        if (f.w < alvo.w || f.h < alvo.h) return res;
        List<double[]> cands = new ArrayList<>();
        for (int y = 0; y + alvo.h <= f.h; y += 2) for (int x = 0; x + alvo.w <= f.w; x += 2) {
            double s = nccGray(f, alvo, x, y, c);
            if (s >= c.LIMIAR - c.LIMIAR_GROSSO_FOLGA) cands.add(new double[]{s, x, y});   // grade de passo 2 pode errar 1 px
        }
        cands.sort((a, b) -> Double.compare(b[0], a[0]));
        List<double[]> escolhidos = new ArrayList<>();
        for (double[] cd : cands) {
            boolean ok = true;
            for (double[] e : escolhidos) if (Math.hypot(cd[1] - e[1], cd[2] - e[2]) < alvo.w / 2.0) { ok = false; break; }
            if (ok) escolhidos.add(cd);
            if (escolhidos.size() >= c.MAX_CANDIDATOS_PINO) break;
        }
        for (double[] cd : escolhidos) {
            int x = (int) cd[1], y = (int) cd[2]; double gs = cd[0];
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                int xx = x + dx, yy = y + dy;
                if (xx < 0 || yy < 0 || xx + alvo.w > f.w || yy + alvo.h > f.h) continue;
                double s = nccGray(f, alvo, xx, yy, c);
                if (s > gs) { gs = s; cd[1] = xx; cd[2] = yy; }
            }
            x = (int) cd[1]; y = (int) cd[2];
            if (gs < c.LIMIAR) { if (res.scoreCinza < gs) res.scoreCinza = gs; continue; }
            int[] pos = new int[]{x, y};
            double cor = melhorCor(f, alvo, x, y, 2, c, pos);
            if (cor < c.LIMIAR_COR_ALVO) { res.motivo = String.format("cor_baixa(%.2f)", cor); res.scoreCinza = gs; res.corAlvo = cor; continue; }
            double rivalMax = -3; int rivalId = -1;
            for (PinModel o : todos) {
                if (o == alvo) continue;
                double rs = melhorCor(f, o, pos[0], pos[1], c.PINO_RIVAL_JANELA_PX, c, null);
                if (rs > rivalMax) { rivalMax = rs; rivalId = o.id; }
            }
            double margem = cor - rivalMax;
            if (margem < c.MARGEM_PINO) { res.motivo = String.format("ambiguo(rival=#%d %.2f)", rivalId, rivalMax); res.scoreCinza = gs; res.corAlvo = cor; res.rivalId = rivalId; res.margem = margem; continue; }
            res.achado = true; res.cx = pos[0] + alvo.w / 2.0; res.cy = pos[1] + alvo.h / 2.0;
            res.scoreCinza = gs; res.corAlvo = cor; res.margem = margem; res.rivalId = rivalId; res.motivo = "ok";
            return res;
        }
        return res;
    }

    /** Atalho para testes/CLI: monta o quadro, acha a cruz (para ocluir) e procura o template. */
    public static TemplateResult findTemplateOnPixels(int[] px, int w, int h, PinModel alvo, List<PinModel> todos, CoreConfig c) {
        FrameData f = new FrameData(px, w, h, c);
        int[] cruz = findCross(px, w, h, 1.0);
        if (cruz != null) f.setCross(cruz[0], cruz[1], 1.0);
        return findTemplate(f, alvo, todos, c);
    }

    // ------------------------------------------------------------------ verde = qual pino?
    public static final class GreenMatch { public boolean valido; public double scoreAlvo = -2, scoreRival = -2; public int rivalId = -1; }

    /** O balão verde casa com o ícone do pino alvo? (cinza, máscara circular; o verde mantém o contorno do ícone) */
    public static GreenMatch matchGreen(FrameData f, Green g, PinModel alvo, List<PinModel> todos, CoreConfig c) {
        GreenMatch r = new GreenMatch();
        int x0 = (int) Math.round(g.cx) - 27, y0 = (int) Math.round(g.cy) - 27;
        for (PinModel m : todos) {
            double best = -2;
            for (int y = y0; y <= y0 + 28; y++) for (int x = x0; x <= x0 + 28; x++) {
                if (x < 0 || y < 0 || x + m.w > f.w || y + m.h > f.h) continue;
                double s = nccGray(f, m, x, y, c);
                if (s > best) best = s;
            }
            if (m == alvo) r.scoreAlvo = best;
            else if (best > r.scoreRival) { r.scoreRival = best; r.rivalId = m.id; }
        }
        r.valido = r.scoreAlvo >= c.LIMIAR_VERDE && (r.scoreAlvo - r.scoreRival) >= c.MARGEM_VERDE;
        return r;
    }
}
