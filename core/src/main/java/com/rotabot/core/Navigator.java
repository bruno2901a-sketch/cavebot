package com.rotabot.core;

import java.util.List;

/**
 * Máquina de estados da navegação por pinos (ESCOLHER -> CAMINHANDO -> chegada -> próximo pino).
 * Sem Android: recebe só os pixels do recorte do minimapa e a hora; devolve a decisão.
 */
public final class Navigator {
    private enum Fase { ESCOLHER, CAMINHANDO }

    private final CoreConfig cfg; private final List<PinModel> modelos; private final CoreLogger log;
    private int alvo = 0; private boolean ida = true; private Fase fase = Fase.ESCOLHER;
    private long pausadoAte = 0, ultimoClique = 0, inicioCaminhada = 0, tempoMax = 15000;
    private int quadrosChegada = 0, quadrosSumido = 0, recliquesSemMover = 0; private boolean vistoVerde = false, houveMov = false, houveClique = false;
    private double ultimaDist = -1; private double[] ultimaPosVerde = null;
    private double[] prevGray = null; private int prevW = -1, prevH = -1;
    private long paradoDesde = 0; private int quadrosParado = 0;
    private long semAchadoDesde = 0; private int falhasPino = 0;
    public int chegadas = 0, pulos = 0;

    public Navigator(CoreConfig cfg, List<PinModel> modelos, int alvoInicial, CoreLogger log) {
        this.cfg = cfg; this.modelos = modelos; this.log = log == null ? CoreLogger.NOP : log;
        this.alvo = Math.max(0, Math.min(modelos.size() - 1, alvoInicial));
    }

    public int alvoId() { return modelos.get(alvo).id; }
    public boolean ida() { return ida; }
    public String fase() { return fase.name(); }

    private Decision d(Decision.Tipo t, double xRel, double yRel, int ox, int oy, String motivo, String dbg, double dist, double tol) {
        return new Decision(t, (float) (ox + xRel), (float) (oy + yRel), motivo, dbg, fase.name(), alvoId(), dist, tol);
    }

    private long calcularTempoMax(double dist) {
        double casas = dist > 0 ? dist / Math.max(1.0, cfg.PIXELS_POR_CASA) : 1.0;
        return (long) (casas * cfg.TEMPO_POR_CASA_MS) * cfg.FATOR_TEMPO_MAX_PINO + cfg.FOLGA_TEMPO_MAX_PINO_MS;
    }

    private void iniciarCaminhada(double[] pos, double dist, long t, boolean verde) {
        fase = Fase.CAMINHANDO; ultimoClique = t; inicioCaminhada = t; tempoMax = calcularTempoMax(dist);
        quadrosChegada = 0; quadrosSumido = 0; houveMov = false; houveClique = true;
        vistoVerde = verde; ultimaPosVerde = pos; ultimaDist = dist;
    }

    /** Percorre 1..N em ida e volta sem pular nenhum pino (igual ao proximoPino do Rota.kt). */
    private void proximoPino(long t, String motivo) {
        int n = modelos.size(); int antes = modelos.get(alvo).id;
        if (motivo.startsWith("CHEGADA")) chegadas++;
        if (n == 1) alvo = 0;
        else if (ida) { if (alvo < n - 1) alvo++; else { ida = false; alvo = Math.max(0, n - 2); } }
        else { if (alvo > 0) alvo--; else { ida = true; alvo = Math.min(1, n - 1); } }
        log.log("MUDANCA_ALVO motivo=" + motivo + " de=#" + antes + " para=#" + modelos.get(alvo).id + " direcao=" + (ida ? "IDA" : "VOLTA"));
        fase = Fase.ESCOLHER; ultimoClique = 0; houveMov = false; houveClique = false; inicioCaminhada = 0; tempoMax = 15000;
        pausadoAte = t + cfg.PAUSA_ESTABILIZAR_MS; recliquesSemMover = 0; quadrosChegada = 0; quadrosSumido = 0; vistoVerde = false; ultimaPosVerde = null; ultimaDist = -1;
        semAchadoDesde = 0; falhasPino = 0;
    }

    /** Plano de reserva: conta uma falha no pino atual; refaz a busca e, depois de MAX_FALHAS_PINO, segue ao próximo pino. */
    private Decision registrarFalha(long t, String motivo, int ox, int oy, double tol) {
        falhasPino++;
        log.log("FALHA_PINO motivo=" + motivo + " pino=#" + alvoId() + " falhas=" + falhasPino + "/" + cfg.MAX_FALHAS_PINO);
        if (falhasPino >= cfg.MAX_FALHAS_PINO) {
            pulos++; proximoPino(t, "PULO_FALHA_" + motivo);
            return d(Decision.Tipo.ADVANCE, 0, 0, ox, oy, "PULO_FALHA_" + motivo, "", -1, tol);
        }
        fase = Fase.ESCOLHER; ultimoClique = 0; houveMov = false; houveClique = false; inicioCaminhada = 0; tempoMax = 15000;
        quadrosChegada = 0; quadrosSumido = 0; recliquesSemMover = 0; vistoVerde = false; ultimaPosVerde = null; ultimaDist = -1; semAchadoDesde = 0;
        pausadoAte = t + cfg.PAUSA_ESTABILIZAR_MS;
        return d(Decision.Tipo.WAIT, 0, 0, ox, oy, "refazendo busca (" + motivo + ")", "falhas=" + falhasPino, -1, tol);
    }

    public Decision step(int[] mini, int mw, int mh, int originX, int originY, int screenW, long t) {
        double escala = screenW / 2460.0;
        FrameData f = new FrameData(mini, mw, mh, cfg);
        int[] cruz = Detector.findCross(mini, mw, mh, escala, cfg.CRUZ_JANELA_PX);
        if (cruz == null) return d(Decision.Tipo.NO_CROSS, 0, 0, originX, originY, "SEM CRUZ", "", -1, 0);
        f.setCross(cruz[0], cruz[1], escala);

        // movimento do minimapa (diferença média ignorando a região da cruz)
        boolean emMov = false;
        if (prevGray != null && prevW == mw && prevH == mh) {
            double soma = 0; long cont = 0; int raio = (int) Math.max(3, cfg.RAIO_IGNORAR_CRUZ_PX * escala);
            for (int y = 0; y < mh; y++) for (int x = 0; x < mw; x++) {
                if (Math.abs(x - cruz[0]) <= raio && Math.abs(y - cruz[1]) <= raio) continue;
                soma += Math.abs(f.gray[y * mw + x] - prevGray[y * mw + x]); cont++;
            }
            emMov = cont > 0 && soma / cont > cfg.LIMIAR_MINIMAPA_PARADO;
        }
        prevGray = f.gray; prevW = mw; prevH = mh;
        if (emMov) { paradoDesde = 0; quadrosParado = 0; houveMov = true; }
        else { if (paradoDesde == 0) paradoDesde = t; quadrosParado++; }
        long tParado = paradoDesde > 0 ? t - paradoDesde : 0;

        double tol = Math.max(cfg.TOLERANCIA_CHEGADA_CASAS * cfg.PIXELS_POR_CASA, cfg.TOLERANCIA_MIN_PX * escala);
        double raioOculto = Math.max(tol * 2.5, cfg.RAIO_OCULTO_MIN_PX * escala);
        double raioParada = Math.max(tol * 2.0, cfg.RAIO_OCULTO_MIN_PX * escala);
        PinModel modelo = modelos.get(alvo);
        boolean podeClicar = ultimoClique == 0 || (t - ultimoClique) >= cfg.RECLIQUE_SEM_MOVER_MS;

        if (t < pausadoAte) return d(Decision.Tipo.WAIT, 0, 0, originX, originY, "estabilizando", "", -1, tol);

        return fase == Fase.ESCOLHER
            ? escolher(f, mini, mw, mh, originX, originY, escala, t, tol, podeClicar, cruz, modelo)
            : caminhar(f, mini, mw, mh, originX, originY, escala, t, tol, raioOculto, raioParada, podeClicar, emMov, tParado, cruz, modelo);
    }

    // ------------------------------------------------------------------ ESCOLHER
    private Decision escolher(FrameData f, int[] mini, int mw, int mh, int ox, int oy, double escala, long t, double tol,
                              boolean podeClicar, int[] cruz, PinModel modelo) {
        // 1) o alvo já está verde? Só vale se o ícone do verde casa com o alvo (senão é o pino anterior ainda verde)
        List<Detector.Green> verdes = Detector.findGreens(mini, mw, mh, escala, cfg, false);
        Detector.Green unico = null; int validos = 0; Detector.GreenMatch gm = null;
        for (Detector.Green g : verdes) {
            Detector.GreenMatch m = Detector.matchGreen(f, g, modelo, modelos, cfg);
            if (m.valido) { validos++; unico = g; gm = m; }
        }
        if (validos == 1) {
            double dist = Math.hypot(unico.cx - cruz[0], unico.cy - cruz[1]);
            String dbg = String.format("verde(area=%d vivos=%d score=%.2f rival=#%d %.2f)", unico.area, unico.vivos, gm.scoreAlvo, gm.rivalId, gm.scoreRival);
            if (dist <= tol) {
                quadrosChegada++;
                if (quadrosChegada >= cfg.QUADROS_CHEGADA) { proximoPino(t, "CHEGADA_VERDE_NA_ZONA"); return d(Decision.Tipo.ADVANCE, 0, 0, ox, oy, "CHEGADA_VERDE_NA_ZONA", dbg, dist, tol); }
                return d(Decision.Tipo.WAIT, 0, 0, ox, oy, "confirmando chegada (verde na zona)", dbg, dist, tol);
            }
            quadrosChegada = 0;
            if (podeClicar) {
                recliquesSemMover = 0; iniciarCaminhada(new double[]{unico.cx, unico.cy}, dist, t, true);
                return d(Decision.Tipo.CLICK, unico.cx, unico.cy, ox, oy, "ACEITO(verde)", dbg, dist, tol);
            }
            return d(Decision.Tipo.WAIT, 0, 0, ox, oy, "aguardando 500ms", dbg, dist, tol);
        }
        quadrosChegada = 0;

        // 2) pino branco por template
        Detector.TemplateResult tr = Detector.findTemplate(f, modelo, modelos, cfg);
        String dbg = String.format("tpl(%s gray=%.2f cor=%.2f)", tr.motivo, tr.scoreCinza, tr.corAlvo);
        if (!tr.achado) {
            if (semAchadoDesde == 0) semAchadoDesde = t;
            if (t - semAchadoDesde >= cfg.TIMEOUT_BUSCA_MS) return registrarFalha(t, "BUSCA", ox, oy, tol);
            return d(Decision.Tipo.SEARCH, 0, 0, ox, oy, "procurando pino " + modelo.id, dbg, -1, tol);
        }
        semAchadoDesde = 0;
        double dist = Math.hypot(tr.cx - cruz[0], tr.cy - cruz[1]);
        if (dist <= tol) { proximoPino(t, "JA_ESTAVA_NA_ZONA_DO_PINO"); return d(Decision.Tipo.ADVANCE, 0, 0, ox, oy, "JA_ESTAVA_NA_ZONA_DO_PINO", dbg, dist, tol); }
        if (podeClicar) {
            recliquesSemMover = 0; iniciarCaminhada(new double[]{tr.cx, tr.cy}, dist, t, false);
            return d(Decision.Tipo.CLICK, tr.cx, tr.cy, ox, oy, "ACEITO(template)", dbg, dist, tol);
        }
        return d(Decision.Tipo.WAIT, 0, 0, ox, oy, "aguardando 500ms", dbg, dist, tol);
    }

    // ------------------------------------------------------------------ CAMINHANDO
    private Decision caminhar(FrameData f, int[] mini, int mw, int mh, int ox, int oy, double escala, long t, double tol,
                              double raioOculto, double raioParada, boolean podeClicar, boolean emMov, long tParado,
                              int[] cruz, PinModel modelo) {
        Detector.Green det = escolherVerdeRastreio(f, mini, mw, mh, escala, modelo);
        String estado = String.format("mov=%b parado=%dms visto=%b", emMov, tParado, vistoVerde);

        if (det != null) {
            vistoVerde = true; quadrosSumido = 0; ultimaPosVerde = new double[]{det.cx, det.cy};
            double dist = Math.hypot(det.cx - cruz[0], det.cy - cruz[1]); ultimaDist = dist;
            String dbg = String.format("verde(area=%d vivos=%d) %s", det.area, det.vivos, estado);
            if (dist <= tol) quadrosChegada++; else quadrosChegada = 0;
            if (quadrosChegada >= cfg.QUADROS_CHEGADA) { proximoPino(t, "CHEGADA_CONFIRMADA"); return d(Decision.Tipo.ADVANCE, 0, 0, ox, oy, "CHEGADA_CONFIRMADA", dbg, dist, tol); }
            // parou perto do pino e recliques seguidos não fizeram o mapa andar: chegou (ou não dá para chegar mais perto)
            if (houveClique && !emMov && dist <= raioParada && recliquesSemMover >= cfg.RECLIQUES_SEM_MOVER_CHEGADA
                && (t - ultimoClique) >= cfg.RECLIQUE_SEM_MOVER_MS) {
                proximoPino(t, "CHEGADA_POR_PARADA"); return d(Decision.Tipo.ADVANCE, 0, 0, ox, oy, "CHEGADA_POR_PARADA", dbg + " recliquesSemMover=" + recliquesSemMover, dist, tol);
            }
            boolean estourou = inicioCaminhada > 0 && (t - inicioCaminhada) >= tempoMax;
            if (dist > tol && podeClicar && ((!emMov && tParado >= cfg.RECLIQUE_SEM_MOVER_MS) || estourou)) {
                if (!houveMov) recliquesSemMover++; else recliquesSemMover = 0;
                iniciarCaminhada(new double[]{det.cx, det.cy}, dist, t, true);   // SEMPRE coordenada do quadro atual
                return d(Decision.Tipo.CLICK, det.cx, det.cy, ox, oy, estourou ? "reclique(tempoMax)" : "reclique(parado)", dbg, dist, tol);
            }
            return d(Decision.Tipo.WAIT, 0, 0, ox, oy, "caminhando", dbg, dist, tol);
        }

        // verde ausente neste quadro
        quadrosSumido++;
        int perto = Detector.vividNear(mini, mw, mh, cruz[0], cruz[1], 1.5 * tol, cfg);
        boolean parcial = perto >= cfg.VERDE_PARCIAL_MIN_PX;
        String dbg = String.format("sem_verde(%d) ultimaDist=%.1f raioOculto=%.1f parcialPerto=%d %s", quadrosSumido, ultimaDist, raioOculto, perto, estado);
        boolean pertoDoPino = vistoVerde && houveClique && ultimaDist >= 0 && ultimaDist <= raioOculto;

        if (pertoDoPino && parcial) {                       // sobra do balão ao lado da cruz
            quadrosChegada++;
            if (quadrosChegada >= cfg.QUADROS_CHEGADA) { proximoPino(t, "CHEGADA_PARCIAL_NA_CRUZ"); return d(Decision.Tipo.ADVANCE, 0, 0, ox, oy, "CHEGADA_PARCIAL_NA_CRUZ", dbg, ultimaDist, tol); }
            return d(Decision.Tipo.WAIT, 0, 0, ox, oy, "confirmando (parcial)", dbg, ultimaDist, tol);
        }
        if (pertoDoPino && !emMov && (quadrosParado >= cfg.OCULTO_PARADO_QUADROS || tParado >= cfg.OCULTO_PARADO_MS)) {
            proximoPino(t, "CHEGADA_PINO_OCULTO"); return d(Decision.Tipo.ADVANCE, 0, 0, ox, oy, "CHEGADA_PINO_OCULTO", dbg, ultimaDist, tol);
        }
        quadrosChegada = 0;
        // travado: sem verde, sem clique recente e parado há muito tempo => conta falha e refaz a busca (ou pula o pino)
        if (!pertoDoPino && !emMov && ultimoClique > 0 && (t - ultimoClique) >= cfg.TIMEOUT_TRAVADO_MS && tParado >= cfg.TIMEOUT_TRAVADO_MS / 2) {
            return registrarFalha(t, "TRAVADO", ox, oy, tol);
        }
        // longe do pino e nada verde: nunca clicar em coordenada antiga. Busca NOVA no quadro atual.
        boolean estourou = inicioCaminhada > 0 && (t - inicioCaminhada) >= tempoMax;
        if (!pertoDoPino && !emMov && podeClicar && (quadrosSumido >= cfg.QUADROS_SUMIDO_BUSCA || estourou) && tParado >= cfg.RECLIQUE_SEM_MOVER_MS) {
            Detector.TemplateResult tr = Detector.findTemplate(f, modelo, modelos, cfg);
            if (tr.achado) {
                double dist = Math.hypot(tr.cx - cruz[0], tr.cy - cruz[1]);
                if (dist <= tol) { proximoPino(t, "JA_ESTAVA_NA_ZONA_DO_PINO"); return d(Decision.Tipo.ADVANCE, 0, 0, ox, oy, "JA_ESTAVA_NA_ZONA_DO_PINO", dbg, dist, tol); }
                if (!houveMov) recliquesSemMover++; else recliquesSemMover = 0;
                iniciarCaminhada(new double[]{tr.cx, tr.cy}, dist, t, false);
                return d(Decision.Tipo.CLICK, tr.cx, tr.cy, ox, oy, "busca_nova(template)", dbg, dist, tol);
            }
            return d(Decision.Tipo.WAIT, 0, 0, ox, oy, "verde ausente, busca nova sem resultado (sem clique)", dbg, ultimaDist, tol);
        }
        return d(Decision.Tipo.WAIT, 0, 0, ox, oy, "verde ausente, aguardando", dbg, ultimaDist, tol);
    }

    /** Escolhe o balão verde ativo: o mais próximo da última posição; se pulou longe, exige que case com o alvo. */
    private Detector.Green escolherVerdeRastreio(FrameData f, int[] mini, int mw, int mh, double escala, PinModel modelo) {
        List<Detector.Green> lista = Detector.findGreens(mini, mw, mh, escala, cfg, true);
        if (lista.isEmpty()) return null;
        Detector.Green melhor = null; double melhorD = Double.MAX_VALUE;
        for (Detector.Green g : lista) {
            double dd = ultimaPosVerde == null ? -g.vivos : Math.hypot(g.cx - ultimaPosVerde[0], g.cy - ultimaPosVerde[1]);
            if (dd < melhorD) { melhorD = dd; melhor = g; }
        }
        if (ultimaPosVerde != null && melhorD > 104 * escala) {
            return Detector.matchGreen(f, melhor, modelo, modelos, cfg).valido ? melhor : null;
        }
        return melhor;
    }
}
