package de.mini4k.bruecke;

/** Passt beim Fliegen mit den Bildschirmknueppeln auf: Greift der Pilot zum Controller oder nimmt die Drohne die App nicht mehr an, bekommt er die Steuerung sofort ganz zurueck.
 *  Frueher sendete die App einfach weiter. Am 29.12.2026 bremste die Drohne dadurch immer wieder, sobald sie zurueck im erlaubten Umkreis war, obwohl laengst mit dem Controller geflogen wurde. */
final class Wache {
    static final double GRIFF=0.25; /** So lange (ms) darf der Modus fehlen: nach der Uebernahme und bevor er zum ersten Mal da war. */ static final int WEG=400, NIE=1500; static final int LANDUNG=12, ZWANG=33, HEIM=15;
    private long weg=0, fremd=0; private boolean war=false;
    /** Bildschirmknueppel eingeschaltet. */
    synchronized void an(){ weg=fremd=0; war=false; }
    /** Alle 50 ms. null = alles gut, sonst der Grund fuer die Rueckgabe. luft = Drohne in der Luft, modus mit Bit 7 = kein Kontakt zum Controller, knueppel = Ausschlag am Controller (-1 = unbekannt), abweisung = was die Drohne dazu meldet oder null. */
    synchronized String pruefe(long t,long osdMs,boolean luft,int modus,int steuert,double knueppel,boolean schalter,String abweisung){
        if(knueppel>GRIFF) return "Knüppel am Controller bewegt: du steuerst";
        if(t-osdMs>600){ weg=fremd=0; return null; }                                          // alte Flugdaten sagen nichts ueber jetzt
        if(steuert!=1){ if(fremd==0) fremd=t; if(t-fremd>=250) return schalter?"Schalter am Controller umgelegt: du steuerst":"Controller hat übernommen"; } else fremd=0;
        if(modus==Flieger.JOYSTICK){ war=true; weg=0; return null; }
        if(!luft||modus==10||modus==11||modus==41){ weg=0; return null; }                      // am Boden und beim Start gilt noch kein JOYSTICK-Modus
        if(weg==0) weg=t; if(t-weg<(war?WEG:NIE)) return null;
        return modus==HEIM?"Drohne fliegt von selbst zum Startpunkt":modus==LANDUNG||modus==ZWANG?"Drohne landet von selbst":(modus&0x80)!=0?"Drohne hat keinen Kontakt zum Controller":abweisung!=null?abweisung:"Controller steuert: Drohne nimmt die Bildschirmknüppel nicht an"; }
}
