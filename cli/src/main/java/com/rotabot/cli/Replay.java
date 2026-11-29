package com.rotabot.cli;

import com.rotabot.core.*;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.regex.*;

/**
 * Reproduz uma sessão gravada pelo app. Uso:
 *   java -cp out com.rotabot.cli.Replay <pasta_quadros> <pasta_icones> [alvoInicial=1]
 * A pasta tem meta.json {"screenW":2460,"screenH":1080,"originX":2086,"originY":145,"pinoInicio":1,"pinoFim":5}
 * e quadros PNG do RECORTE do minimapa chamados NNNNNN_<tMs>.png.
 */
public class Replay {
    static int num(String json, String chave, int padrao) {
        Matcher m = Pattern.compile("\"" + chave + "\"\\s*:\\s*(-?\\d+)").matcher(json);
        return m.find() ? Integer.parseInt(m.group(1)) : padrao;
    }

    public static void main(String[] a) throws Exception {
        File pasta = new File(a[0]), icones = new File(a[1]);
        String meta = new String(Files.readAllBytes(new File(pasta, "meta.json").toPath()));
        int sw = num(meta, "screenW", 2460), ox = num(meta, "originX", 2086), oy = num(meta, "originY", 145);
        int ini = num(meta, "pinoInicio", 1), fim = num(meta, "pinoFim", 5);
        int alvoInicial = a.length > 2 ? Integer.parseInt(a[2]) : ini;
        CoreConfig cfg = new CoreConfig();
        List<PinModel> modelos = new ArrayList<>();
        for (int i = ini; i <= fim; i++) {
            BufferedImage im = ImageIO.read(new File(icones, String.format("p%02d.png", i)));
            int[] p = new int[im.getWidth() * im.getHeight()]; im.getRGB(0, 0, im.getWidth(), im.getHeight(), p, 0, im.getWidth());
            modelos.add(new PinModel(i, p, im.getWidth(), im.getHeight(), cfg));
        }
        Navigator nav = new Navigator(cfg, modelos, alvoInicial - ini, m -> System.out.println("# " + m));
        File[] quadros = pasta.listFiles((d, n) -> n.matches("\\d+_\\d+\\.png"));
        Arrays.sort(quadros);
        System.out.println("frame,tMs,fase,alvo,tipo,motivo,clickX,clickY,dist,tolerancia,debug");
        for (File q : quadros) {
            String[] partes = q.getName().replace(".png", "").split("_");
            long t = Long.parseLong(partes[1]);
            BufferedImage im = ImageIO.read(q);
            int[] px = new int[im.getWidth() * im.getHeight()]; im.getRGB(0, 0, im.getWidth(), im.getHeight(), px, 0, im.getWidth());
            Decision d = nav.step(px, im.getWidth(), im.getHeight(), ox, oy, sw, t);
            System.out.printf(Locale.ROOT, "%s,%d,%s,%d,%s,%s,%.0f,%.0f,%.1f,%.1f,\"%s\"%n", partes[0], t, d.fase, d.alvoId, d.tipo, d.motivo, d.x, d.y, d.dist, d.tolerancia, d.debug);
        }
    }
}
