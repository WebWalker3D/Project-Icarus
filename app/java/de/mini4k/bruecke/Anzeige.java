package de.mini4k.bruecke;

import android.graphics.*;
import android.view.View;
import java.util.Locale;

/** Zeichnet Statusleiste (oben), Flugdaten mit Radar und, nur am Handy, die Kamerawerte unten rechts. Unbekannte oder veraltete Werte erscheinen als "–".
 *  Groessen am Handy nach DJI Fly (Abbildung im Handbuch der Mini 4K, ausgemessen): H und D 18, Tempo 14,5, ganzer Block 146 x 31 Punkte. */
final class Anzeige extends View {
    static final int WEISS=0xffffffff, LEISE=0xffb4bcc6, HELL=0xffe6ebef, GUT=0xff35d07f, WARN=0xffffb52e, SCHLECHT=0xffff4d55, BLAU=0xff3fa9ff;
    static final int LEISTE=0, DATEN=1, KAMERA=2; private final MainActivity m; private final int art; private final boolean klein; private final float d;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface fett=Schrift.FETT, normal=Schrift.NORMAL!=null?Schrift.NORMAL:Typeface.create("sans-serif",0);
    Anzeige(MainActivity m,int art){ super(m); setDefaultFocusHighlightEnabled(false); this.m=m; this.art=art; klein=m.flach(); d=getResources().getDisplayMetrics().density*(klein&&art==LEISTE?0.9f:1); if(klein) p.setFontFeatureSettings("tnum"); }

    @Override protected void onDraw(Canvas c){ p.setShader(null); if(art==LEISTE){ if(klein) p.setShadowLayer(2.5f*d,0,0,0xcc000000); leiste(c); p.clearShadowLayer(); } else if(art==KAMERA) kamera(c); else if(klein) datenKlein(c); else daten(c); }
    private float t(Canvas c,String s,float x,float y,float gr,int col,Typeface f,Paint.Align a){ p.setStyle(Paint.Style.FILL); p.setTypeface(f); p.setTextSize(gr*d); p.setColor(col); p.setTextAlign(a); c.drawText(s,x,y,p); return p.measureText(s); }
    static int stufe(int v,int warn,int rot){ return v<0?LEISE:v<rot?SCHLECHT:v<warn?WARN:WEISS; }

    /** Zustand fuer die Pille links oben: Text und Farbe. */
    private int zFarbe; private String zustand(){
        zFarbe=SCHLECHT; if(!m.linkAuf) return "Controller getrennt"; if(!m.frisch(m.osdMs)) return "Drohne nicht verbunden";
        if(m.frisch(m.akkuMs)&&m.akku<20) return "Akku fast leer"; zFarbe=WARN;
        if(!m.motoren){ if(m.startFail!=0) return "Start gesperrt"; if(m.sats<8) return "Bereit · schwaches GPS"; if(m.gesperrt()) return "Nicht freigegeben: 30 m hoch, 50 m weit"; zFarbe=GUT; return m.scharf?"Startbereit":"Bereit"; }
        if(m.modus==12||m.modus==33) return "Landung"; if(m.modus==15) return "Rückkehr zum Startpunkt"; if(m.sats<8) return "Im Flug · schwaches GPS"; if(m.akku<30&&m.frisch(m.akkuMs)) return "Im Flug · Akku niedrig";
        boolean zu=m.gesperrt(), selbst=m.sicht.programm!=null||m.flieger.fliegt; if(zu&&!selbst&&m.modus!=10&&m.modus!=11&&m.modus!=41) return (m.modus==17?"V-Stick":"Im Flug")+" · nicht freigegeben";
        zFarbe=GUT; switch(m.modus){ case 17: if(m.sicht.programm!=null){ Flieger.Programm q=m.sicht.programm; return q instanceof Verfolger?"Folgt: "+Sicht.name(q):Sicht.name(q); } return m.flieger.fliegt?(m.flieger.erreicht>0?"Mission "+m.flieger.erreicht+" von "+m.missionZahl():m.flieger.runden>0?"Kreis, Runde "+(m.flieger.runden+1):"Mission läuft"):"Im Flug · V-Stick"; case 10: case 11: case 41: return "Startet"; default: return "Im Flug"; } }

    private void leiste(Canvas c){
        float w=getWidth(), h=getHeight(), y=h/2; String z=Sprache.t(zustand());
        p.setTypeface(fett); p.setTextSize(15*d); float zw=p.measureText(z), zg=15*Math.min(1,(w-(klein?350:400)*d)/zw); zw*=zg/15;       // lange Meldungen in anderen Sprachen schrumpfen
        if(klein){ boolean gut=zFarbe==GUT; p.setStyle(Paint.Style.FILL); p.setColor(gut?GUT:zFarbe==SCHLECHT?0xffe0303a:zFarbe); if(gut) c.drawCircle(24*d,y,4*d,p); else c.drawRoundRect(14*d,y-13*d,zw+38*d,y+13*d,13*d,13*d,p); if(zFarbe==WARN) p.clearShadowLayer(); t(c,z,(gut?34:26)*d,y+5.2f*d,zg,zFarbe==WARN?0xff201400:WEISS,fett,Paint.Align.LEFT); p.setShadowLayer(2.5f*d,0,0,0xcc000000); zw-=(gut?44:40)*d; }
        else { p.setStyle(Paint.Style.FILL); p.setShader(new LinearGradient(0,0,zw+90*d,0,(zFarbe&0xffffff)|0xb0000000,zFarbe&0xffffff,Shader.TileMode.CLAMP)); c.drawRect(0,0,zw+90*d,h,p); p.setShader(null);
        t(c,z,18*d,y+5.4f*d,zg,WEISS,fett,Paint.Align.LEFT); }
        String tm=Sprache.t(m.tempo.name+(m.berg?" · Berg":"")); float tx=zw+100*d; p.setTextSize(13*d); float tw=p.measureText(tm);

        // rechts, von rechts nach links
        float x=w-8*d; boolean o=m.frisch(m.osdMs);
        int a=m.frisch(m.akkuMs)?m.akku:-1, col=stufe(a,30,20); if(col==WEISS) col=GUT; float r=16*d; x-=r;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.8f*d); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(0x40ffffff); c.drawCircle(x,y,r,p);
        if(a>0){ p.setColor(col); c.drawArc(x-r,y-r,x+r,y+r,-90,3.6f*Math.min(a,100),false,p); }
        t(c,a<0?"–":""+a,x,y+4.3f*d,12.5f,WEISS,fett,Paint.Align.CENTER); x-=r+(klein?8:20)*d; if(klein){ if(a>0&&m.motoren) x-=t(c,Math.round(Reserve.minuten(a,Math.max(0,m.entfernung()),m.hoehe))+" min",x,y+4.8f*d,14,WEISS,fett,Paint.Align.RIGHT); x-=16*d; }
        int s=o?m.sats:-1, sc=stufe(s,10,8); x-=t(c,s<0?"–":""+s,x,y+4.8f*d,14,sc,fett,Paint.Align.RIGHT)+14*d; satellit(c,x,y,sc); x-=30*d;
        int b=m.frisch(m.funkAbMs)?m.funkAb:-1; balken(c,x-14*d,y,b); x-=20*d; x-=t(c,"HD",x,y+4.6f*d,13,stufe(b,60,35),fett,Paint.Align.RIGHT)+20*d;
        int f=m.frisch(m.funkAufMs)?m.funkAuf:-1; balken(c,x-14*d,y,f); x-=30*d; Symbol.male(c,p,Symbol.FUNK,x,y,19*d,stufe(f,60,35)); x-=11*d;
        int rc=m.frisch(m.rcAkkuMs)?m.rcAkku:-1; x-=5*d; x-=t(c,rc<0?"–":Sprache.z(rc+" %"),x,y+4.4f*d,12.5f,stufe(rc,25,12),normal,Paint.Align.RIGHT)+20*d;
        if(m.live.an()){ String l="LIVE "+m.live.zuschauer(); p.setTypeface(fett); p.setTextSize(12*d); float lw=p.measureText(l); p.setStyle(Paint.Style.FILL); p.setColor(0xffe0303a); c.drawRoundRect(x-lw-14*d,y-11*d,x,y+11*d,5*d,5*d,p); t(c,l,x-7*d,y+4.2f*d,12,WEISS,fett,Paint.Align.RIGHT); x-=lw+22*d; }
        if(tx+tw+9*d<x){ p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f*d); p.setColor(0x80ffffff); c.drawRoundRect(tx-9*d,y-12*d,tx+tw+9*d,y+12*d,12*d,12*d,p); t(c,tm,tx,y+4.6f*d,13,WEISS,fett,Paint.Align.LEFT); }
        float l=tx+tw+24*d; if(!klein) for(int i=0;i<2;i++){ String k=Sprache.z(m.kamera.zeile(m.kameraModus==1,i==1)); p.setTypeface(fett); p.setTextSize(12.5f*d); if(!k.isEmpty()&&l+p.measureText(k)<x){ t(c,k,(l+x)/2,y+4.4f*d,12.5f,HELL,fett,Paint.Align.CENTER); break; } }
    }
    private void balken(Canvas c,float x,float y,int v){ int n=v<0?0:Math.min(4,(v+15)/25); int col=stufe(v,60,35); p.setStyle(Paint.Style.FILL);
        for(int i=0;i<4;i++){ p.setColor(i<n?col:0x4dffffff); float h=(4+i*3.2f)*d; c.drawRoundRect(x+i*4.2f*d,y+7*d-h,x+i*4.2f*d+2.8f*d,y+7*d,d,d,p); } }
    private void satellit(Canvas c,float x,float y,int col){ c.save(); c.rotate(-45,x,y); p.setStyle(Paint.Style.FILL); p.setColor(col);
        c.drawRoundRect(x-2.6f*d,y-3.6f*d,x+2.6f*d,y+3.6f*d,d,d,p); c.drawRect(x-9.5f*d,y-2.7f*d,x-4*d,y+2.7f*d,p); c.drawRect(x+4*d,y-2.7f*d,x+9.5f*d,y+2.7f*d,p); c.restore(); }

    // ---- Flugdaten: Radar (Norden oben) und zwei Zeilen wie bei Kamera-Apps ueblich: H/steigen, D/Tempo ----
    private void daten(Canvas c){
        boolean o=m.frisch(m.osdMs); float h=getHeight(), r=h/2-2*d, x=r+2*d, y=h/2; double e=m.entfernung();
        if(!m.karteSichtbar) radar(c,x,y,r,o); float tx=x+r+18*d;
        p.setShadowLayer(4*d,0,0,0xd9000000);
        zeile(c,tx,y-9*d,"H",o?String.format(Locale.GERMANY,"%.1f",m.hoehe):"–","m",o?String.format(Locale.GERMANY,"%.1f",Math.abs(m.vRunter)):"–",o&&Math.abs(m.vRunter)>=0.1?(m.vRunter<0?1:-1):0);
        zeile(c,tx,y+30*d,"D",e<0?"–":e<1000?""+Math.round(e):String.format(Locale.GERMANY,"%.2f",e/1000),e<1000?"m":"km",o?String.format(Locale.GERMANY,"%.1f",Math.hypot(m.vNord,m.vOst)):"–",0);
        p.clearShadowLayer();
    }
    // ---- Handy: wie in DJI Fly unten links neben der Karte, unten H und D, darueber klein das Tempo ----
    private void datenKlein(Canvas c){
        boolean o=m.frisch(m.osdMs); float h=getHeight(), r=h/2-d; double e=m.entfernung(); if(!m.karteSichtbar||m.minikarte.gross) radar(c,r+d,h/2,r,o);
        float x=h+9*d, b=spalte(c,x,h,"H",o?String.format(Locale.GERMANY,"%.1f",m.hoehe):"–","m",o?String.format(Locale.GERMANY,"%.1f",Math.abs(m.vRunter)):"–",o&&Math.abs(m.vRunter)>=0.1?(m.vRunter<0?1:-1):0);
        spalte(c,Math.max(b+10*d,x+88*d),h,"D",e<0?"–":e<1000?""+Math.round(e):String.format(Locale.GERMANY,"%.2f",e/1000),e<1000?"m":"km",o?String.format(Locale.GERMANY,"%.1f",Math.hypot(m.vNord,m.vOst)):"–",0);
    }
    private float spalte(Canvas c,float x,float h,String n,String v,String e,String t,int pfeil){ v=Sprache.z(v); t=Sprache.z(t); float y=h-4*d, a=x+k(c,n,x,y,17,HELL,Paint.Align.LEFT)+5*d, b=a+k(c,v,a,y,18,WEISS,Paint.Align.LEFT); b+=k(c," "+e,b,y,14,HELL,Paint.Align.LEFT);
        float y2=y-21*d, q=a+k(c,t,a,y2,14.5f,WEISS,Paint.Align.LEFT); q+=k(c," m/s",q,y2,11.5f,HELL,Paint.Align.LEFT); if(pfeil!=0) q+=k(c,pfeil>0?" ↑":" ↓",q,y2,13,pfeil>0?GUT:WARN,Paint.Align.LEFT); return Math.max(b,q); }
    /** Kleine Schrift ueber hellem Bild: dunkle Kontur statt weichem Schatten. */
    private float k(Canvas c,String s,float x,float y,float gr,int col,Paint.Align a){ p.setTypeface(fett); p.setTextSize(gr*d); p.setTextAlign(a); p.setStyle(Paint.Style.STROKE); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeWidth(2.6f*d); p.setColor(0x8c000000); c.drawText(s,x,y,p); p.setStyle(Paint.Style.FILL); p.setColor(col); c.drawText(s,x,y,p); return p.measureText(s); }
    /** Kamerawerte von rechts nach links; was nicht mehr passt, faellt links weg. */
    private void kamera(Canvas c){ float x=getWidth()-d, y=getHeight()-4*d; String[][] f=m.kamera.felder(m.kameraModus==1); int n=f.length; for(int i=n-1;i>=-1;i--){ String a=Sprache.t(i<0?"Speicher":f[i][0]), b=Sprache.t(i<0?(m.karteFrei>0?String.format(Locale.GERMANY,"%.1f GB",m.karteFrei/1000.0):""):f[i][1]); if(b.isEmpty()) continue;
            p.setTypeface(fett); p.setTextSize(11.5f*d); float w=p.measureText(a); p.setTextSize(15*d); w=Math.max(w,p.measureText(b)); if(x-w<d) return; k(c,a,x-w,y-20*d,11.5f,HELL,Paint.Align.LEFT); k(c,b,x-w,y,15,WEISS,Paint.Align.LEFT); x-=w+13*d; } }
    private void zeile(Canvas c,float x,float y,String n,String v,String e,String t,int pfeil){ v=Sprache.z(v); t=Sprache.z(t);
        t(c,n,x,y,15,HELL,fett,Paint.Align.LEFT); float a=x+22*d; a+=t(c,v,a,y,26,WEISS,fett,Paint.Align.LEFT); t(c," "+e,a,y,14,HELL,normal,Paint.Align.LEFT);
        float b=x+130*d; b+=t(c,t,b,y,19,WEISS,fett,Paint.Align.LEFT); b+=t(c," m/s",b,y,12,HELL,normal,Paint.Align.LEFT);
        if(pfeil!=0) t(c,pfeil>0?"↑":"↓",b+5*d,y,16,pfeil>0?GUT:WARN,fett,Paint.Align.LEFT); }
    private void radar(Canvas c,float x,float y,float r,boolean o){ boolean mini=r<45*d; float g=mini?0.78f:1;
        p.setStyle(Paint.Style.FILL); p.setColor(0x99080b0f); c.drawCircle(x,y,r,p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(0x33ffffff); c.drawCircle(x,y,r*.5f,p); p.setColor(0x73ffffff); c.drawCircle(x,y,r,p);
        t(c,"N",x,y-r+(mini?10:12)*d,mini?9:10.5f,SCHLECHT,fett,Paint.Align.CENTER);
        boolean ort=o&&m.sats>=6&&(m.lat!=0||m.lon!=0); double[][] w=m.missionPunkte; float px=x,py=y;
        if(ort){                                                              // Drohne in der Mitte, Massstab so, dass Startpunkt und Mission hineinpassen
            double weit=20; double[] hm=m.heimOk&&(m.heimLat!=0||m.heimLon!=0)?meter(m.heimLat,m.heimLon):null; if(hm!=null) weit=Math.max(weit,Math.hypot(hm[0],hm[1]));
            if(w!=null&&w.length>0&&Math.hypot(meter(w[0][0],w[0][1])[0],meter(w[0][0],w[0][1])[1])<3000) for(double[] q:w){ double[] k=meter(q[0],q[1]); weit=Math.max(weit,Math.hypot(k[0],k[1])); } else w=null;
            double f=(r-(mini?8:15)*d)/weit;
            if(w!=null){ Path q=new Path(); for(int i=0;i<w.length;i++){ double[] k=meter(w[i][0],w[i][1]); float a=(float)(x+k[0]*f),b=(float)(y-k[1]*f); if(i==0) q.moveTo(a,b); else q.lineTo(a,b); } p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f*d); p.setColor(BLAU); c.drawPath(q,p); }
            if(hm!=null){ float a=(float)(x+hm[0]*f),b=(float)(y-hm[1]*f); p.setStyle(Paint.Style.FILL); p.setColor(WARN); c.drawCircle(a,b,7*g*d,p); t(c,"H",a,b+3.6f*g*d,10*g,0xff201400,fett,Paint.Align.CENTER); }
            if(!mini) t(c,Sprache.z(weit<1000?Math.round(weit)+" m":String.format(Locale.GERMANY,"%.1f km",weit/1000)),x,y+r-6*d,9.5f,LEISE,normal,Paint.Align.CENTER);
        }
        if(o&&!Double.isNaN(m.kurs)){ c.save(); c.rotate((float)m.kurs,px,py); c.scale(g,g,px,py); Path q=new Path(); q.moveTo(px,py-11*d); q.lineTo(px+7*d,py+8*d); q.lineTo(px,py+4*d); q.lineTo(px-7*d,py+8*d); q.close(); p.setStyle(Paint.Style.FILL); p.setColor(GUT); c.drawPath(q,p); c.restore(); }
    }
    /** Lage relativ zur Drohne in Metern (Ost, Nord). */
    private double[] meter(double la,double lo){ return new double[]{(lo-m.lon)*111320*Math.cos(Math.toRadians(m.lat)),(la-m.lat)*110540}; }
}
