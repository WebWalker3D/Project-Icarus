package de.mini4k.bruecke;

import java.util.ArrayList;
import java.util.List;

/** Haelt erkannte Objekte ueber die Bilder hinweg auseinander (feste Nummern) und fuehrt das gewaehlte Ziel.
 *  Regel fuer das Ziel: Nach einer Verdeckung wird es nur uebernommen, wenn Aussehen, Groesse und Ort eindeutig passen. Sonst UNSICHER, und der Nutzer tippt es neu an. */
final class Spuren {
    static final int KEIN=0, VERFOLGT=1, UNSICHER=2, SUCHT=3, VERLOREN=4;
    static final String[] ZUSTAND={"kein Ziel","verfolgt","unsicher","sucht","verloren"};
    static final class Spur { int nr,art,treffer; float x,y,w,h,vx,vy,guete; long gesehen,seit; float[] merkmal,letztes; Fund fund; /* letzter Fund */ boolean neben; /* war neben dem Ziel zu sehen, ist also jemand anderes */
        boolean fest(){ return treffer>=3; } }

    private final List<Spur> alle=new ArrayList<>(); private int naechste=1; private long zeit=0;
    private long halte=0; /* bis dahin hat der Bildvergleich das Ziel gehalten */ private Spur ziel; private float[] modell; private int zustand=KEIN, zielArt=-1, fremd=0, ohne=0; private long weg=0, eng=0; private boolean verdeckt=false; /* waehrend der Begegnung war nicht jeder einzeln zu sehen */ private float zx,zy,zw,zh,zvx,zvy; private int kandNr=-1, kandZahl=0;
    /** Erlaubte Abweichung des Aussehens beim Wiederfinden, 0..1. */
    float aehnlich=0.35f; /** Schwaechere Funde verlaengern nur bekannte Spuren, neue legen sie nicht an. */ float schwelle=0f; long suchMs=25000; volatile String meldung;

    synchronized int zustand(){ return zustand; }
    synchronized Spur ziel(){ return ziel; }
    /** Wie sehr weicht dieses Objekt vom Aussehen des Ziels ab? */ synchronized float zuModell(float[] m){ return Fund.anders(modell,m); } synchronized void lerneFrei(float[] m){ if(modell!=null&&m!=null) mische(modell,m,0.02f); }
    /** Bild ohne Erkennung: nur mitbewegen. */ synchronized void schiebe(long t,float dx,float dy){ double dt=zeit==0?0.1:Math.max(0.01,Math.min(1,(t-zeit)/1000.0)); zeit=t; for(Spur s:alle){ s.x+=dx+s.vx*dt; s.y+=dy+s.vy*dt; } if(zustand==SUCHT||zustand==UNSICHER){ zx+=dx+zvx*dt; zy+=dy+zvy*dt; } if(zustand!=KEIN&&zustand!=VERLOREN&&(ziel==null||ziel.art!=Fund.FREI)) pruefeZiel(t,false); }
    synchronized float zuModell(Spur s){ return Fund.anders(modell,s.merkmal); }
    synchronized int zielArt(){ return zielArt; }
    synchronized List<Spur> sichtbar(long t){ List<Spur> l=new ArrayList<>(); for(Spur s:alle) if(s.fest()&&t-s.gesehen<600||s==ziel) l.add(s); return l; }
    synchronized void loese(){ ziel=null; modell=null; zustand=KEIN; zielArt=-1; for(Spur s:alle) s.neben=false; }
    synchronized void leere(){ loese(); alle.clear(); }
    /** Objekt unter dem Finger waehlen: das, dessen Mitte der Finger am besten trifft; bei Gleichstand das kleinere (Person vor dem Auto). */
    synchronized Spur waehle(float x,float y){ Spur b=null; double bk=9; for(Spur s:alle){ if(!s.fest()||zeit-s.gesehen>800||s.art==Fund.FREI) continue; float rx=Math.max(s.w/2*1.3f,0.03f), ry=Math.max(s.h/2*1.15f,0.045f); if(Math.abs(x-s.x)<rx&&Math.abs(y-s.y)<ry){ double k=Math.hypot((x-s.x)/rx,(y-s.y)/ry)+0.8*Math.sqrt(s.w*s.h); if(k<bk){ bk=k; b=s; } } } if(b!=null) nimm(b); return b; }
    /** Frei aufgezogener Rahmen: passt er zu einem erkannten Objekt, wird das genommen, sonst ein unbekanntes Objekt angelegt. */
    synchronized Spur waehle(float x,float y,float w,float h,float[] merkmal,long t){ Spur b=null; float be=0.45f; for(Spur s:alle){ if(!s.fest()||t-s.gesehen>800||s.art==Fund.FREI) continue; float i=Fund.iou(x,y,w,h,s.x,s.y,s.w,s.h); if(i>be){ be=i; b=s; } }
        if(b==null){ b=new Spur(); b.nr=naechste++; b.art=Fund.FREI; b.treffer=9; b.x=x; b.y=y; b.w=w; b.h=h; b.merkmal=merkmal; b.gesehen=b.seit=t; alle.add(b); } nimm(b); return b; }
    private void nimm(Spur s){ if(s.art==Fund.RAD) for(Spur q:alle) if(q.art==Fund.PERSON&&q.fest()&&zeit-q.gesehen<600&&Math.abs(q.x-s.x)<(q.w+s.w)*0.4f&&q.y-q.h/2<s.y-s.h/2+0.02f&&q.y+q.h/2>s.y-s.h/2){ s=q; break; }       // Fahrrad mit Fahrer: der Fahrer ist das Ziel, ihn erkennt das Modell viel sicherer
        if(ziel!=null&&ziel.art==Fund.FREI&&ziel!=s) alle.remove(ziel); ziel=s; zielArt=s.art; modell=s.merkmal==null?null:s.merkmal.clone(); zustand=VERFOLGT; fremd=ohne=0; eng=0; offen=0; for(Spur q:alle) q.neben=q!=s&&zeit-q.gesehen<600; merke(); }
    private void merke(){ zx=ziel.x; zy=ziel.y; zw=ziel.w; zh=ziel.h; zvx=ziel.vx; zvy=ziel.vy; weg=ziel.gesehen; }
    /** Gleiche Sorte? Fahrrad und Mensch gehoeren zusammen, wenn jemand faehrt; das Ziel behaelt aber seine Art. */
    private static boolean passtArt(int a,int b){ return a==b; }

    /** Neue Funde eines Bildes. dx, dy = Verschiebung des Bildinhalts durch die Bewegung der Kamera seit dem letzten Aufruf. teil = nur Ausschnitt {x,y,w,h} untersucht oder null. */
    synchronized void neu(List<Fund> f,long t,float dx,float dy,float[] teil){
        double dt=zeit==0?0.1:Math.max(0.01,Math.min(1,(t-zeit)/1000.0)); zeit=t;
        for(Spur s:alle){ s.x+=dx+s.vx*dt; s.y+=dy+s.vy*dt; float d=(float)Math.exp(-dt*1.2*(t-s.gesehen>300?2:0)); s.vx*=d; s.vy*=d; } if(zustand==SUCHT||zustand==UNSICHER){ zx+=dx+zvx*dt; zy+=dy+zvy*dt; zvx*=0.97; zvy*=0.97; }
        // Zuordnen: beste Paare zuerst
        List<float[]> paare=new ArrayList<>(); for(int i=0;i<f.size();i++) for(int j=0;j<alle.size();j++){ float k=kosten(alle.get(j),f.get(i),t); if(k<1) paare.add(new float[]{k,i,j}); }
        java.util.Collections.sort(paare,(a,b)->Float.compare(a[0],b[0])); boolean[] fi=new boolean[f.size()], si=new boolean[alle.size()]; boolean gesehen=false; int n0=alle.size();
        for(float[] p:paare){ int i=(int)p[1], j=(int)p[2]; if(fi[i]||si[j]) continue; fi[i]=si[j]=true; Spur s=alle.get(j); fuehre(s,f.get(i),t,dt); if(s==ziel) gesehen=true; }
        for(int i=0;i<f.size();i++) if(!fi[i]&&f.get(i).guete>=schwelle+(f.get(i).art==Fund.TIER?0.1f:0)){ Fund q=f.get(i); boolean doppelt=false; for(int j=0;j<n0;j++) if(si[j]&&Fund.iou(alle.get(j).x,alle.get(j).y,alle.get(j).w,alle.get(j).h,q.x,q.y,q.w,q.h)>0.6) doppelt=true; if(doppelt) continue;
            Spur s=new Spur(); s.nr=-1; s.art=q.art; s.x=q.x; s.y=q.y; s.w=q.w; s.h=q.h; s.guete=q.guete; s.merkmal=q.merkmal; s.gesehen=s.seit=t; s.treffer=1; s.fund=q; alle.add(s); }
        for(Spur s:alle) if(s.nr<0&&s.fest()) s.nr=naechste++;
        for(int j=alle.size()-1;j>=0;j--){ Spur s=alle.get(j); if(s==ziel) continue; long alt=t-s.gesehen; if(alt>(s.fest()?2500:400)) alle.remove(j); }
        if(ziel!=null&&ziel.art!=Fund.FREI||zustand==SUCHT||zustand==UNSICHER) pruefeZiel(t,gesehen); }

    private float kosten(Spur s,Fund q,long t){ float fremdArt=0; if(!passtArt(s.art,q.art)){ if(s.art==Fund.FREI||t-s.gesehen>700||Fund.iou(s.x,s.y,s.w,s.h,q.x,q.y,q.w,q.h)<0.5f||Fund.anders(s.merkmal,q.merkmal)>0.3f) return 9; fremdArt=0.3f; }       // dasselbe Ding, vom Modell kurz anders benannt
        double alt=(t-s.gesehen)/1000.0; float gx=(float)(Math.max(s.w,0.02)*0.8+0.02+0.08*alt), gy=(float)(Math.max(s.h,0.03)*0.5+0.02+0.08*alt), a=Math.abs(q.x-s.x)/gx, b=Math.abs(q.y-s.y)/gy; if(a>1.5||b>1.5) return 9; float g=(float)Math.abs(Math.log(q.h/s.h)); if(g>0.9) return 9; return (float)(fremdArt+0.35*Math.hypot(a,b)+0.25*g+0.9*Math.max(0,Fund.anders(s.merkmal,q.merkmal)-0.1)); }
    private void fuehre(Spur s,Fund q,long t,double dt){ float a=s.treffer<3?0.8f:0.65f, rx=q.x-s.x, ry=q.y-s.y; s.x+=a*rx; s.y+=a*ry; s.w+=0.5f*(q.w-s.w); s.h+=0.5f*(q.h-s.h); float b=(float)Math.min(4,0.3/dt); if(s.treffer>0){ s.vx+=b*rx*0.7f; s.vy+=b*ry*0.7f; } float m=0.9f; s.vx=Math.max(-m,Math.min(m,s.vx)); s.vy=Math.max(-m,Math.min(m,s.vy)); s.guete=q.guete; s.gesehen=t; s.treffer++; s.fund=q; 
        if(q.merkmal!=null){ if(s.merkmal==null) s.merkmal=q.merkmal; else if(s!=ziel||!istEng(s)) mische(s.merkmal=s.merkmal.clone(),q.merkmal,0.15f); s.letztes=q.merkmal; } }
    private static void mische(float[] m,float[] q,float a){ for(int i=0;i<m.length;i++) m[i]+=a*(q[i]-m[i]); }
    /** Steht ein anderes Objekt derselben Art so nah am Ziel, dass man sie verwechseln kann? */
    private boolean istEng(Spur z){ for(Spur s:alle) if(s!=z&&s.art==z.art&&zeit-s.gesehen<700&&s.treffer>=2&&Math.abs(s.x-z.x)<(s.w+z.w)*0.62&&Math.abs(s.y-z.y)<(s.h+z.h)*0.55) return true; return false; }

    private float hSoll=0; private long offen=0, offenSeit=0; private int offenNr=-1;
    /** Passt die Groesse? Alles zwischen "wie zuletzt gesehen" und "wie nach der Vorhersage" ist recht: Unter der Drohne durchgelaufen, taucht das Ziel viel kleiner wieder auf. */
    private double groessenfehler(float h){ double u=zh, o=zh; if(hSoll>0.01&&hSoll<0.6f*zh&&zh>0.2f){ u=Math.min(zh,hSoll); o=Math.max(zh,hSoll); } return h<u?Math.log(u/h):h>o?Math.log(h/o):0; }
    private void pruefeZiel(long t,boolean gesehen){
        if(zustand==VERFOLGT){
            boolean nahe=istEng(ziel); if(nahe){ if(eng==0) verdeckt=false; eng=t; for(Spur s:alle) if(s!=ziel&&s.art==ziel.art&&s.treffer>=2&&t-s.gesehen<1500){ float ax=Math.abs(s.x-ziel.x)/((s.w+ziel.w)/2), ay=Math.abs(s.y-ziel.y)/((s.h+ziel.h)/2); if(ax<1.1f&&ay<1&&(s.gesehen<t||!gesehen)||ax<0.55f&&ay<0.6f) verdeckt=true; } }
            if(gesehen){ ohne=0; float[] q=ziel.letztes; float ab=Fund.anders(modell,q);
                // Wer dem Ziel aehnelt und direkt an ihm verschwindet, steckt dahinter: Begegnung bleibt offen, nichts dazulernen, beim Auftauchen lieber fragen
                for(Spur s:alle) if(s!=ziel&&s.art==ziel.art&&s.fest()&&t-s.gesehen>400&&t-s.gesehen<2400&&Math.abs(s.x-ziel.x)<(s.w+ziel.w)*0.9f+0.02f&&s.x>0.03f&&s.x<0.97f&&Fund.anders(modell,s.merkmal)<aehnlich){ if(offen<=t) offenSeit=s.gesehen; offen=t+15000; offenNr=s.nr; }
                if(offen>t) for(Spur s:alle) if(s!=ziel&&s.art==ziel.art&&s.fest()&&t-s.gesehen<200&&(s.seit>offenSeit||s.nr==offenNr)&&Math.abs(s.x-ziel.x)<0.35f){ float e=Fund.anders(modell,s.merkmal); if(e<aehnlich&&e<Fund.anders(modell,ziel.merkmal)+0.15f){ unsicher("Jemand, der genauso aussieht, war beim Ziel"); return; } offen=0; break; }
                if(!nahe){ for(Spur s:alle) if(s!=ziel&&t-s.gesehen<200&&s.fest()) s.neben=true;
                    // nach einer Begegnung: ist es noch derselbe? Vergleich mit dem Aussehen von vorher
                    if(eng>0&&t-eng>250){ Spur r=null; float rb=9; for(Spur s:alle) if(s!=ziel&&s.art==ziel.art&&t-s.gesehen<400&&Math.abs(s.x-ziel.x)<0.35){ float e=Fund.anders(modell,s.merkmal); if(e<rb){ rb=e; r=s; } } float za=Fund.anders(modell,ziel.merkmal);
                        if(r!=null&&(rb<za-0.1f||verdeckt&&rb<aehnlich&&rb<za+0.08f)||za>aehnlich){ unsicher("Nach der Begegnung nicht sicher, wer das Ziel ist"); return; } eng=0; }
                    // "Sieht anders aus" nur als Verwechslung werten, wenn ueberhaupt ein anderes festes Objekt gleicher Art kuerzlich in der Naehe war. Allein auf der Wiese ist eine Aussehens-Drift (Licht, Pose, Blickwinkel) harmlos: Ziel halten und das Aussehen langsam nachlernen, statt zu fragen.
                    boolean konkurrenz=false; for(Spur s:alle) if(s!=ziel&&s.art==ziel.art&&s.fest()&&t-s.gesehen<1500&&Math.abs(s.x-ziel.x)<(s.w+ziel.w)+0.03f&&Math.abs(s.y-ziel.y)<(s.h+ziel.h)+0.03f){ konkurrenz=true; break; }
                    if(ab>aehnlich+0.12f&&konkurrenz){ if(++fremd>=8){ unsicher("Das Ziel sieht plötzlich anders aus"); return; } }
                    else { fremd=Math.max(0,fremd-1); if(modell==null) modell=q==null?null:q.clone(); else if(q!=null&&offen<=t){ if(!konkurrenz) mische(modell,q,ab<aehnlich?0.03f:0.06f); else if(ab<aehnlich) mische(modell,q,0.03f); } } }
                merke(); }
            else if(t-Math.max(ziel.gesehen,halte)>500){ if(eng>0&&t-eng<1500) for(Spur s:alle) if(s!=ziel&&s.art==ziel.art&&t-s.gesehen<1500&&Fund.anders(modell,s.merkmal)<aehnlich+0.05f){ unsicher("Jemand, der genauso aussieht, steht beim Ziel"); return; }
                zustand=SUCHT; hSoll=0; kandNr=-1; kandZahl=0; Spur z=ziel; ziel=null; if(eng==0||t-eng>1500) alle.remove(z); else { alle.remove(z); for(Spur s:alle) if(t-s.seit<2500) s.neben=false; } meldung="Ziel nicht zu sehen"; }
            return; }
        if(zustand==UNSICHER||zustand==SUCHT){ if(t-weg>suchMs){ zustand=VERLOREN; ziel=null; meldung="Ziel verloren"; return; } if(zustand==UNSICHER) return;
            // Wiederfinden: genau ein Kandidat, der in Aussehen, Groesse und Ort passt
            double alt=(t-weg)/1000.0; Spur b=null; float be=9, zweit=9; for(Spur s:alle){ if(!s.fest()||s.art==Fund.FREI||t-s.gesehen>150||s.neben) continue; float e=Fund.anders(modell,s.merkmal)+(s.art==zielArt?0:0.08f), g=(float)groessenfehler(s.h), o=(float)(Math.hypot(s.x-zx,(s.y-zy)*0.6)/(0.10+zw+0.22*alt)); if(g>0.7||o>1) continue; float k=e+0.08f*o+0.1f*g; if(e>aehnlich){ if(e<aehnlich+0.08f) zweit=Math.min(zweit,k); continue; } if(k<be){ zweit=Math.min(zweit,be); be=k; b=s; } else zweit=Math.min(zweit,k); }
            // wer nebenan die ganze Zeit zu sehen war und genauso aussieht, macht die Wahl nicht unsicher; zwei neue Gleiche schon
            if(b==null){ kandNr=-1; kandZahl=0; return; }
            if(zweit-be<0.1f){ unsicher("Mehrere sehen aus wie das Ziel"); return; }
            if(b.nr==kandNr) kandZahl++; else { kandNr=b.nr; kandZahl=1; }
            if(kandZahl>=2){ ziel=b; zielArt=b.art; zustand=VERFOLGT; eng=0; fremd=0; merke(); meldung="Ziel wiedergefunden (Nr. "+b.nr+")"; } }
    }
    private void unsicher(String s){ zustand=UNSICHER; if(ziel!=null) merke(); if(ziel!=null&&ziel.art==Fund.FREI) alle.remove(ziel); ziel=null; meldung=s+": bitte antippen"; }

    // ---- Schneller Bildvergleich zwischen den Erkennungen ----
    /** Der Bildvergleich hat das Ziel hierhin verfolgt. sicher = er traut seinem Ergebnis. */
    synchronized void nachgefuehrt(float x,float y,float w,float h,long t,boolean sicher){ if(ziel==null||zustand!=VERFOLGT) return; Spur s=ziel; if(!sicher){ if(s.art==Fund.FREI&&t-s.gesehen>500){ zustand=SUCHT; alle.remove(s); ziel=null; meldung="Ziel nicht zu sehen"; } return; }
        double dt=Math.max(0.02,(t-s.gesehen)/1000.0); if(s.art==Fund.FREI){ s.vx=Math.max(-0.9f,Math.min(0.9f,s.vx+(float)(0.3*(x-s.x)/dt))); s.vy=Math.max(-0.9f,Math.min(0.9f,s.vy+(float)(0.3*(y-s.y)/dt))); s.w=w; s.h=h; s.gesehen=t; } halte=t; s.x=x; s.y=y; merkeOrt(); }
    private void merkeOrt(){ zx=ziel.x; zy=ziel.y; }
    /** Unbekanntes Objekt vom Bildvergleich wiedergefunden. */
    synchronized void freiZurueck(float x,float y,float w,float h,float[] m,long t){ if(zustand!=SUCHT||zielArt!=Fund.FREI||t-weg>suchMs) return; if(Fund.anders(modell,m)>aehnlich) return; Spur s=new Spur(); s.nr=naechste++; s.art=Fund.FREI; s.treffer=9; s.x=x; s.y=y; s.w=w; s.h=h; s.merkmal=m; s.gesehen=s.seit=t; alle.add(s); ziel=s; zustand=VERFOLGT; merke(); meldung="Ziel wiedergefunden"; }
    /** Erwarteter Bildort aus der Ortsschaetzung, solange das Ziel weg ist. */
    synchronized void hinweis(float x,float y){ hinweis(x,y,0); } /** h = erwartete Bildhoehe nach der Vorhersage, 0 = unbekannt */ synchronized void hinweis(float x,float y,float h){ if(zustand==SUCHT){ zx=x; zy=y; zvx=zvy=0; hSoll=h; } }
    synchronized float[] erwartet(){ return new float[]{zx,zy,zw,zh}; }
}
