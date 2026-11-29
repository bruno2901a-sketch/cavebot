package com.rotabot.cli;

import com.rotabot.core.*;
import java.io.File;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;

/** Deterministic core tests and pixel-based fixture validation. */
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
    private static BufferedImage read(File f) throws Exception { return ImageIO.read(f); }
    private static boolean green(int rgb) {
        int r=(rgb>>>16)&255, g=(rgb>>>8)&255, b=rgb&255;
        return g>=225 && r<60 && b<60;
    }
    private static boolean white(int rgb) {
        int r=(rgb>>>16)&255, g=(rgb>>>8)&255, b=rgb&255;
        int mn=Math.min(r,Math.min(g,b)), mx=Math.max(r,Math.max(g,b));
        return mn>=190 && mx-mn<=45;
    }
    private static final class Component {
        int n,minX=Integer.MAX_VALUE,minY=Integer.MAX_VALUE,maxX=-1,maxY=-1;
        long sx,sy;
        void add(int x,int y){n++;sx+=x;sy+=y;minX=Math.min(minX,x);maxX=Math.max(maxX,x);minY=Math.min(minY,y);maxY=Math.max(maxY,y);}
        double cx(){return sx/(double)n;} double cy(){return sy/(double)n;}
        boolean pinLike(){int w=maxX-minX+1,h=maxY-minY+1;return n>=8&&w>=12&&w<=40&&h>=14&&h<=46;}
    }
    private static List<Component> greenComponents(BufferedImage im) {
        int w=im.getWidth(),h=im.getHeight();
        int x0=Math.max(0,2086),x1=Math.min(w-1,2450),y0=Math.max(0,145),y1=Math.min(h-1,664);
        boolean[] seen=new boolean[w*h]; int[] q=new int[w*h]; List<Component> out=new ArrayList<>();
        for(int y=y0;y<=y1;y++) for(int x=x0;x<=x1;x++){
            int start=y*w+x; if(seen[start]||!green(im.getRGB(x,y))) continue;
            int head=0,tail=0; q[tail++]=start; seen[start]=true; Component c=new Component();
            while(head<tail){int p=q[head++],px=p%w,py=p/w;c.add(px,py);
                for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){if(dx==0&&dy==0)continue;
                    int nx=px+dx,ny=py+dy;if(nx<x0||nx>x1||ny<y0||ny>y1)continue;
                    int ni=ny*w+nx;if(!seen[ni]&&green(im.getRGB(nx,ny))){seen[ni]=true;q[tail++]=ni;}
                }
            }
            if(c.pinLike())out.add(c);
        }
        return out;
    }
    private static int whiteCountNear(BufferedImage im,int x,int y) {
        int count=0;
        for(int yy=Math.max(0,y-3);yy<=Math.min(im.getHeight()-1,y+3);yy++)
            for(int xx=Math.max(0,x-3);xx<=Math.min(im.getWidth()-1,x+3);xx++)
                if(white(im.getRGB(xx,yy))) count++;
        return count;
    }
    private static File find(File dir,String name){return new File(dir,name);}
    public static void main(String[] args) {
        CoreConfig cfg=new CoreConfig();
        try{cfg.validate();check("configuração padrão válida",true);}catch(RuntimeException e){check("configuração padrão válida",false);}
        try{CoreConfig bad=new CoreConfig();bad.totalPins=21;bad.validate();check("limite de 20 pinos",false);}catch(IllegalArgumentException e){check("limite de 20 pinos",true);}
        Navigator nav=new Navigator(cfg,null);nav.reset(0L);
        check("inicia no pino configurado",nav.targetPin()==1);
        Decision d=nav.step(new Navigator.Observation(true,false,false,false,false,40,0),10L);
        check("detecta e planeja clique no pino atual",d.action==Decision.Action.CLICK_CURRENT_PIN&&d.targetPin==1);
        nav.step(new Navigator.Observation(true,true,true,true,false,2,0),20L);
        d=nav.step(new Navigator.Observation(true,true,false,false,false,2,0),30L);
        check("confirma chegada verde em dois quadros",d.action==Decision.Action.ADVANCE&&nav.targetPin()==2);
        CoreConfig reverse=new CoreConfig();reverse.forward=false;reverse.firstPin=5;
        Navigator rev=new Navigator(reverse,null);rev.reset(0L);
        check("inicia rota reversa no pino 5",rev.targetPin()==5);

        File printDir=new File("testdata/prints"), iconDir=new File("testdata/icones");
        String[] greenFiles={
            "Screenshot_2026-11-18-16-48-40-980_com.otponline.jpg",
            "Screenshot_2026-11-18-16-48-50-818_com.otponline.jpg",
            "Screenshot_2026-11-18-16-48-56-109_com.otponline.jpg",
            "Screenshot_2026-11-18-16-49-02-069_com.otponline.jpg",
            "Screenshot_2026-11-18-16-49-11-531_com.otponline.jpg"};
        int[][] greenTargets={{2238,388,3},{2298,433,2},{2414,272,1},{2214,168,5},{2155,300,4}};
        Set<Integer> matchedPins=new HashSet<>();
        int whole=0,crops=0;
        File[] all=printDir.listFiles((dir,n)->n.toLowerCase().endsWith(".jpg")||n.toLowerCase().endsWith(".png"));
        if(all==null) pend("inventário de prints","diretório testdata/prints ausente");
        else {
            for(File f:all) try{
                BufferedImage im=read(f);
                if(im==null){pend("leitura "+f.getName(),"ImageIO retornou null");continue;}
                if(im.getWidth()<1000){crops++;System.out.println("RECORTE - "+f.getName()+" "+im.getWidth()+"x"+im.getHeight());}
                else {whole++;System.out.println("PRINT INTEIRO - "+f.getName()+" "+im.getWidth()+"x"+im.getHeight());}
            }catch(Exception e){pend("leitura "+f.getName(),e.getClass().getSimpleName());}
            check("8 imagens inteiras em testdata/prints",whole==8);
            check("nenhum recorte misturado em testdata/prints",crops==0);
        }
        int greenOk=0;
        for(String fileName:greenFiles){
            File f=find(printDir,fileName);
            try{
                BufferedImage im=read(f);
                if(im==null||im.getWidth()!=2460||im.getHeight()!=1080){pend("print verde "+fileName,"dimensão ausente ou diferente de 2460x1080");continue;}
                List<Component> cs=greenComponents(im); Component best=null; int bestPin=0; double bestD=Double.MAX_VALUE;
                for(Component cc:cs) System.out.println("COMPONENTE VERDE - "+fileName+" centro=("+String.format("%.2f",cc.cx())+","+String.format("%.2f",cc.cy())+") pixels="+cc.n+" bbox="+(cc.maxX-cc.minX+1)+"x"+(cc.maxY-cc.minY+1));
                for(Component c:cs) for(int k=0;k<greenTargets.length;k++){
                    double dist=Math.hypot(c.cx()-greenTargets[k][0],c.cy()-greenTargets[k][1]);
                    if(dist<bestD){bestD=dist;best=c;bestPin=greenTargets[k][2];}
                }
                boolean ok=best!=null&&bestD<=3.0&&!matchedPins.contains(bestPin);
                check("associação por conteúdo "+fileName+" => pino "+bestPin,ok);
                if(ok){greenOk++;matchedPins.add(bestPin);System.out.println("ASSOCIAÇÃO VERDE - "+f.getName()+" => pino "+bestPin+" centro detectado ("+String.format("%.2f",best.cx())+","+String.format("%.2f",best.cy())+")");}
            }catch(Exception e){pend("print verde "+fileName,e.getClass().getSimpleName());}
        }
        check("5 pinos verdes distintos identificados",greenOk==5&&matchedPins.size()==5);

        String old17="Screenshot_2026-11-17-16-08-28-533_com.otponline.jpg";
        String old19="Screenshot_2026-11-19-15-38-38-231_com.otponline.jpg";
        String old26="Screenshot_2026-11-26-22-52-53-472_com.otponline.jpg";
        String[] oldFiles={old17,old19,old26};
        int[][][] expected={
            {{195,227},{307,283},{263,379},{39,379},{87,275}},
            {{333,325},{251,429},{167,367},{229,257}},
            {{121,57},{149,119},{175,213},{233,279},{311,333}}
        };
        String[] labels={"17/11","19/11","26/11"};
        int[][] pinIds={{1,2,3,4,5},{1,2,3,5},{1,2,3,4,5}};
        for(int i=0;i<oldFiles.length;i++){
            try{
                BufferedImage im=read(find(printDir,oldFiles[i]));
                if(im==null){pend("print antigo "+labels[i],"arquivo ausente ou ilegível");continue;}
                int found=0;
                for(int p=0;p<expected[i].length;p++){
                    int x=expected[i][p][0],y=expected[i][p][1];int abs=whiteCountNear(im,x,y),rel=whiteCountNear(im,x+2086,y+145);boolean ok=Math.max(abs,rel)>=1;System.out.println("PIXEL BRANCO - "+labels[i]+" pino "+pinIds[i][p]+" abs="+abs+" minimapa="+rel);
                    check("pino branco "+pinIds[i][p]+" no print "+labels[i]+" em ("+x+","+y+")",ok);
                    if(ok)found++;
                }
                System.out.println("RESULTADO PRINT ANTIGO - "+labels[i]+": "+found+"/"+expected[i].length+" posições localizadas");
            }catch(Exception e){pend("print antigo "+labels[i],e.getClass().getSimpleName());}
        }
        File[] icons=iconDir.listFiles((dir,n)->n.matches("p\\d{2}\\.png"));
        if(icons==null) pend("inventário de ícones","diretório testdata/icones ausente");
        else {
            int iconCrops=0;
            for(File f:icons)try{BufferedImage im=read(f);if(im!=null&&im.getWidth()<1000)iconCrops++;else check("ícone recortado "+f.getName(),false);}
                catch(Exception e){pend("ícone "+f.getName(),e.getClass().getSimpleName());}
            check("20 recortes de ícones",icons.length==20&&iconCrops==20);
            System.out.println("INVENTÁRIO - imagens inteiras="+whole+", recortes de ícones="+iconCrops);
        }
        System.out.println("RESUMO: FALHAS="+failures+" PENDENTES="+pending);
        if(failures!=0||pending!=0)System.exit(1);
    }
}
