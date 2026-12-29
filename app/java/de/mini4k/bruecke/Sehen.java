package de.mini4k.bruecke;

import java.util.List;

/** Bildauswertung: Erkennung, Zuordnung, Bildvergleich. Bekommt Bilder als Zahlenfeld und meldet das Ziel an den Verfolger. Laeuft in einem eigenen Thread; niemand wartet darauf. */
final class Sehen {
    final Spuren spuren=new Spuren(); final Zielort lage=new Zielort(); final Nachfuehrer nach=new Nachfuehrer(); private final Erkenner erk; private final Werte e;
    volatile Verfolger verfolger; /** Zeit je Bild und je Erkennung in ms (gleitend), Bilder je Sekunde */ volatile double msBild=0, msErk=0, jeSek=0; volatile long letztesBild=0; volatile int gezaehlt=0;
    private double kursAlt=Double.NaN, neigAlt=Double.NaN; private int takt=0, ohneErk=0; private long erkannt=0, alt=0; private float[] wunsch; private int wunschArt=0; private boolean[] arten=new boolean[4]; private Spuren.Spur nachVon; float[] lupe=null; /** Suchflug: ganze Flaeche genau ansehen */ volatile boolean suchen=false; /** Geraet heiss: seltener erkennen, dazwischen nur Bildvergleich */ volatile boolean schone=false; private int pause(){ return (msErk<160?1:2)+(schone?1:0); } /** Kommt mit dem naechsten Bild eine Erkennung? (nur fuer die Simulation der Rechenzeit) */ boolean gleichErkennung(){ return msErk<50&&!schone||ohneErk>=pause()||spuren.zustand()==Spuren.KEIN||spuren.zustand()==Spuren.VERLOREN; } volatile List<Fund> funde=new java.util.ArrayList<>();
    Sehen(Erkenner erk,Werte e){ this.erk=erk; this.e=e; }

    /** Tippen oder Rahmen aufziehen: wird mit dem naechsten Bild ausgefuehrt. w=0: Tippen. */
    synchronized void waehle(float x,float y,float w,float h){ wunsch=new float[]{x,y,w,h}; }
    synchronized void loese(){ wunsch=null; spuren.loese(); nach.an=false; }
    volatile String antwort; /* Ergebnis der letzten Auswahl fuer die Anzeige */

    /** Ein Bild auswerten. t = Ankunft in der App in ms. */
    void bild(int[] px,int bw,int bh,long t) throws Exception {
        long t0=System.nanoTime(); arten[0]=e.an("personen"); arten[1]=e.an("raeder"); arten[2]=e.an("autos"); arten[3]=e.an("tiere"); spuren.schwelle=(float)(e.g("schwelle")/100); spuren.aehnlich=(float)(e.g("aehnlich")/100); spuren.suchMs=(long)(e.g("suchzeit")*1000)+(e.g("verlust")==1?10000:0); lage.tx=Math.tan(Math.toRadians(e.g("bildwinkel")/2));
        Verfolger v=verfolger; double[] o=lage.zu((t-e.g("verzug"))/1000.0-(v==null?0:v.ort.nach)); float dx=0, dy=0; if(o!=null){ if(!Double.isNaN(kursAlt)){ dx=(float)(-Math.toRadians(Flieger.diff(o[4],kursAlt))/(2*lage.tx)); dy=(float)(-Math.toRadians(o[5]-neigAlt)/(2*lage.ty())); } kursAlt=o[4]; neigAlt=o[5]; }
        if(v!=null){ v.lebenszeichen(t); if(spuren.zustand()==Spuren.SUCHT){ float[] h=v.erwartet(t); if(h!=null) spuren.hinweis(h[0],h[1],v.erwarteteHoehe(t)); } }
        // ---- Erkennung: ganzes Bild und Lupe ums Ziel im Wechsel ----
        int z=spuren.zustand(); Spuren.Spur ziel=spuren.ziel(); boolean frei=spuren.zielArt()==Fund.FREI, erkenne=z==Spuren.KEIN||z==Spuren.VERLOREN||msErk<50&&!schone||ohneErk>=pause()||wunsch!=null; float[] teil=null;
        if(erkenne){ ohneErk=0; takt++; float gr=0,mx=0,my=0; if(wunsch==null&&!frei&&takt%3!=0){ if(ziel!=null){ mx=ziel.x+dx; my=ziel.y+dy; gr=ziel.h; } else if(z==Spuren.SUCHT){ float[] w=spuren.erwartet(); if(w[0]>-0.1f&&w[0]<1.1f&&w[1]>-0.1f&&w[1]<1.1f){ mx=w[0]; my=w[1]; gr=w[3]*1.6f; } } }
            if(gr==0&&wunsch==null&&!frei&&takt%3!=0&&(z==Spuren.KEIN||z==Spuren.VERLOREN||z==Spuren.UNSICHER||suchen)) teil=new float[]{takt%3==1?0:0.42f,0.18f,0.58f,0.635f};       // ohne Ziel: Bildhaelften doppelt so gross ansehen, damit auch kleine Objekte gefunden werden
            if(gr>0&&!suchen){ float a=Math.max(0.32f,Math.min(1,gr*3.6f)), b=Math.min(1,a*1.094f); if(a<0.85f) teil=new float[]{Math.max(0,Math.min(1-a,mx-a/2)),Math.max(0,Math.min(1-b,my-b/2)),a,b}; }
            List<Fund> f=erk.finde(px,bw,bh,teil,Math.min(0.2f,spuren.schwelle*0.6f),arten); msErk+=(erk.letzteMs-msErk)*0.15;
            if(teil!=null){ final float[] q=teil; f.removeIf(g->q[0]>0.001f&&g.x-g.w/2<q[0]+0.006f||q[1]>0.001f&&g.y-g.h/2<q[1]+0.008f||q[0]+q[2]<0.999f&&g.x+g.w/2>q[0]+q[2]-0.006f||q[1]+q[3]<0.999f&&g.y+g.h/2>q[1]+q[3]-0.008f); }       // am Rand der Lupe angeschnitten: zaehlt nicht
            spuren.neu(f,t,dx,dy,teil); funde=f; gezaehlt++; } else { ohneErk++; spuren.schiebe(t,dx,dy); }
        lupe=teil;
        // ---- Auswahl ----
        float[] w; synchronized(this){ w=wunsch; wunsch=null; } if(w!=null){ Spuren.Spur s; if(w[2]<=0) s=spuren.waehle(w[0],w[1]); else s=spuren.waehle(w[0]+w[2]/2,w[1]+w[3]/2,w[2],w[3],Erkenner.farben(px,bw,bh,w[0]+w[2]/2,w[1]+w[3]/2,w[2],w[3]),t); if(s!=null){ nach.start(px,bw,bh,s.x,s.y,s.w,s.h); nachVon=s; antwort=Fund.NAME[s.art]+" "+s.nr+" ausgewählt"; if(v!=null) v.neuesZiel(s.art); } else antwort="Hier ist nichts erkannt. Rahmen um das Objekt ziehen."; }
        // ---- Bildvergleich ----
        ziel=spuren.ziel(); z=spuren.zustand(); boolean gesehen=ziel!=null&&ziel.gesehen==t&&erkenne&&ziel.art!=Fund.FREI, gehalten=false;
        if(ziel!=null&&z==Spuren.VERFOLGT){
            if(nachVon!=ziel){ nach.an=false; nachVon=ziel; }
            if(gesehen){ erkannt=t; if(!nach.an) nach.start(px,bw,bh,ziel.x,ziel.y,ziel.w,ziel.h); else { nach.setze(ziel.x,ziel.y,ziel.w,ziel.h); if(takt%2==0) nach.lerne(px,bw,bh,0.12f); } }
            else if(nach.an&&w==null){ boolean ok=nach.folge(px,bw,bh,ziel.x,ziel.y,ziel.art==Fund.FREI); if(ok){ float[] m=Erkenner.farben(px,bw,bh,nach.x,nach.y,nach.w,nach.h); float ab=spuren.zuModell(m); ok=ab<spuren.aehnlich+(ziel.art==Fund.FREI?0.1f:0.05f)&&(ziel.art==Fund.FREI||t-erkannt<(ziel.art==Fund.TIER&&nach.psr>8?3000:1200)); if(ok&&ziel.art==Fund.FREI&&nach.psr>9) { nach.lerne(px,bw,bh,0.05f); spuren.lerneFrei(m); } }
                spuren.nachgefuehrt(nach.x,nach.y,nach.w,nach.h,t,ok); gehalten=ok; } }
        else if(z==Spuren.SUCHT&&spuren.zielArt()==Fund.FREI&&nach.an){ float[] q=spuren.erwartet(); if(nach.folge(px,bw,bh,Math.max(0,Math.min(1,q[0])),Math.max(0,Math.min(1,q[1])),false)&&nach.psr>9.5f){ float[] m=Erkenner.farben(px,bw,bh,nach.x,nach.y,nach.w,nach.h); spuren.freiZurueck(nach.x,nach.y,nach.w,nach.h,m,t); nachVon=spuren.ziel(); } }
        // ---- Melden ----
        ziel=spuren.ziel(); z=spuren.zustand(); if(v!=null){ if(z==Spuren.VERFOLGT&&ziel!=null&&(ziel.gesehen==t||gehalten)) v.bild(t,Spuren.VERFOLGT,ziel.x,ziel.y,ziel.w,ziel.h); else if(z!=Spuren.VERFOLGT) v.bild(t,z,0,0,0,0); }
        double ms=(System.nanoTime()-t0)/1e6; msBild+=(ms-msBild)*0.1; if(alt>0&&t>alt) jeSek+=(1000.0/(t-alt)-jeSek)*0.1; alt=t; letztesBild=t; }
}
