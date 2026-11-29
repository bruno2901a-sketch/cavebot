package com.rotabot.cli;

import com.rotabot.core.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Method;
import java.util.*;

/** Selftest do núcleo com os prints reais. Uso: java -cp out com.rotabot.cli.Selftest <testdata> */
public class Selftest {
    static int ok = 0, falha = 0;
    static final int SW = 2460, SH = 1080, X0 = (int) (SW * 0.848), Y0 = (int) (SH * 0.135), X1 = (int) (SW * 0.996), Y1 = (int) (SH * 0.615);

    static void check(boolean c, String nome) { if (c) { ok++; System.out.println("OK    - " + nome); } else { falha++; System.out.println("FALHA - " + nome); } }

    static int[] pixels(BufferedImage im) { int[] p = new int[im.getWidth() * im.getHeight()]; im.getRGB(0, 0, im.getWidth(), im.getHeight(), p, 0, im.getWidth()); return p; }
    static int[] crop(BufferedImage im) {
        int w = X1 - X0, h = Y1 - Y0; int[] p = new int[w * h]; im.getRGB(X0, Y0, w, h, p, 0, w); return p;
    }
    static final int MW = X1 - X0, MH = Y1 - Y0;

    public static void main(String[] a) throws Exception {
        File base = new File(a.length > 0 ? a[0] : "testdata");
        CoreConfig cfg = new CoreConfig();
        List<PinModel> modelos = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            BufferedImage im = ImageIO.read(new File(base, String.format("icones/p%02d.png", i)));
            modelos.add(new PinModel(i, pixels(im), im.getWidth(), im.getHeight(), cfg));
        }
        // ---------------- inventário
        Map<String, BufferedImage> prints = new TreeMap<>();
        File[] fs = new File(base, "prints").listFiles((d, n) -> n.toLowerCase().endsWith(".jpg") || n.toLowerCase().endsWith(".png"));
        for (File f : fs) { BufferedImage im = ImageIO.read(f); if (im.getWidth() >= 1000) prints.put(f.getName(), im); }
        check(prints.size() == 8, "8 prints inteiros em testdata/prints (achados: " + prints.size() + ")");
        BufferedImage p17 = null, p19 = null, p26 = null; Map<Integer, BufferedImage> verde = new TreeMap<>();
        double[][] esperadoVerde = {{0, 0}, {2414, 272}, {2298, 433}, {2238, 388}, {2155, 300}, {2214, 168}}; // idx = pino
        for (Map.Entry<String, BufferedImage> e : prints.entrySet()) {
            String n = e.getKey(); BufferedImage im = e.getValue();
            if (n.contains("2026-11-17")) p17 = im; else if (n.contains("2026-11-19")) p19 = im; else if (n.contains("2026-11-26")) p26 = im;
            else {
                List<Detector.Green> gs = Detector.findGreens(crop(im), MW, MH, 1.0, cfg, false);
                int pino = 0;
                if (gs.size() == 1) for (int k = 1; k <= 5; k++)
                    if (Math.hypot(X0 + gs.get(0).cx - esperadoVerde[k][0], Y0 + gs.get(0).cy - esperadoVerde[k][1]) <= 4) pino = k;
                System.out.println("INFO  - " + n + " => pino verde " + pino);
                if (pino > 0) verde.put(pino, im);
            }
        }
        check(verde.size() == 5, "5 prints verdes identificados por conteúdo, um por pino 1..5 (achados: " + verde.keySet() + ")");

        // ---------------- verde (grama x pino)
        for (Map.Entry<Integer, BufferedImage> e : verde.entrySet()) {
            int k = e.getKey(); List<Detector.Green> gs = Detector.findGreens(crop(e.getValue()), MW, MH, 1.0, cfg, false);
            boolean c = gs.size() == 1 && gs.get(0).area >= 280 && gs.get(0).area <= 330
                && Math.hypot(X0 + gs.get(0).cx - esperadoVerde[k][0], Y0 + gs.get(0).cy - esperadoVerde[k][1]) <= 3;
            check(c, "verde pino " + k + ": exatamente 1 componente, area 280-330, posição certa" + (gs.isEmpty() ? "" : String.format(" (area=%d vivos=%d bbox=%dx%d)", gs.get(0).area, gs.get(0).vivos, gs.get(0).bw, gs.get(0).bh)));
        }
        for (Object[] o : new Object[][]{{"17/11", p17}, {"19/11", p19}, {"26/11", p26}}) {
            BufferedImage im = (BufferedImage) o[1];
            check(im != null && Detector.findGreens(crop(im), MW, MH, 1.0, cfg, false).isEmpty(), "grama " + o[0] + ": nenhum componente verde aceito como pino");
            check(im != null && Detector.findGreens(crop(im), MW, MH, 1.0, cfg, true).isEmpty(), "grama " + o[0] + ": nenhum componente aceito no rastreio");
        }

        // ---------------- cruz
        if (verde.containsKey(3)) {
            int[] c = Detector.findCross(crop(verde.get(3)), MW, MH, 1.0);
            check(c != null && Math.hypot(X0 + c[0] - 2263.5, Y0 + c[1] - 393.5) <= 3, "cruz no print do pino 3 verde ~(2263,393)" + (c == null ? "" : " achada (" + (X0 + c[0]) + "," + (Y0 + c[1]) + ")"));
        }

        // ---------------- template branco
        int[][][] pos = {
            {{195, 227}, {307, 283}, {263, 379}, {39, 379}, {87, 275}},   // 17/11
            {{333, 325}, {251, 429}, {167, 367}, null, {229, 257}},       // 19/11 (pino 4 ausente)
            {{121, 57}, {149, 119}, {175, 213}, {233, 279}, {311, 333}}}; // 26/11
        BufferedImage[] antigos = {p17, p19, p26}; String[] nomes = {"17/11", "19/11", "26/11"};
        for (int s = 0; s < 3; s++) {
            if (antigos[s] == null) { check(false, "print " + nomes[s] + " ausente"); continue; }
            int[] mini = crop(antigos[s]); FrameData_ fd = new FrameData_(mini);
            for (int k = 0; k < 5; k++) {
                long t0 = System.nanoTime();
                Detector.TemplateResult r = fd.template(modelos.get(k), modelos, cfg);
                long ms = (System.nanoTime() - t0) / 1_000_000;
                if (pos[s][k] == null) { check(!r.achado, "template " + nomes[s] + " pino " + (k + 1) + " AUSENTE não pode ser aceito (" + r.motivo + ")"); continue; }
                boolean c = r.achado && Math.hypot(r.cx - 13 - pos[s][k][0], r.cy - 13 - pos[s][k][1]) <= 4 && r.scoreCinza >= 0.95;
                check(c, String.format("template %s pino %d em (%d,%d) %s gray=%.2f cor=%.2f margem=%.2f [%d ms]", nomes[s], k + 1, pos[s][k][0], pos[s][k][1],
                    r.achado ? String.format("achado(%.0f,%.0f)", r.cx - 13, r.cy - 13) : "NÃO ACHADO(" + r.motivo + ")", r.scoreCinza, r.corAlvo, r.margem, ms));
            }
        }
        // varredura de falsos positivos: modelos 6..20 aceitos em cada print (informativo; o print 17/11 tem 2 pinos extras no fundo)
        for (int s = 0; s < 3; s++) {
            if (antigos[s] == null) continue; FrameData_ fd = new FrameData_(crop(antigos[s])); StringBuilder sb = new StringBuilder();
            for (int k = 5; k < 20; k++) { Detector.TemplateResult r = fd.template(modelos.get(k), modelos, cfg); if (r.achado) sb.append(String.format(" #%d(%.0f,%.0f)", k + 1, r.cx - 13, r.cy - 13)); }
            System.out.println("INFO  - pinos 6..20 aceitos em " + nomes[s] + ":" + (sb.length() == 0 ? " nenhum" : sb));
        }

        // ---------------- máquina de estados com quadros reais
        estados(modelos, cfg, verde);

        System.out.println("RESUMO: OK=" + ok + " FALHAS=" + falha);
        System.exit(falha == 0 ? 0 : 1);
    }

    static class FrameData_ {
        final int[] mini; FrameData_(int[] m) { mini = m; }
        Detector.TemplateResult template(PinModel m, List<PinModel> todos, CoreConfig cfg) { return Detector.findTemplateOnPixels(mini, MW, MH, m, todos, cfg); }
    }

    // ------------------------------------------------------------------ helpers de quadros sintéticos
    static int[] semVerde(int[] mini) {                      // apaga o balão verde (simula cruz/ocultação)
        int[] o = mini.clone();
        for (int i = 0; i < o.length; i++) { int p = o[i]; if (((p >> 8) & 255) >= 150 && ((p >> 16) & 255) < 90 && (p & 255) < 90) o[i] = 0xFF646464; }
        return o;
    }
    static int[] movendo(int[] mini, int semente) {          // simula o mapa rolando: ruído forte fora da região da cruz
        int[] o = mini.clone(); Random r = new Random(semente);
        for (int y = 0; y < MH; y++) for (int x = 0; x < MW; x++) {
            if (Math.abs(x - 177) < 20 && Math.abs(y - 250) < 20) continue;
            int p = o[y * MW + x]; int d = r.nextInt(101) - 50;
            int rr = Math.max(0, Math.min(255, ((p >> 16) & 255) + d)), gg = Math.max(0, Math.min(255, ((p >> 8) & 255) + d)), bb = Math.max(0, Math.min(255, (p & 255) + d));
            o[y * MW + x] = 0xFF000000 | rr << 16 | gg << 8 | bb;
        }
        return o;
    }
    static List<Decision> rodar(Navigator n, int[] frame, long t0, long t1, long passo, List<Decision> log) {
        for (long t = t0; t <= t1; t += passo) { Decision d = n.step(frame, MW, MH, X0, Y0, SW, t); log.add(d); }
        return log;
    }
    static boolean temMotivo(List<Decision> l, String m) { for (Decision d : l) if (d.motivo.startsWith(m)) return true; return false; }
    static int cliques(List<Decision> l) { int c = 0; for (Decision d : l) if (d.tipo == Decision.Tipo.CLICK) c++; return c; }

    static void estados(List<PinModel> modelos, CoreConfig cfg, Map<Integer, BufferedImage> verde) throws Exception {
        if (verde.size() < 5) { check(false, "estados: faltam prints verdes"); return; }
        int[] f3 = crop(verde.get(3)), f2 = crop(verde.get(2)), f1 = crop(verde.get(1));
        // 1) alvo = pino 3, verde do pino 3 a ~26 px da cruz por 2 quadros => chegada, sem clicar
        Navigator n = new Navigator(cfg, modelos, 2, CoreLogger.NOP);
        List<Decision> l = rodar(n, f3, 1000, 1300, 100, new ArrayList<>());
        check(temMotivo(l, "CHEGADA_VERDE_NA_ZONA") && cliques(l) == 0 && n.alvoId() == 4, "ESCOLHER: pino 3 verde na zona => CHEGADA_VERDE_NA_ZONA em 2 quadros, sem clique, alvo passa a #4 (alvo=#" + n.alvoId() + ")");
        // 2) mesmo quadro, alvo = pino 2 (o verde é o pino 3 = pino anterior ainda verde): NÃO pode avançar nem pular
        n = new Navigator(cfg, modelos, 1, CoreLogger.NOP);
        l = rodar(n, f3, 1000, 1300, 100, new ArrayList<>());
        check(!temMotivo(l, "CHEGADA") && !temMotivo(l, "JA_ESTAVA") && n.alvoId() == 2, "ESCOLHER: verde de OUTRO pino na zona NÃO avança nem pula (alvo continua #" + n.alvoId() + "; " + l.get(0).motivo + ")");
        // 3) CAMINHANDO: pino 2 verde a ~52 px => clica no verde, depois NUNCA avança por proximidade (dist > tol)
        n = new Navigator(cfg, modelos, 1, CoreLogger.NOP);
        l = new ArrayList<>(); rodar(n, f2, 1000, 1000, 100, l);
        Decision c0 = l.get(0);
        check(c0.tipo == Decision.Tipo.CLICK && Math.hypot(c0.x - 2298, c0.y - 433) <= 3, "ESCOLHER: pino 2 verde longe => CLICK no verde: " + c0);
        // 3b) CHEGADA_POR_PARADA: o mapa rola (ruído) e depois para a ~52 px do pino, com o verde visível mas fora da tolerância
        l = new ArrayList<>();
        for (int i = 0; i < 4; i++) rodar(n, movendo(f2, i), 1100 + i * 100, 1100 + i * 100, 100, l);
        rodar(n, f2, 1500, 4500, 100, l);
        boolean paradaOk = false; for (Decision d : l) if (d.motivo.equals("CHEGADA_POR_PARADA")) paradaOk = true;
        check(paradaOk && n.alvoId() == 3, "CAMINHANDO: mapa parou a ~52 px do pino (verde visível): reclica 1x e, sem andar mais, CHEGADA_POR_PARADA (alvo=#" + n.alvoId() + ", cliques=" + cliques(l) + ")");
        // 4) PINO OCULTO: depois de visto a ~52 px, o verde some (cruz) e o mapa para => avança sem exigir reaparecer
        n = new Navigator(cfg, modelos, 1, CoreLogger.NOP);
        l = new ArrayList<>(); rodar(n, f2, 1000, 1000, 100, l);
        for (int i = 0; i < 3; i++) rodar(n, movendo(f2, 10 + i), 1100 + i * 100, 1100 + i * 100, 100, l);
        rodar(n, f2, 1400, 1500, 100, l);
        List<Decision> l2 = new ArrayList<>(); rodar(n, semVerde(f2), 1600, 2600, 100, l2);
        check(temMotivo(l2, "CHEGADA_PINO_OCULTO") && n.alvoId() == 3, "CAMINHANDO: verde some perto (cruz em cima) e mapa parado => CHEGADA_PINO_OCULTO (alvo=#" + n.alvoId() + ")");
        // 5) verde some LONGE: não avança e NUNCA clica em coordenada antiga
        n = new Navigator(cfg, modelos, 0, CoreLogger.NOP);
        l = new ArrayList<>(); rodar(n, f1, 1000, 1000, 100, l);
        check(l.get(0).tipo == Decision.Tipo.CLICK, "pino 1 verde longe => CLICK inicial: " + l.get(0));
        l2 = new ArrayList<>();
        for (int i = 0; i < 3; i++) rodar(n, movendo(f1, 20 + i), 1100 + i * 100, 1100 + i * 100, 100, l2);
        rodar(n, f1, 1400, 1700, 100, l2);
        List<Decision> l3 = new ArrayList<>(); rodar(n, semVerde(f1), 1800, 9000, 100, l3);
        check(n.alvoId() == 1 && !temMotivo(l3, "CHEGADA") && cliques(l3) == 0, "verde some LONGE (~190 px): não avança e não clica em coordenada antiga (alvo=#" + n.alvoId() + ", cliques=" + cliques(l3) + ")");
        // 6) ida e volta 1..5 sem pular
        n = new Navigator(cfg, new ArrayList<>(modelos.subList(0, 5)), 0, CoreLogger.NOP);
        Method m = Navigator.class.getDeclaredMethod("proximoPino", long.class, String.class); m.setAccessible(true);
        StringBuilder seq = new StringBuilder("" + n.alvoId());
        for (int i = 0; i < 10; i++) { m.invoke(n, 0L, "CHEGADA_CONFIRMADA"); seq.append(",").append(n.alvoId()); }
        check(seq.toString().equals("1,2,3,4,5,4,3,2,1,2,3"), "ida e volta sem pular: " + seq);
        // 7) sem cruz
        Decision dn = new Navigator(cfg, modelos, 0, CoreLogger.NOP).step(new int[MW * MH], MW, MH, X0, Y0, SW, 0);
        check(dn.tipo == Decision.Tipo.NO_CROSS, "sem cruz => NO_CROSS");
    }
}
