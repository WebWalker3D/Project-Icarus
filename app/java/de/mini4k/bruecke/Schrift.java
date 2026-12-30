package de.mini4k.bruecke;

import android.graphics.Typeface;

/** Die Schriften der Oberflaeche an einer Stelle. NORMAL ist null, solange die Schrift des Geraets genommen wird. */
final class Schrift {
    static Typeface FETT=Typeface.create("sans-serif-medium",0), NORMAL=null;
    /** Am Handy ausdruecklich halbfett. MIUI/HyperOS liefert fuer 500, 600, 700 und "fett" denselben duennen Schnitt (am Redmi Note 11S verglichen),
     *  ueber dem Livebild kaum lesbar. Dort kommt Roboto deshalb direkt aus der Datei, die jedes Android mitbringt. */
    static void handy(){ if(android.os.Build.VERSION.SDK_INT<28) return; FETT=Typeface.create(Typeface.DEFAULT,600,false);
        if(!new java.io.File("/system/fonts/MiSansVF.ttf").exists()) return; Typeface f=roboto(600), n=roboto(430); if(f!=null&&n!=null){ FETT=f; NORMAL=n; } else FETT=Typeface.create(Typeface.DEFAULT,900,false); }
    private static Typeface roboto(int gewicht){ try { return new Typeface.Builder("/system/fonts/Roboto-Regular.ttf").setFontVariationSettings("'wght' "+gewicht).build(); } catch(RuntimeException e){ return null; } }
}
