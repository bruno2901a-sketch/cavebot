package com.rotabot.cli;

import com.rotabot.core.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;

/** Deterministic smoke tests plus image-fixture inventory. */
public final class Selftest {
    private static int failures;
    private static int pending;

    private static void check(String name, boolean ok) {
        System.out.println((ok ? "OK" : "FALHA") + " - " + name);
        if (!ok) failures++;
    }
    private static void pend(String name, String why) {
        System.out.println("PENDENTE - " + name + " (" + why + ")");
        pending++;
    }

    public static void main(String[] args) {
        CoreConfig cfg = new CoreConfig();
        try { cfg.validate(); check("configuração padrão válida", true); }
        catch (RuntimeException e) { check("configuração padrão válida", false); }
        try { CoreConfig bad = new CoreConfig(); bad.totalPins = 21; bad.validate(); check("limite de 20 pinos", false); }
        catch (IllegalArgumentException expected) { check("limite de 20 pinos", true); }

        Navigator nav = new Navigator(cfg, null);
        nav.reset(0L);
        check("inicia no pino configurado", nav.targetPin() == 1);
        Decision d = nav.step(new Navigator.Observation(true, false, false, false, false, 40, 0), 10L);
        check("detecta e planeja clique no pino atual", d.action == Decision.Action.CLICK_CURRENT_PIN && d.targetPin == 1);
        nav.step(new Navigator.Observation(true, true, true, true, false, 2, 0), 20L);
        d = nav.step(new Navigator.Observation(true, true, false, false, false, 2, 0), 30L);
        check("confirma chegada verde em dois quadros", d.action == Decision.Action.ADVANCE && nav.targetPin() == 2);

        CoreConfig reverse = new CoreConfig(); reverse.forward = false; reverse.firstPin = 5;
        Navigator rev = new Navigator(reverse, null); rev.reset(0L);
        check("inicia rota reversa no pino 5", rev.targetPin() == 5);

        File printDir = new File(args.length > 0 ? args[0] : "testdata/prints");
        File[] files = printDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".jpg") || name.toLowerCase().endsWith(".png"));
        if (files == null) {
            pend("inventário de prints", "diretório ausente: " + printDir);
        } else {
            int whole = 0, crops = 0;
            for (File f : files) {
                try {
                    BufferedImage img = ImageIO.read(f);
                    if (img == null) { pend("imagem " + f.getName(), "ImageIO não conseguiu ler"); continue; }
                    if (img.getWidth() < 1000) crops++; else whole++;
                } catch (Exception e) { pend("imagem " + f.getName(), e.getClass().getSimpleName()); }
            }
            check("inventário de imagens: 8 prints inteiros", whole == 8);
            check("inventário de imagens: 0 recortes em testdata/prints", crops == 0);
            check("quantidade de prints reconhecidos", whole == 8);
        }
        // Image-coordinate assertions intentionally remain pending until the fixtures
        // can be decoded and their components measured in this CLI environment.
        pend("associação dos 5 prints verdes aos pinos 1–5", "análise por componente RGB ainda não implementada");
        pend("localização dos pinos brancos nos 3 prints antigos", "validação por componente e tolerância de 3 px ainda não implementada");
        pend("replay de navegação com imagens reais", "replay não implementado");
        System.out.println("RESUMO: FALHAS=" + failures + " PENDENTES=" + pending);
        if (failures != 0 || pending != 0) System.exit(1);
    }
}
