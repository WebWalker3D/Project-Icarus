package de.mini4k.bruecke;

import android.graphics.*;
import android.view.View;

/** Drittel-Raster und Histogramm ueber dem Livebild, nimmt keine Beruehrungen an. */
final class Hilfslinien extends View {
    boolean raster=false, histo=false; private final MainActivity m; private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG); private final float d; /** Ort des Histogramms in dp */ private int hx=104, hy=60; void ort(int x,int y){ hx=x; hy=y; invalidate(); }
    Hilfslinien(MainActivity m){ super(m); this.m=m; d=getResources().getDisplayMetrics().density; }
    @Override protected void onDraw(Canvas c){ float W=getWidth(),H=getHeight();
        if(raster){ float b=Math.min(W,H*16/9), h=b*9/16, x=(W-b)/2, y=(H-h)/2; p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(0x80ffffff); for(int i=1;i<3;i++){ c.drawLine(x+b*i/3,y,x+b*i/3,y+h,p); c.drawLine(x,y+h*i/3,x+b,y+h*i/3,p); } }
        if(histo){ float x=hx*d, y=hy*d, b=160*d, h=70*d; p.setStyle(Paint.Style.FILL); p.setColor(0x99080b0f); c.drawRoundRect(x,y,x+b,y+h,8*d,8*d,p); byte[] v=m.chart; if(v==null||v.length<8||MainActivity.uhr()-m.chartMs>2000){ p.setColor(0xffb4bcc6); p.setTextSize(11*d); p.setTextAlign(Paint.Align.CENTER); String t=Sprache.t("Keine Daten von der Kamera"); p.setTextSize(11*d*Math.min(1,(b-10*d)/p.measureText(t))); c.drawText(t,x+b/2,y+h/2+4*d,p); return; }
            int mx=1; for(byte q:v) mx=Math.max(mx,q&0xff); float s=(b-12*d)/v.length; p.setColor(0xe6ffffff); for(int i=0;i<v.length;i++) c.drawRect(x+6*d+i*s,y+h-6*d-(h-12*d)*(v[i]&0xff)/mx,x+6*d+(i+1)*s,y+h-6*d,p); } }
}
