package de.mini4k.bruecke;

/** Entscheidet, wann ein Ton noetig ist, damit der Blick bei der Drohne bleiben kann. Ohne Android, damit pruefbar. */
final class Warner {
    static final int KEIN=0, ZIEL=1, ENDE=2, AKKU=3, FUNK=4;
    private boolean flog=false, verfolgt=false; private long akkuMs=-60000, funkMs=-60000;
    /** Alle 250 ms. automatik = ein Programm oder eine Mission steuert, datenAlter = Alter der Flugdaten in ms. Wichtigstes zuerst. */
    int pruefe(long t,boolean motoren,boolean automatik,boolean folgt,int zustand,int akku,int noetig,long datenAlter){
        boolean ende=flog&&!automatik, weg=automatik&&folgt&&verfolgt&&(zustand==Spuren.SUCHT||zustand==Spuren.VERLOREN); flog=automatik; if(zustand==Spuren.VERFOLGT) verfolgt=true; else if(weg||!folgt) verfolgt=false;
        if(motoren&&datenAlter>1500&&datenAlter<60000){ if(t-funkMs<4000) return KEIN; funkMs=t; return FUNK; }
        if(ende) return ENDE; if(weg) return ZIEL;
        if(motoren&&akku>0&&akku<=noetig+3&&t-akkuMs>=30000){ akkuMs=t; return AKKU; }
        return KEIN; }
}
