package de.mini4k.bruecke;

/** Akku fuer den Rueckweg: Strecke, Sinken und Landen beim gemessenen (oder angenommenen) Verbrauch, dazu fester Rest. */
final class Reserve {
    /** Prozent je Minute. Annahme bis zur Messung: 31 min laut Datenblatt, in der Praxis rund 25 min = 4 %/min. */
    static volatile double jeMinute=4; static volatile int rest=20; static final double HEIM_TEMPO=7, FAKTOR=1.3;
    private static long t0; private static int a0=-1;
    /** So viel Akku ist noetig, um von hier heimzukommen. Bei AKKU_MIN haelt der Flieger auch auf dem Heimweg an: Die Strecke muss also darueber geschafft sein. */
    static int noetig(double weit,double hoehe){ double flug=weit/HEIM_TEMPO/60, min=flug+(Math.max(0,hoehe)/1.5+30)/60; return (int)Math.max(Flieger.AKKU_MIN+Math.ceil(flug*jeMinute),Math.ceil(rest+min*jeMinute*FAKTOR)); }
    /** So viel muss beim Losfliegen da sein, damit der erste Punkt erreicht wird und es von dort noch heim reicht. anflug und heim in m, tempo in m/s, steigen = Hoehenunterschied in m. */
    static int fuerAnflug(double anflug,double tempo,double steigen,double heim,double hoehe){ double min=(anflug/Math.max(1,tempo)+Math.abs(steigen)/1.5+15)/60; return noetig(heim,hoehe)+2+(int)Math.ceil(min*jeMinute*1.2); }
    /** So weit weg (m) darf der erste Punkt hoechstens sein, damit ein voller Akku fuer hin und zurueck reicht. */
    static int weitest(double tempo,double hoehe){ int d=100; while(d<20000&&fuerAnflug(d+100,tempo,hoehe,d+100,hoehe)<=95) d+=100; return d; }
    /** Verbrauch im Flug mitmessen: erst ab 3 Minuten und 6 % glaubwuerdig, nur im ueblichen Bereich. */
    static synchronized void messe(long t,int akku,boolean inDerLuft){ if(!inDerLuft||akku<=0||a0>=0&&akku>a0){ a0=-1; if(!inDerLuft||akku<=0) return; } if(a0<0){ a0=akku; t0=t; return; } double min=(t-t0)/60000.0; if(min>=3&&a0-akku>=6) jeMinute=Math.max(2.5,Math.min(10,(a0-akku)/min)); }
    /** Verbleibende Flugzeit bis zur Reserve in Minuten. */
    static double minuten(int akku,double weit,double hoehe){ return Math.max(0,(akku-noetig(weit,hoehe))/jeMinute); }
}
