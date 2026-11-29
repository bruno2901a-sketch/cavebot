package com.rotabot.core;

import java.util.Map;

/** Todos os números de calibração do núcleo. Valores padrão = valores atuais do object Cal (+ correções). */
public class CoreConfig {
    // ---- Template (pino branco) ----
    public double LIMIAR = 0.90;
    public double LIMIAR_GROSSO_FOLGA = 0.15;        // folga do candidato na grade de passo 2 (refino +-1 px depois)
    public double MARGEM_PINO = 0.05;
    public int PINO_RIVAL_JANELA_PX = 2;
    public double PINO_MASCARA_FRAC = 0.85;          // máscara circular do NCC em cor
    public double PINO_MASCARA_CINZA_FRAC = 0.92;    // máscara circular do NCC em cinza
    public double LIMIAR_COR_ALVO = 0.80;
    public int MAX_CANDIDATOS_PINO = 6;
    public double COBERTURA_MIN_PINO = 0.40;
    public double FATOR_LARANJA_ROTA = 0.45;
    // ---- Pino verde (ativo) ----
    public double LIMIAR_VERDE = 0.85;
    public double MARGEM_VERDE = 0.05;
    public int VERDE_G_MIN = 190, VERDE_R_MAX = 90, VERDE_B_MAX = 90;           // máscara frouxa (forma o componente)
    public int VERDE_VIVO_G_MIN = 225, VERDE_VIVO_R_MAX = 60, VERDE_VIVO_B_MAX = 60;
    public double VERDE_VIVO_FRAC_MIN = 0.35;
    public int VERDE_VIVO_MIN = 100;
    public double VERDE_VIVO_FRAC_RASTREIO = 0.30;
    public int VERDE_VIVO_MIN_RASTREIO = 40;
    public int VERDE_AREA_MIN = 230, VERDE_AREA_MAX = 520, VERDE_AREA_RASTREIO_MIN = 120, VERDE_AREA_RASTREIO_MAX = 700;
    public int VERDE_LARG_MIN = 16, VERDE_LARG_MAX = 34, VERDE_ALT_MIN = 20, VERDE_ALT_MAX = 40;
    public double VERDE_PREENCHIMENTO_MIN = 0.40, VERDE_PREENCHIMENTO_RASTREIO_MIN = 0.30;
    public int VERDE_PARCIAL_MIN_PX = 12;
    // ---- Chegada ----
    public double TOLERANCIA_CHEGADA_CASAS = 1.5;
    public double PIXELS_POR_CASA = 16.0;
    public double TOLERANCIA_MIN_PX = 34.0;           // x escala
    public double RAIO_OCULTO_MIN_PX = 60.0;          // x escala
    public long PARADA_CHEGADA_MS = 1000;
    public long OCULTO_PARADO_MS = 300;
    public int OCULTO_PARADO_QUADROS = 3;
    public int QUADROS_CHEGADA = 2;
    public int RECLIQUES_SEM_MOVER_CHEGADA = 2;       // recliques seguidos sem o mapa andar, perto do pino => chegou
    // ---- Movimento / tempos ----
    public double LIMIAR_MINIMAPA_PARADO = 3.2;
    public double RAIO_IGNORAR_CRUZ_PX = 14.0;        // x escala
    public long RECLIQUE_SEM_MOVER_MS = 500;
    public long PAUSA_ESTABILIZAR_MS = 200;
    public long TEMPO_POR_CASA_MS = 700, FOLGA_TEMPO_MAX_PINO_MS = 4000, FATOR_TEMPO_MAX_PINO = 3;
    public int QUADROS_SUMIDO_BUSCA = 6;
    // ---- Cruz e plano de reserva (travamento) ----
    public double CRUZ_JANELA_PX = 60.0;              // x escala; a cruz real fica sempre perto do centro HORIZONTAL do recorte; 0 = sem janela
    public long TIMEOUT_TRAVADO_MS = 8000;            // sem clique, sem verde e parado por tanto tempo => refaz a busca (conta uma falha)
    public long TIMEOUT_BUSCA_MS = 6000;              // procurando o pino sem achar por tanto tempo => conta uma falha
    public int MAX_FALHAS_PINO = 3;                   // falhas seguidas no mesmo pino => segue ao próximo (PULO_FALHA)

    public void fromMap(Map<String, Double> m) {
        for (Map.Entry<String, Double> e : m.entrySet()) {
            try {
                java.lang.reflect.Field f = CoreConfig.class.getField(e.getKey());
                Class<?> t = f.getType();
                if (t == int.class) f.setInt(this, (int) Math.round(e.getValue()));
                else if (t == long.class) f.setLong(this, Math.round(e.getValue()));
                else if (t == double.class) f.setDouble(this, e.getValue());
            } catch (ReflectiveOperationException ignored) { }
        }
    }
}
