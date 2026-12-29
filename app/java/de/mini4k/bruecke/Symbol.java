package de.mini4k.bruecke;

import android.graphics.*;

/** Eigene Liniensymbole auf einem 24er-Raster. */
final class Symbol {
    static final int START=1, LANDEN=2, STICK=3, ROUTE=4, ZU=5, OFFEN=6, MEHR=7, KREUZ=8, FOTO=9, VIDEO=10, REIHE=11, FUNK=12, SOFORT=13, EBENE=14, ZIEL=15, SICHERN=16, FOLGEN=17, MESSEN=18;
    static void male(Canvas c,Paint p,int sym,float x,float y,float s,int col){
        c.save(); c.translate(x-s/2,y-s/2); c.scale(s/24,s/24);
        p.setColor(col); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.9f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setShader(null);
        switch(sym){
            case START: zug(c,p,5,20.5f,19,20.5f); zug(c,p,12,16,12,3.5f); zug(c,p,7,8.5f,12,3.5f,17,8.5f); break;
            case LANDEN: zug(c,p,5,20.5f,19,20.5f); zug(c,p,12,3.5f,12,16); zug(c,p,7,11,12,16,17,11); break;
            case SOFORT: zug(c,p,5,21,19,21); zug(c,p,7,4,12,9,17,4); zug(c,p,7,11,12,16,17,11); break;
            case STICK: zug(c,p,9,4.6f,12,1.8f,15,4.6f); zug(c,p,9,19.4f,12,22.2f,15,19.4f); zug(c,p,4.6f,9,1.8f,12,4.6f,15); zug(c,p,19.4f,9,22.2f,12,19.4f,15); p.setStyle(Paint.Style.FILL); c.drawCircle(12,12,4.8f,p); break;
            case ROUTE: { c.drawCircle(4.8f,18,2.3f,p); c.drawCircle(19.2f,6,2.3f,p); Path q=new Path(); q.moveTo(7.5f,18); q.lineTo(16,18); q.cubicTo(20.5f,18,20.5f,12,16,12); q.lineTo(8,12); q.cubicTo(3.5f,12,3.5f,6,8,6); q.lineTo(16.5f,6); c.drawPath(q,p); break; }
            case ZU: case OFFEN: { c.drawRoundRect(4.5f,11,19.5f,21,2.5f,2.5f,p); Path q=new Path(); q.moveTo(8,11); q.lineTo(8,7.5f); q.cubicTo(8,2,16,2,16,sym==ZU?7.5f:6.5f); if(sym==ZU) q.lineTo(16,11); c.drawPath(q,p); break; }
            case EBENE: zug(c,p,12,3,21,8,12,13,3,8,12,3); zug(c,p,3,12.2f,12,17.2f,21,12.2f); zug(c,p,3,16.4f,12,21.4f,21,16.4f); break;
            case ZIEL: c.drawCircle(12,12,6.5f,p); zug(c,p,12,2,12,5.5f); zug(c,p,12,18.5f,12,22); zug(c,p,2,12,5.5f,12); zug(c,p,18.5f,12,22,12); p.setStyle(Paint.Style.FILL); c.drawCircle(12,12,2.2f,p); break;
            case SICHERN: zug(c,p,12,3,12,15); zug(c,p,7,10,12,15,17,10); zug(c,p,4,16.5f,4,20.5f,20,20.5f,20,16.5f); break;
            case FOLGEN: zug(c,p,3,7.5f,3,3,7.5f,3); zug(c,p,16.5f,3,21,3,21,7.5f); zug(c,p,3,16.5f,3,21,7.5f,21); zug(c,p,16.5f,21,21,21,21,16.5f); c.drawCircle(12,8.6f,2.3f,p); zug(c,p,8.2f,17.5f,8.2f,15.2f,9.8f,13.6f,14.2f,13.6f,15.8f,15.2f,15.8f,17.5f); break;
            case MESSEN: zug(c,p,2.5f,12,6.5f,12,9,5,13,19.5f,16,9,17.5f,12,21.5f,12); break;
            case MEHR: p.setStyle(Paint.Style.FILL); for(int i=0;i<3;i++) c.drawCircle(5+7*i,12,1.9f,p); break;
            case KREUZ: zug(c,p,6,6,18,18); zug(c,p,18,6,6,18); break;
            case FOTO: c.drawRoundRect(2.5f,7,21.5f,20,2.5f,2.5f,p); c.drawCircle(12,13.4f,3.8f,p); zug(c,p,8,7,9.7f,4,14.3f,4,16,7); break;
            case VIDEO: c.drawRoundRect(2.5f,6.5f,15.5f,17.5f,2.5f,2.5f,p); zug(c,p,15.5f,10.5f,21.5f,7.5f,21.5f,16.5f,15.5f,13.5f); break;
            case REIHE: c.drawRoundRect(7.5f,3,21,16.5f,2.5f,2.5f,p); zug(c,p,3,8,3,21,16,21); break;
            case FUNK: c.drawRoundRect(3,9.5f,21,19.5f,3.5f,3.5f,p); c.drawCircle(8,14.5f,1.6f,p); c.drawCircle(16,14.5f,1.6f,p); zug(c,p,8,9.5f,6,4); zug(c,p,16,9.5f,18,4); break;
        }
        c.restore();
    }
    private static void zug(Canvas c,Paint p,float... k){ Path q=new Path(); q.moveTo(k[0],k[1]); for(int i=2;i<k.length;i+=2) q.lineTo(k[i],k[i+1]); c.drawPath(q,p); }
}
