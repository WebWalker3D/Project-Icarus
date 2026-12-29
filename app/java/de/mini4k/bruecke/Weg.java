package de.mini4k.bruecke;

/** Merkt sich den geflogenen Weg seit dem Abheben: alle 1,5 m ein Punkt {Breite, Laenge, Hoehe}. Bei sehr langen Fluegen wird ausgeduennt, nie abgeschnitten. */
final class Weg {
    private static final int MAX=4000; private final double[][] p=new double[MAX][]; private int n=0; private double abstand=1.5;
    synchronized void leer(){ n=0; abstand=1.5; }
    synchronized void merke(double la,double lo,double h){ if(la==0&&lo==0||Double.isNaN(la)||Double.isNaN(lo)||Double.isNaN(h)) return; if(n>0){ double[] q=p[n-1], m=Flieger.meter(q[0],q[1],la,lo); double d=Math.hypot(Math.hypot(m[0],m[1]),h-q[2]); if(d<abstand) return; } if(n==MAX){ for(int i=0;i<MAX/2;i++) p[i]=p[2*i]; n=MAX/2; abstand*=2; } p[n++]=new double[]{la,lo,h}; }
    /** Rueckwaerts, juengster Punkt zuerst. */
    synchronized double[][] zurueck(){ double[][] r=new double[n][]; for(int i=0;i<n;i++) r[i]=p[n-1-i].clone(); return r; }
    synchronized int zahl(){ return n; }
    synchronized double laenge(){ double s=0; for(int i=1;i<n;i++){ double[] m=Flieger.meter(p[i-1][0],p[i-1][1],p[i][0],p[i][1]); s+=Math.hypot(Math.hypot(m[0],m[1]),p[i][2]-p[i-1][2]); } return s; }
}
