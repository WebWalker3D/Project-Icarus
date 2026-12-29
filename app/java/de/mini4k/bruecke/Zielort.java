package de.mini4k.bruecke;

/** Wo steht das Ziel? Aus Bildrahmen, Kameraneigung, Hoehe und Kurs zum Zeitpunkt der Aufnahme ein Ort in Metern, dazu Geschwindigkeit und Vorhersage. */
final class Zielort {
    /** Halbe Bildbreite/-hoehe als Tangens. Hoehe folgt aus 16:9. */
    double tx=Math.tan(Math.toRadians(35.5)); double ty(){ return tx*9/16; }
    // ---- Flugdaten der letzten 3 s, um Bilder dem richtigen Zeitpunkt zuzuordnen ----
    private static final int N=128; private final double[][] ort=new double[N][]; private int zahl=0;
    /** t, x, y, h, kurs, neigung (Grad nach unten) */
    synchronized void flugdaten(double t,double x,double y,double h,double kurs,double neigung){ if(zahl>0&&t<=ort[(zahl-1)%N][0]) return; ort[zahl++%N]=new double[]{t,x,y,h,kurs,neigung}; }
    private final double[][] kam=new double[N][]; private int kz=0;
    /** Kameraneigung mit eigener Zeit: Sie kommt in einem anderen Paket als die Flugdaten, und beim Nachfuehren aendert sie sich schnell. */
    synchronized void kamera(double t,double neigung){ if(kz>0&&t<=kam[(kz-1)%N][0]) return; kam[kz++%N]=new double[]{t,neigung}; }
    private double neigungBei(double t,double sonst){ if(kz==0) return sonst; double[] b=kam[(kz-1)%N]; if(t-b[0]>1.5) return sonst; if(t>=b[0]) return b[1]; for(int i=kz-2;i>=Math.max(0,kz-N);i--){ double[] a=kam[i%N]; if(a[0]<=t) return a[1]+(b[1]-a[1])*(t-a[0])/(b[0]-a[0]); b=a; } return sonst; }
    /** Flugdaten zum Zeitpunkt t {t, x, y, h, kurs, neigung}. */
    synchronized double[] zu(double t){ double[] r=roh(t); if(r==null||kz==0) return r; r=r.clone(); r[5]=neigungBei(t,r[5]); return r; }
    private double[] roh(double t){ if(zahl==0) return null; double[] b=ort[(zahl-1)%N]; if(t>=b[0]) return b; for(int i=zahl-2;i>=Math.max(0,zahl-N);i--){ double[] a=ort[i%N]; if(a[0]<=t){ double f=(t-a[0])/(b[0]-a[0]); double[] r=new double[6]; for(int k=0;k<6;k++) r[k]=a[k]+f*(b[k]-a[k]); r[4]=a[4]+f*Flieger.diff(b[4],a[4]); r[0]=t; return r; } b=a; } return b; }

    /** So viel hoeher als in echt darf der Rahmen wirken: Schraeg von oben zaehlt bei Rad und Auto die Laenge mit. */ private static final double[] OBEN={1.25,2.0,3.2,2.2};
    // ---- Schaetzung ----
    private double ex=0,ey=0; /* gleichbleibende Abweichung = das Ziel hat Tempo oder Richtung geaendert */
    boolean da=false; double x,y,vx,vy; private double[][] P=new double[4][4]; private double zeit; double groesse=0; private double gewicht=0; int art=-1; /** Abstand nur aus der Groesse, traege; faengt Hanglagen ab */ double rGroesse=0; private double rBoden=0; double letzterAbstand=0; private int verworfen=0;
    /** Fuer ruhende Objekte auf der Karte: nur den Blickstrahl zum Boden nehmen, die Groesse taeuscht von schraeg oben. */ boolean nurBoden=false;
    void vergiss(){ da=false; }
    void neuesZiel(int a,double g){ da=false; art=a; groesse=g; gewicht=0; rGroesse=rBoden=0; verworfen=0; spur.clear(); }

    /** Waagerechter Abstand und Richtung aus einem Rahmen, dazu Unsicherheit: {abstand, peilung, sigma} oder null, wenn nicht bestimmbar. */
    double[] peile(double[] o,float bx,float by,float bw,float bh){
        double u=(bx-0.5)*2*tx, n=Math.toRadians(o[5]), cn=Math.cos(n), sn=Math.sin(n);
        double vm=(by-0.5)*2*ty(), v1=(by-bh/2-0.5)*2*ty(), v2=(by+bh/2-0.5)*2*ty(); boolean oben=by-bh/2<0.012, unten=by+bh/2>0.988;
        double vor=cn-vm*sn, qv=Math.hypot(vor,u); if(vor<0.02&&Math.abs(u)<0.02) vor=0.02; double peil=o[4]+Math.toDegrees(Math.atan2(u,vor)), h=o[3];
        double fv=cn-v2*sn, fz=sn+v2*cn, tiefF=Math.atan2(fz,Math.hypot(fv,u)), kv=cn-v1*sn, tiefK=Math.atan2(sn+v1*cn,Math.hypot(kv,u)); if(kv<0) tiefK=Math.PI-tiefK;       // Blickwinkel nach unten zu Fuss und Kopf
        double rb=0, sb=9e9, rg=0, sg=9e9;
        if(!unten&&tiefF>Math.toRadians(2.5)&&h>1){ rb=h/Math.tan(Math.min(tiefF,Math.toRadians(89.5))); double fehl=Math.toRadians(1.2), hf=0.7; sb=Math.hypot(rb*fehl/Math.max(0.03,Math.sin(tiefF)*Math.cos(tiefF)),rb*hf/h)+0.3; }
        if(unten&&!oben&&groesse>0.1&&tiefK>Math.toRadians(2.5)&&h>groesse+0.5){ boolean lang=art==Fund.AUTO||art==Fund.RAD; rb=(h-(lang?Fund.HOCH[art]:groesse))/Math.tan(Math.min(tiefK,Math.toRadians(89)))-(art==Fund.AUTO?1.6:lang?0.5:0); rb=Math.max(0.5,rb); sb=0.15*rb+0.5; }       // Fuesse schon aus dem Bild: ueber den Kopf rechnen
        // Groesse: Hoehe = Abstand * (tan Fuss - tan Kopf). Braucht die Flughoehe nicht und stimmt darum auch am Hang. Je steiler der Blick, desto mehr zaehlt ein Winkelfehler
        double al=tiefF-tiefK; if(!oben&&!unten&&groesse>0.1&&al>0.002&&tiefF<Math.toRadians(80)){ double tF=Math.tan(tiefF), tK=Math.tan(tiefK); rg=Math.max(0.5,groesse/(tF-tK)); sg=rg*Math.hypot(gewicht<=3?0.25:art==Fund.RAD||art==Fund.AUTO?0.3:0.12,0.042*Math.tan((tiefF+tiefK)/2))+0.3; }
        if(nurBoden){ if(rb<=0||unten) return null; rg=0; if(art==Fund.AUTO) rb+=1.2; }
        if(rb<=0&&rg<=0) return null; double wb=rb>0?1/(sb*sb):0, wg=rg>0?1/(sg*sg):0, r=(rb*wb+rg*wg)/(wb+wg), s=Math.sqrt(1/(wb+wg));
        if(rg>0){ rGroesse=rGroesse==0?rg:rGroesse+0.08*(rg-rGroesse); if(rb>0) rBoden=rBoden==0?rb:rBoden+0.08*(rb-rBoden); }
        if(rb>0&&!oben&&!unten&&tiefF>Math.toRadians(9)&&al>0.002){ double g=Math.tan(al)*(rb*rb+h*h)/(rb+h*Math.tan(al)); if(g>0.15&&g<8){ double lo=art>=0&&art<4?Fund.HOCH[art]*0.65:0.15, hi=art>=0&&art<4?Fund.HOCH[art]*OBEN[art]:8; g=Math.max(lo,Math.min(hi,g)); double a=gewicht<5?0.2:0.03; groesse=groesse<=0?g:groesse+a*(g-groesse); gewicht++; } }
        if(rb>0&&rg>0&&(art==Fund.PERSON||art==Fund.FREI)&&rGroesse<0.55*rBoden&&rg<0.7*rb&&rGroesse<20&&gewicht>12) { r=rGroesse; s=Math.max(s,0.3*r); }                     // Boden passt nicht zur Groesse (Hang): vorsichtig den kleineren Abstand nehmen
        return new double[]{Math.max(0.5,Math.min(250,r)),peil,Math.max(0.3,s)}; }
    /** Selbst gemessene Abweichung der eingestellten Bildverzoegerung in s: Dreht die Drohne, wandert ein falsch datiertes Ziel scheinbar mit. */
    double nach=0; /** ab so viel Grad/s im Mittel taugt das Kippen der Kamera zum Eichen */ private static final double KIPP=4; private final java.util.ArrayDeque<double[]> spur=new java.util.ArrayDeque<>(); private double geeicht=0;
    /** Probiert alle 0,5 s Verzoegerungen durch: richtig ist die, bei der das Ziel ueber Grund am glattesten laeuft. Aussagekraeftig nur, solange die Drohne dreht oder die Kamera kippt. */
    private void eiche(double t,double winkel,double senkrecht){ spur.add(new double[]{t,winkel,senkrecht}); while(spur.size()>45||t-spur.peek()[0]>7) spur.poll(); if(t-geeicht<0.5||spur.size()<25) return; geeicht=t;
        double[][] q=spur.toArray(new double[0][]); if(zahl<N/2||q[0][0]-0.45<ort[Math.max(0,zahl-N)%N][0]) while(spur.size()>0&&spur.peek()[0]-0.45<ort[Math.max(0,zahl-N)%N][0]) spur.poll(); q=spur.toArray(new double[0][]); if(q.length<18) return;
        double best=9e9, jetzt=9e9, bd=0, regung=0, kippt=0; for(int k=1;k<q.length;k++){ double[] a=zu(q[k-1][0]), b=zu(q[k][0]); double z=q[k][0]-q[k-1][0], w=Flieger.diff(b[4],a[4])/z, n=(b[5]-a[5])/z; regung+=w*w; kippt+=n*n; } final boolean gier=Math.sqrt(regung/q.length)>=7, kipp=kz>0&&Math.sqrt(kippt/q.length)>=KIPP; if(!gier&&!kipp) return;
        for(int i=-5;i<=8;i++){ double d=i*0.04, f=0; int n=0; for(int k=1;k<q.length-1;k++){ double[] a=q[k-1],b=q[k],c=q[k+1], oa=zu(a[0]-d), ob=zu(b[0]-d), oc=zu(c[0]-d); double t1=Math.max(0.03,b[0]-a[0]), t2=Math.max(0.03,c[0]-b[0]); if(gier){ double wa=a[1]+oa[4], wb=b[1]+ob[4], wc=c[1]+oc[4], v1=Flieger.diff(wb,wa)/t1, v2=Flieger.diff(wc,wb)/t2; f+=Math.min(2500,(v2-v1)*(v2-v1)); n++; }
                if(kipp&&!Double.isNaN(a[2]+b[2]+c[2])){ double v1=(b[2]+ob[5]-a[2]-oa[5])/t1, v2=(c[2]+oc[5]-b[2]-ob[5])/t2; f+=Math.min(2500,(v2-v1)*(v2-v1)); n++; } } if(n<12) return; f/=n; if(f<best){ best=f; bd=d; } if(Math.abs(d-nach)<0.021) jetzt=Math.min(jetzt,f); }
        if(best<0.8*jetzt||jetzt>9e8) nach+=0.35*(bd-nach); }

    /** Messung einbauen. t = Zeitpunkt der Aufnahme in s. unruhe = angenommene Beschleunigung des Ziels. */
    boolean messe(double t,float bx,float by,float bw,float bh,double unruhe){ double[] o=zu(t-nach), o2=zu(t-nach-0.12); if(o==null) return false; eiche(t,Math.toDegrees(Math.atan2((bx-0.5)*2*tx,Math.cos(Math.toRadians(o[5]))-(by-0.5)*2*ty()*Math.sin(Math.toRadians(o[5])))),by-bh/2<0.012||by+bh/2>0.988?Double.NaN:Math.toDegrees(Math.atan((by-0.5)*2*ty()))); double dreh=Math.max(-90,Math.min(90,Flieger.diff(o[4],o2[4])/0.12)); double[] p=peile(o,bx,by,bw,bh); if(p==null) return false; letzterAbstand=p[0];
        double w=Math.toRadians(p[1]), s=Math.sin(w), c=Math.cos(w), mx=o[1]+p[0]*s, my=o[2]+p[0]*c, sr=Math.max(0.35,0.045*p[0]), sq=Math.max(0.15,p[0]*Math.toRadians(1.2+0.07*Math.abs(dreh)));
        double rxx=sr*sr*s*s+sq*sq*c*c, ryy=sr*sr*c*c+sq*sq*s*s, rxy=(sr*sr-sq*sq)*s*c;
        if(!da){ x=mx; y=my; vx=vy=0; P=new double[4][4]; P[0][0]=rxx; P[1][1]=ryy; P[0][1]=P[1][0]=rxy; P[2][2]=P[3][3]=4; zeit=t; da=true; verworfen=0; ex=ey=0; return true; }
        double dt=t-zeit; if(dt<=0) return false; if(dt>2.5){ da=false; return messe(t,bx,by,bw,bh,unruhe); } schritt(dt,unruhe*(0.75+1.6*Math.min(1.5,Math.max(0,Math.hypot(ex,ey)-0.75)))); zeit=t;
        double ix=mx-x, iy=my-y, a=P[0][0]+rxx, d=P[1][1]+ryy, b=P[0][1]+rxy, det=a*d-b*b; if(det<1e-9) return false; { double g=Math.min(0.5,dt/0.5); ex+=(Math.max(-3,Math.min(3,ix/Math.sqrt(a)))-ex)*g; ey+=(Math.max(-3,Math.min(3,iy/Math.sqrt(d)))-ey)*g; } double m2=(d*ix*ix-2*b*ix*iy+a*iy*iy)/det;
        if(m2>25){ if(++verworfen<4) return false; da=false; return messe(t,bx,by,bw,bh,unruhe); } verworfen=0;       // einzelne Ausreisser weglassen, dauerhafte Spruenge annehmen
        double[][] K=new double[4][2]; for(int i=0;i<4;i++){ K[i][0]=(P[i][0]*d-P[i][1]*b)/det; K[i][1]=(P[i][1]*a-P[i][0]*b)/det; } x+=K[0][0]*ix+K[0][1]*iy; y+=K[1][0]*ix+K[1][1]*iy; vx+=K[2][0]*ix+K[2][1]*iy; vy+=K[3][0]*ix+K[3][1]*iy;
        double[][] Q=new double[4][4]; for(int i=0;i<4;i++) for(int j=0;j<4;j++) Q[i][j]=P[i][j]-K[i][0]*P[0][j]-K[i][1]*P[1][j]; for(int i=0;i<4;i++) for(int j=0;j<4;j++) P[i][j]=(Q[i][j]+Q[j][i])/2; return true; }
    private void schritt(double dt,double u){ x+=vx*dt; y+=vy*dt; double[][] F={{1,0,dt,0},{0,1,0,dt},{0,0,1,0},{0,0,0,1}}, A=mal(F,P); double[][] T=new double[4][4]; for(int i=0;i<4;i++) for(int j=0;j<4;j++) T[i][j]=F[j][i]; P=mal(A,T); double q=u*u; for(int i=0;i<2;i++){ P[i][i]+=q*dt*dt*dt/3; P[i][i+2]+=q*dt*dt/2; P[i+2][i]+=q*dt*dt/2; P[i+2][i+2]+=q*dt; } }
    private static double[][] mal(double[][] a,double[][] b){ double[][] r=new double[4][4]; for(int i=0;i<4;i++) for(int j=0;j<4;j++) for(int k=0;k<4;k++) r[i][j]+=a[i][k]*b[k][j]; return r; }
    /** Vorhersage fuer den Zeitpunkt t: {x, y, vx, vy}. Weiter als 1 s wird nicht vorausgerechnet. */
    double[] bei(double t){ double d=Math.max(0,Math.min(1,t-zeit)); return new double[]{x+vx*d,y+vy*d,vx,vy}; }
    double zeit(){ return zeit; }
    /** Bildort {x,y} eines Punkts in Metern, NaN hinter der Kamera. o = Flugdaten wie in zu(). */
    double[] bild(double[] o,double px,double py,double ph){ double dx=px-o[1], dy=py-o[2], k=Math.toRadians(o[4]), v=dx*Math.sin(k)+dy*Math.cos(k), r=dx*Math.cos(k)-dy*Math.sin(k), z=o[3]-ph, n=Math.toRadians(o[5]), t=v*Math.cos(n)+z*Math.sin(n); if(t<0.1) return new double[]{Double.NaN,Double.NaN}; return new double[]{0.5+r/t/(2*tx),0.5+(z*Math.cos(n)-v*Math.sin(n))/t/(2*ty())}; }
}
