package de.mini4k.bruecke;

/** STOPP und SOFORT LANDEN. Meldet nur, was die Drohne per Telemetrie bestaetigt. Jeder neue Ablauf beendet den vorigen. */
final class Notfall {
    interface Drohne { void sende(int id,int wert,String was); int modus(); int steuert(); boolean motoren(); double sinken(); long osdMs(); boolean verbunden(); long jetzt(); void warte(long ms) throws InterruptedException; void melde(String s); }
    static final int LANDUNG=12, ZWANG=33, HEIMFLUG=15, WEGPUNKTE=14, KREIS=9;
    private final Drohne d; private volatile int lauf=0;
    Notfall(Drohne d){ this.d=d; }
    /** Laufenden Ablauf beenden (Start, V-Stick, Landen oder Mission uebernehmen). */
    void ende(){ lauf++; }
    void stopp(){ int n=++lauf; new Thread(()->{ try{ stoppen(n); }catch(InterruptedException e){} },"stopp").start(); }
    void landen(){ int n=++lauf; new Thread(()->{ try{ sofortLanden(n); }catch(InterruptedException e){} },"sofort-landen").start(); }

    private boolean landet(){ int m=d.modus(); return m==LANDUNG||m==ZWANG; }
    /** Mission, Kreis und V-Stick abbrechen, bis der Controller steuert. */
    private boolean abbrechen(int n) throws InterruptedException {
        for(int i=0;i<6&&n==lauf;i++){ long t=d.jetzt();
            d.sende(0x86,1,"WP CANCEL"); d.sende(0x8b,1,"KREIS CANCEL"); d.sende(0x80,2,"CLOSE_GS"); d.warte(350);
            if(d.osdMs()>t+100 && d.steuert()==0 && d.modus()!=WEGPUNKTE && d.modus()!=KREIS) return true; }
        return false; }
    void stoppen(int n) throws InterruptedException {
        if(!d.verbunden()){ d.melde("Keine Verbindung: Pause-Taste am Controller drücken"); return; }
        d.melde("STOPP ...");
        if(!abbrechen(n)){ if(n==lauf) d.melde("STOPP NICHT bestätigt: Pause-Taste am Controller drücken"); return; }
        // 03/2a 0e = Landung abbrechen, 0c = Heimflug abbrechen (DJI-App-Code)
        for(int i=0;i<4&&n==lauf&&d.motoren()&&(landet()||d.modus()==HEIMFLUG);i++){ if(landet()) d.sende(0x2a,14,"LANDUNG ABBRECHEN"); else d.sende(0x2a,12,"HEIMFLUG ABBRECHEN"); d.warte(400); }
        if(n!=lauf) return;
        d.melde(!d.motoren()?"Gestoppt, Motoren sind aus":landet()?"Landung läuft weiter: linken Knüppel am Controller hoch":d.modus()==HEIMFLUG?"Heimflug läuft weiter: Pause-Taste am Controller drücken":"Gestoppt. Drohne schwebt, Controller steuert");
    }
    void sofortLanden(int n) throws InterruptedException {
        if(!d.verbunden()){ d.melde("Keine Verbindung: linken Knüppel am Controller ganz nach unten"); return; }
        if(!d.motoren()){ d.melde("Motoren sind aus"); return; }
        d.melde("SOFORT LANDEN ...");
        abbrechen(n);                                            // auch ohne Bestaetigung weiter: Landen geht vor
        for(int i=0;i<6&&n==lauf&&d.motoren()&&!landet();i++){ d.sende(0x2a,2,"LANDEN"); d.warte(500); }
        if(n!=lauf) return;
        if(d.motoren()&&!landet()){ d.melde("Landung NICHT bestätigt: linken Knüppel am Controller ganz nach unten"); return; }
        d.melde("Drohne landet. Abbruch: STOPP");
        // Bleibt sie beim Landen in der Luft stehen, wartet sie auf Bestaetigung: dann erzwingen.
        long steht=0;
        while(n==lauf&&d.verbunden()&&d.motoren()){
            if(!landet()){ d.warte(300); if(n==lauf&&d.motoren()&&!landet()) d.melde("Landung unterbrochen, Controller steuert"); if(!d.motoren()) break; return; }
            if(Math.abs(d.sinken())>0.2||d.modus()==ZWANG) steht=0; else if(steht==0) steht=d.jetzt();
            else if(d.jetzt()-steht>1500){ d.sende(0x2a,30,"LANDEN ERZWINGEN"); steht=0; }
            d.warte(100); }
        if(n==lauf) d.melde(d.motoren()?"Verbindung weg: linken Knüppel am Controller ganz nach unten":"Gelandet, Motoren aus");
    }
}
