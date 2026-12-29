package de.mini4k.bruecke;

/** Schneller Bildvergleich (Korrelationsfilter, 64x64, drei Merkmalsebenen): haelt ein Ziel zwischen zwei Erkennungen und verfolgt frei aufgezogene Objekte. */
final class Nachfuehrer {
    private static final int N=64, K=3; private static final double RAND=2.2; private static final float[] FEN=new float[N*N], GR=new float[N*N], GI=new float[N*N]; private static final float[] COS=new float[N/2], SIN=new float[N/2];
    static { for(int i=0;i<N/2;i++){ COS[i]=(float)Math.cos(2*Math.PI*i/N); SIN[i]=(float)-Math.sin(2*Math.PI*i/N); } double s=N/RAND*0.11; for(int y=0;y<N;y++) for(int x=0;x<N;x++){ FEN[y*N+x]=(float)((0.5-0.5*Math.cos(2*Math.PI*x/(N-1)))*(0.5-0.5*Math.cos(2*Math.PI*y/(N-1)))); int a=x<N/2?x:x-N, b=y<N/2?y:y-N; GR[y*N+x]=(float)Math.exp(-(a*a+b*b)/(2*s*s)); } fft2(GR,GI,false); }
    boolean an=false; float x,y,w,h; /** Schaerfe der Uebereinstimmung; unter etwa 7 ist es nicht mehr das Ziel */ float psr=0;
    private final float[][] ar=new float[K][N*N], ai=new float[K][N*N], fr=new float[K][N*N], fi=new float[K][N*N]; private final float[] nenner=new float[N*N], cr=new float[N*N], ci=new float[N*N], grau=new float[N*N]; private int runde=0;

    void start(int[] px,int bw,int bh,float x,float y,float w,float h){ this.x=x; this.y=y; this.w=w; this.h=h; merkmale(px,bw,bh,x,y,1,fr,fi); for(int i=0;i<N*N;i++) nenner[i]=0; for(int k=0;k<K;k++){ java.util.Arrays.fill(ar[k],0); java.util.Arrays.fill(ai[k],0); } lerne(1); an=true; psr=20; }
    /** Naechstes Bild. ex, ey = erwarteter Ort. Liefert true, wenn das Ziel sicher wiedergefunden ist; dann stehen Ort und Groesse in x, y, w, h. */
    boolean folge(int[] px,int bw,int bh,float ex,float ey,boolean groesse){ if(!an) return false; float bx=0,by=0,bs=1,bp=-1; double[] sk=groesse&&(runde++%2==0)?new double[]{1,0.95,1.05}:new double[]{1}; for(double s:sk){ merkmale(px,bw,bh,ex,ey,s,fr,fi); for(int i=0;i<N*N;i++){ float r=0,m=0; for(int k=0;k<K;k++){ r+=ar[k][i]*fr[k][i]-ai[k][i]*fi[k][i]; m+=ar[k][i]*fi[k][i]+ai[k][i]*fr[k][i]; } float d=nenner[i]+0.01f; cr[i]=r/d; ci[i]=m/d; } fft2(cr,ci,true);
            int p=0; for(int i=1;i<N*N;i++) if(cr[i]>cr[p]) p=i; float max=cr[p]; int px0=p%N,py0=p/N; double su=0,sq=0; int n=0; for(int i=0;i<N*N;i++){ int a=Math.abs(i%N-px0),b=Math.abs(i/N-py0); if(Math.min(a,N-a)<6&&Math.min(b,N-b)<6) continue; su+=cr[i]; sq+=cr[i]*cr[i]; n++; } double m=su/n, st=Math.sqrt(Math.max(1e-12,sq/n-m*m)); float ps=(float)((max-m)/st)*(s==1?1:0.96f); if(ps>bp){ bp=ps; bs=(float)s; bx=fein(cr,px0,py0,1); by=fein(cr,px0,py0,N); } }
        psr=bp; if(bp<7) return false; if(bx>N/2) bx-=N; if(by>N/2) by-=N; x=ex+(float)(bx*w*RAND*bs/N); y=ey+(float)(by*h*RAND*bs/N); if(bs!=1){ float g=1+(bs-1)*0.5f; w*=g; h*=g; } if(x<-0.02||x>1.02||y<-0.02||y>1.02||w*bw<6||h*bh<6||w>0.95f||h>0.95f) return false; return true; }
    /** Aussehen am jetzigen Ort nachlernen. */
    void lerne(int[] px,int bw,int bh,float rate){ merkmale(px,bw,bh,x,y,1,fr,fi); lerne(rate); }
    /** Die Erkennung kennt Ort und Groesse genauer: uebernehmen. */
    void setze(float x,float y,float w,float h){ this.x=x; this.y=y; this.w+=0.3f*(w-this.w); this.h+=0.3f*(h-this.h); }
    private void lerne(float r){ for(int i=0;i<N*N;i++){ float d=0; for(int k=0;k<K;k++){ float a=fr[k][i],b=fi[k][i]; d+=a*a+b*b; ar[k][i]+=r*(GR[i]*a+GI[i]*b-ar[k][i]); ai[k][i]+=r*(GI[i]*a-GR[i]*b-ai[k][i]); } nenner[i]+=r*(d-nenner[i]); } }
    private static float fein(float[] c,int x,int y,int schritt){ int l=schritt==1?y*N+(x+N-1)%N:((y+N-1)%N)*N+x, r=schritt==1?y*N+(x+1)%N:((y+1)%N)*N+x; float a=c[l],b=c[y*N+x],d=c[r],n=a-2*b+d; return (schritt==1?x:y)+(Math.abs(n)<1e-9f?0:Math.max(-0.5f,Math.min(0.5f,0.5f*(a-d)/n))); }

    /** Ausschnitt um den Ort auf 64x64 bringen: Helligkeit, Kanten, Farbe; jeweils vereinheitlicht und mit weichem Rand. */
    private void merkmale(int[] px,int bw,int bh,float mx,float my,double s,float[][] fr,float[][] fi){ double sw=w*RAND*s*bw/N, sh=h*RAND*s*bh/N, x0=mx*bw-sw*N/2, y0=my*bh-sh*N/2; float[] g=grau, f=fr[2];
        for(int j=0;j<N;j++){ int y1=gr((int)(y0+(j+0.25)*sh),bh)*bw, y2=gr((int)(y0+(j+0.75)*sh),bh)*bw; for(int i=0;i<N;i++){ int x1=gr((int)(x0+(i+0.25)*sw),bw), x2=gr((int)(x0+(i+0.75)*sw),bw), a=px[y1+x1],b=px[y1+x2],c=px[y2+x1],d=px[y2+x2]; float r=(a>>16&255)+(b>>16&255)+(c>>16&255)+(d>>16&255), gg=(a>>8&255)+(b>>8&255)+(c>>8&255)+(d>>8&255), bb=(a&255)+(b&255)+(c&255)+(d&255); g[j*N+i]=(float)Math.log(1+0.3f*r+0.59f*gg+0.11f*bb); f[j*N+i]=(r-bb)/(r+gg+bb+60); } }
        float[] a=fr[0], b=fr[1]; for(int j=0;j<N;j++) for(int i=0;i<N;i++){ int p=j*N+i; a[p]=g[p]; float dx=g[j*N+Math.min(N-1,i+1)]-g[j*N+Math.max(0,i-1)], dy=g[Math.min(N-1,j+1)*N+i]-g[Math.max(0,j-1)*N+i]; b[p]=(float)Math.sqrt(dx*dx+dy*dy); }
        for(int k=0;k<K;k++){ float[] q=fr[k]; float m=0,v=0; for(float z:q) m+=z; m/=N*N; for(float z:q) v+=(z-m)*(z-m); v=(float)Math.sqrt(v/(N*N))+(k==0?0.02f:0.01f); for(int i=0;i<N*N;i++) q[i]=(q[i]-m)/v*FEN[i]/N; java.util.Arrays.fill(fi[k],0); fft2(q,fi[k],false); } }
    private static int gr(int v,int n){ return v<0?0:v>=n?n-1:v; }

    // ---- Schnelle Fouriertransformation 64x64 ----
    private static void fft2(float[] r,float[] i,boolean zurueck){ if(zurueck) for(int k=0;k<N*N;k++) i[k]=-i[k]; for(int y=0;y<N;y++) fft(r,i,y*N,1); for(int x=0;x<N;x++) fft(r,i,x,N); if(zurueck) for(int k=0;k<N*N;k++){ r[k]/=N*N; i[k]=-i[k]/(N*N); } }
    private static void fft(float[] r,float[] m,int o,int s){ for(int i=1,j=0;i<N;i++){ int b=N>>1; for(;(j&b)!=0;b>>=1) j^=b; j^=b; if(i<j){ int p=o+i*s,q=o+j*s; float t=r[p]; r[p]=r[q]; r[q]=t; t=m[p]; m[p]=m[q]; m[q]=t; } }
        for(int l=2;l<=N;l<<=1){ int h=l>>1,st=N/l; for(int i=0;i<N;i+=l) for(int k=0;k<h;k++){ int p=o+(i+k)*s,q=p+h*s; float c=COS[k*st],d=SIN[k*st],a=r[q]*c-m[q]*d,b=r[q]*d+m[q]*c; r[q]=r[p]-a; m[q]=m[p]-b; r[p]+=a; m[p]+=b; } } }
}
