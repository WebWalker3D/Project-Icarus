package de.mini4k.bruecke;

/** Ein erkanntes Objekt in einem Bild. Mitte und Groesse als Anteil des Bildes (0..1). */
final class Fund {
    static final int PERSON=0, RAD=1, AUTO=2, TIER=3, FREI=4;
    static final String[] NAME={"Person","Rad","Auto","Tier","Objekt"};
    /** Uebliche Hoehe in Metern; Rad = Fahrrad ohne Fahrer. Damit wird der Abstand geschaetzt, bis die Groesse gelernt ist. */
    static final double[] HOCH={1.7,1.1,1.5,0.6,0};
    final int art; final float guete,x,y,w,h; /** Farbverteilung, Summe 1, oder null */ float[] merkmal; int nr=-1;
    Fund(int art,float g,float x,float y,float w,float h){ this.art=art; guete=g; this.x=x; this.y=y; this.w=w; this.h=h; }
    float flaeche(){ return w*h; }
    static float iou(float ax,float ay,float aw,float ah,float bx,float by,float bw,float bh){ float b=Math.min(ax+aw/2,bx+bw/2)-Math.max(ax-aw/2,bx-bw/2), h=Math.min(ay+ah/2,by+bh/2)-Math.max(ay-ah/2,by-bh/2); if(b<=0||h<=0) return 0; float s=b*h; return s/(aw*ah+bw*bh-s); }
    /** Hellinger-Abstand zweier Farbverteilungen, 0 = gleich, 1 = nichts gemeinsam. */
    static float anders(float[] a,float[] b){ if(a==null||b==null) return 0.3f; double s=0; for(int i=0;i<a.length;i++) s+=Math.sqrt(a[i]*b[i]); return (float)Math.sqrt(Math.max(0,1-s)); }
}
