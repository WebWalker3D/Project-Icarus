package de.mini4k.bruecke;

import android.graphics.*;
import android.view.View;
import java.util.Locale;

/** Neigungsanzeige ueber dem Livebild, im Stil der Wasserwaage einer Systemkamera.
 *  Hauptskala senkrecht = Kameraneigung (Gimbal, 0 Grad geradeaus, -90 senkrecht nach unten),
 *  dazu eine dezente Linie fuer die Schraeglage (Roll) der Drohne. Beides nur Anzeige.
 *  Ab-/zuschaltbar ueber m.zeigeWaage. Werte werden weich nachgezogen, damit nichts zittert. */
final class Wasserwaage extends View {
    private final MainActivity m; private final float d; /** Abstand der Skala von der Bildmitte in Bildbreiten */ float skala=0.28f;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface fett=Schrift.FETT;
    private double rollA=Double.NaN, nickA=Double.NaN; private long letzt=0;   // geglaettete Anzeigewerte
    /** Dreht sich die Roll-Linie falsch herum, hier das Vorzeichen tauschen (nach dem ersten Flug pruefen). */
    static final double ROLL_VZ=1;

    Wasserwaage(MainActivity m){ super(m); setDefaultFocusHighlightEnabled(false); this.m=m; d=getResources().getDisplayMetrics().density*(m.flach()?0.85f:1); setClickable(false); }

    private boolean nickFrisch(){ return MainActivity.uhr()-m.gimbalMs<2000; }
    private boolean rollFrisch(){ return m.frisch(m.osdMs); }

    @Override protected void onDraw(Canvas c){
        if(!m.zeigeWaage||!m.linkAuf){ rollA=nickA=Double.NaN; return; }
        float W=getWidth(), H=getHeight(), cx=W/2, cy=H/2;
        long t=MainActivity.uhr(); double dt=letzt==0?0:Math.min(0.2,(t-letzt)/1000.0); letzt=t;
        boolean bewegt=false;

        // ---- Roll (Schraeglage der Drohne) ----
        if(rollFrisch()){
            double ziel=m.roll*ROLL_VZ; if(Double.isNaN(rollA)) rollA=ziel; else { double a=1-Math.exp(-dt/0.12); rollA+=(ziel-rollA)*a; if(Math.abs(ziel-rollA)>0.05) bewegt=true; }
            float rl=0.21f*W, gap=16*d; int rc=Math.abs(m.roll)>12?Anzeige.WARN:Math.abs(m.roll)<1.2?Anzeige.GUT:Anzeige.WEISS;
            c.save(); c.rotate((float)rollA,cx,cy);
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND);
            for(int i=0;i<2;i++){ p.setStrokeWidth(i==0?3.4f*d:1.6f*d); p.setColor(i==0?0x66000000:rc);
                c.drawLine(cx-rl,cy,cx-gap,cy,p); c.drawLine(cx+gap,cy,cx+rl,cy,p);
                c.drawLine(cx-rl,cy,cx-rl,cy-5*d,p); c.drawLine(cx+rl,cy,cx+rl,cy-5*d,p); }   // kleine Endhaken wie bei Sony
            c.restore();
            // feste Mittelmarke (dreht nicht mit): Winkel zwischen Marke und Linie = Roll
            p.setStyle(Paint.Style.FILL); p.setColor(0x66000000); c.drawCircle(cx,cy,2.6f*d,p); p.setColor(0xffffffff); c.drawCircle(cx,cy,1.7f*d,p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f*d); p.setColor(rc); c.drawLine(cx-6*d,cy,cx-gap+2*d,cy,p); c.drawLine(cx+gap-2*d,cy,cx+6*d,cy,p);
            if(Math.abs(m.roll)>=2){ p.setStyle(Paint.Style.FILL); p.setShadowLayer(3*d,0,0,0xd9000000); t(c,String.format(Locale.GERMANY,"%.0f°",Math.abs(rollA)),cx,cy-14*d,11,rc,Paint.Align.CENTER); p.clearShadowLayer(); }
        } else rollA=Double.NaN;

        // ---- Kameraneigung (Gimbal) als senkrechte Hauptskala ----
        if(nickFrisch()){
            double ziel=Math.max(-95,Math.min(30,m.gimbal)); if(Double.isNaN(nickA)) nickA=ziel; else { double a=1-Math.exp(-dt/0.10); nickA+=(ziel-nickA)*a; if(Math.abs(ziel-nickA)>0.05) bewegt=true; }
            float sx=cx-skala*W, k=(0.30f*H)/90f;      // Bildpunkte je Grad; Skala links von der Mitte
            float yT=cy-25*k, yB=cy+95*k;               // +25 Grad oben .. -95 unten
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.4f*d); p.setColor(0x4dffffff); c.drawLine(sx,yT,sx,yB,p);
            p.setShadowLayer(3*d,0,0,0xd9000000);
            int[] marken={20,0,-20,-40,-60,-80,-90}; for(int a:marken){ float y=cy-a*k; boolean b=a==0||a==-90; p.setStrokeWidth(b?2f*d:1.3f*d); p.setColor(b?0xffffffff:0x80ffffff); c.drawLine(sx,y,sx+(b?12*d:7*d),y,p);
                if(a==0||a==-45||a==-90){ p.setStyle(Paint.Style.FILL); t(c,a+"°",sx+16*d,y+4*d,10.5f,0xcfffffff,Paint.Align.LEFT); p.setStyle(Paint.Style.STROKE); } }
            // Zeiger auf den aktuellen Wert
            float y=cy-(float)nickA*k; int nc=Math.abs(m.gimbal)<1?Anzeige.GUT:Math.abs(m.gimbal+90)<1?Anzeige.GUT:0xffffffff;
            p.setStyle(Paint.Style.FILL); Path tr=new Path(); tr.moveTo(sx-2*d,y); tr.lineTo(sx-10*d,y-6*d); tr.lineTo(sx-10*d,y+6*d); tr.close();
            p.setColor(0x66000000); c.drawPath(tr,p);                               // kleiner Schattenrand
            p.setColor(nc); c.drawPath(tr,p);
            String z=String.format(Locale.GERMANY,"%.0f°",nickA); p.setTypeface(fett); p.setTextSize(15*d); float zw=p.measureText(z);
            p.setColor(0x99101418); c.drawRoundRect(sx-18*d-zw,y-11*d,sx-12*d,y+11*d,5*d,5*d,p); t(c,z,sx-15*d,y+5.2f*d,15,nc,Paint.Align.RIGHT);
            p.clearShadowLayer();
        } else nickA=Double.NaN;

        if(bewegt) postInvalidateOnAnimation();
    }
    private void t(Canvas c,String s,float x,float y,float gr,int col,Paint.Align a){ p.setStyle(Paint.Style.FILL); p.setTypeface(fett); p.setTextSize(gr*d); p.setColor(col); p.setTextAlign(a); c.drawText(s,x,y,p); }
}
