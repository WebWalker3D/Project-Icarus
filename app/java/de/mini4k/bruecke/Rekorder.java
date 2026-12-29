package de.mini4k.bruecke;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.function.LongSupplier;
import java.util.zip.*;

/** Messschrieb: jedes Byte von und zur Drohne (ohne Bilddaten), dazu Regler, Erkennung, Einstellungen und Bedienung, alles mit derselben Uhr.
 *  Wer etwas meldet, wartet nie: voller Puffer = Eintrag faellt weg und wird gezaehlt. Geschrieben wird in eigenem Thread. Enthaelt Koordinaten und Seriennummern.
 *  Datei: gzip, darin "M4KM1\n", dann je Eintrag Typ (1 Byte), Zeit in us (8), Laenge (4), Inhalt; Zahlen gross zuerst. Lesen mit app/messung/messung.py. */
final class Rekorder {
    /** R empfangen, T gesendet (4 Byte Schreibdauer in us davor), X Datenkanal, S Reglerschritt, B Bildauswertung, V Bild angekommen, D Bild gezeigt, L Meldung, E Einstellungen, G Geraet, U Beruehrung, M Merker, Z Verlust/Ende */
    static final String ARTEN="RTXSBVDLEGUMZ"; static final long GROSS=400L<<20, PLATZ=300L<<20;
    static LongSupplier uhrUs=()->System.nanoTime()/1000;
    private static final class Satz { final char typ; final long t; final byte[] d; Satz(char typ,long t,byte[] d){ this.typ=typ; this.t=t; this.d=d; } }
    private static final int VOLL=20000; private static volatile BlockingQueue<Satz> q; private static volatile File datei; private static volatile Thread th; private static final java.util.concurrent.atomic.AtomicInteger weg=new java.util.concurrent.atomic.AtomicInteger();
    static volatile long seitUs=0; static volatile int verloren=0; /** Grund, falls die Aufzeichnung von selbst geendet hat */ static volatile String fehler=null;
    static boolean an(){ return q!=null; } static File datei(){ return datei; }

    static void satz(char typ,byte[] d){ satz(typ,uhrUs.getAsLong(),d); }
    static void satz(char typ,long t,byte[] d){ BlockingQueue<Satz> z=q; if(z!=null&&!z.offer(new Satz(typ,t,d))){ weg.incrementAndGet(); verloren++; } }
    static void text(char typ,String s){ if(q!=null) satz(typ,s.getBytes(StandardCharsets.UTF_8)); }
    /** b wird kopiert */ static void teil(char typ,byte[] b,int o,int n){ if(q!=null) satz(typ,java.util.Arrays.copyOfRange(b,o,o+n)); }
    static void zahlen(char typ,long... v){ if(q==null) return; java.nio.ByteBuffer b=java.nio.ByteBuffer.allocate(8*v.length); for(long x:v) b.putLong(x); satz(typ,b.array()); }
    /** Gesendeter Rahmen: t = Beginn des Schreibens */
    static void gesendet(long t,byte[] f){ if(q==null) return; satz('T',t,java.nio.ByteBuffer.allocate(4+f.length).putInt((int)Math.min(Integer.MAX_VALUE,uhrUs.getAsLong()-t)).put(f).array()); }

    /** Null = laeuft, sonst der Grund, warum nicht. */
    static synchronized String los(File ordner,String name){ if(q!=null) return null; if(th!=null&&th.isAlive()) return "Die letzte Messung wird noch gespeichert"; ordner.mkdirs(); if(ordner.getUsableSpace()<PLATZ) return "Zu wenig Speicher frei";
        File f=new File(ordner,name); OutputStream o; try { o=new FileOutputStream(f); } catch(IOException e){ return "Datei geht nicht auf: "+e.getMessage(); }
        final BlockingQueue<Satz> z=new ArrayBlockingQueue<>(VOLL); weg.set(0); verloren=0; fehler=null; datei=f; seitUs=uhrUs.getAsLong(); Thread t=new Thread(()->schreibe(f,o,z),"messung"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY); th=t; q=z; t.start(); return null; }
    /** Hoert auf und schreibt den Rest weg. Wartet hoechstens ms. */
    static synchronized void ende(long ms){ q=null; Thread t=th; if(t!=null&&ms>0) try { t.join(ms); } catch(InterruptedException e){ Thread.currentThread().interrupt(); } }

    private static void schreibe(File f,OutputStream roh,BlockingQueue<Satz> z){ String aus=null;
        try(DataOutputStream w=new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(roh,32768,true){{ def.setLevel(Deflater.BEST_SPEED); }},32768))){ w.writeBytes("M4KM1\n"); long geleert=System.nanoTime();
            while(true){ boolean schluss=q!=z; Satz s=z.poll(schluss?0:200,TimeUnit.MILLISECONDS); if(s!=null) schreibe(w,s); else if(schluss) break;
                int v=weg.getAndSet(0); if(v>0) schreibe(w,new Satz('Z',uhrUs.getAsLong(),("verloren "+v).getBytes(StandardCharsets.UTF_8)));
                if(System.nanoTime()-geleert>1000000000L){ w.flush(); geleert=System.nanoTime(); /* bei einem Absturz fehlt hoechstens die letzte Sekunde */ if(q==z){ if(f.length()>GROSS) aus="Datei voll"; else if(f.getUsableSpace()<PLATZ/2) aus="Speicher fast voll"; if(aus!=null) q=null; } } }
            schreibe(w,new Satz('Z',uhrUs.getAsLong(),(aus==null?"ende":"ende "+aus).getBytes(StandardCharsets.UTF_8)));
        } catch(Throwable e){ aus="Schreibfehler: "+e.getMessage(); }
        if(q==z) q=null; if(aus!=null) fehler=aus; }
    private static void schreibe(DataOutputStream w,Satz s) throws IOException { w.writeByte(s.typ); w.writeLong(s.t); w.writeInt(s.d.length); w.write(s.d); }
}
