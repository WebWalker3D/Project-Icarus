package de.mini4k.bruecke;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Traegt erkannte Objekte mit Ort ein und zaehlt sie. Dasselbe Objekt aus mehreren Blickwinkeln zaehlt einmal; bewegt es sich weit, kann es doppelt vorkommen. */
final class Fundbuch {
    static final class Eintrag { int nr,art,gesehen; double la,lo,fehler; long erst,letzt; float[] merkmal; float guete; final java.util.Set<Eintrag> zugleich=new java.util.HashSet<>(); }
    private final List<Eintrag> alle=new ArrayList<>(); private final Map<Integer,Eintrag> zuSpur=new HashMap<>(); private int nr=1; volatile boolean an=false;
    synchronized void leer(){ alle.clear(); zuSpur.clear(); nr=1; }
    synchronized List<Eintrag> liste(){ List<Eintrag> l=new ArrayList<>(); for(Eintrag e:alle) if(e.gesehen>=3) l.add(e); return l; }
    /** Zwei Eintraege, die nie gleichzeitig zu sehen waren, nah beieinander liegen und gleich aussehen, sind einer. */
    private void verschmelze(){ for(int i=0;i<alle.size();i++) for(int j=alle.size()-1;j>i;j--){ Eintrag a=alle.get(i), b=alle.get(j); if(a.art!=b.art||a.gesehen<2||b.gesehen<2||Math.abs(a.la-b.la)>1e-4 /* 11 m, mehr als je zusammengelegt wird */||a.zugleich.contains(b)) continue; double[] m=Flieger.meter(a.la,a.lo,b.la,b.lo); double d=Math.hypot(m[0],m[1]), darf=Math.min(9,Math.max(a.art==Fund.AUTO?4:3,1.6*Math.hypot(a.fehler,b.fehler))); if(d>darf||Fund.anders(a.merkmal,b.merkmal)>(d<3?0.45f:0.3f)) continue;
            Eintrag x=a.gesehen>=b.gesehen?a:b, y=x==a?b:a; double k=x.fehler*x.fehler/(x.fehler*x.fehler+y.fehler*y.fehler); x.la+=k*(y.la-x.la); x.lo+=k*(y.lo-x.lo); x.fehler=Math.max(0.6,Math.min(x.fehler,y.fehler)); x.gesehen+=y.gesehen; x.erst=Math.min(x.erst,y.erst); x.letzt=Math.max(x.letzt,y.letzt); if(x.nr==0) x.nr=y.nr; else if(y.nr>0) x.nr=Math.min(x.nr,y.nr); x.zugleich.addAll(y.zugleich); for(Eintrag q:alle) if(q.zugleich.remove(y)) q.zugleich.add(x); for(Map.Entry<Integer,Eintrag> q:zuSpur.entrySet()) if(q.getValue()==y) q.setValue(x); alle.remove(y); if(y==a){ i--; break; } } }
    synchronized int[] zahl(){ int[] z=new int[4]; for(Eintrag e:alle) if(e.gesehen>=3&&e.art<4) z[e.art]++; return z; }
    /** spuren = gerade sichtbare Objekte, o = Fluglage zum Bild (Zielort.zu), la0/lo0 = Bezugspunkt der Meter. Liefert neu bestaetigte Eintraege. */
    synchronized List<Eintrag> trage(List<Spuren.Spur> spuren,double[] o,double tx,double la0,double lo0,long t){ List<Eintrag> neu=new ArrayList<>(), jetzt=new ArrayList<>(); if(!an||o==null) return neu; for(Spuren.Spur s:spuren){ if(s.nr<0||s.art>3||s.gesehen!=t||s.x-s.w/2<0.01||s.x+s.w/2>0.99||s.y-s.h/2<0.01||s.y+s.h/2>0.985) continue;
            Zielort z=new Zielort(); z.tx=tx; z.nurBoden=true; z.neuesZiel(s.art,Fund.HOCH[s.art]); double[] p=z.peile(o,s.x,s.y,s.w,s.h); if(p==null||p[0]>80||p[2]>0.5*p[0]+3) continue; double w=Math.toRadians(p[1]), x=o[1]+p[0]*Math.sin(w), y=o[2]+p[0]*Math.cos(w), la=la0+Math.toDegrees(y/6378137), lo=lo0+Math.toDegrees(x/(6378137*Math.cos(Math.toRadians(la0))));
            Eintrag e=zuSpur.get(s.nr); if(e==null){ double best=9e9; for(Eintrag q:alle) if(q.art==s.art){ double[] m=Flieger.meter(q.la,q.lo,la,lo); double d=Math.hypot(m[0],m[1]), darf=Math.max(q.art==Fund.AUTO?4:2.5,1.3*Math.hypot(p[2],q.fehler)); if(t-q.letzt<400&&d>1.2) continue; float an=Fund.anders(q.merkmal,s.merkmal); if(d<darf&&an<0.5&&d/darf+an<best){ best=d/darf+an; e=q; } } }
            if(e==null){ e=new Eintrag(); e.art=s.art; e.la=la; e.lo=lo; e.fehler=p[2]; e.erst=t; e.merkmal=s.merkmal; alle.add(e); } else { double k=e.fehler*e.fehler/(e.fehler*e.fehler+p[2]*p[2]); e.la+=k*(la-e.la); e.lo+=k*(lo-e.lo); e.fehler=Math.max(0.6,e.fehler*Math.sqrt(1-k)); }
            zuSpur.put(s.nr,e); for(Eintrag q:jetzt) if(q!=e){ q.zugleich.add(e); e.zugleich.add(q); } jetzt.add(e); e.gesehen++; e.letzt=t; e.guete=Math.max(e.guete,s.guete); if(e.gesehen==3){ e.nr=nr++; neu.add(e); } }
        verschmelze();
        if(alle.size()>400) alle.removeIf(q->q.gesehen<3&&t-q.letzt>5000); return neu; }
}
