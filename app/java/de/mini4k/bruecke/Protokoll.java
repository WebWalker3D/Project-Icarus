package de.mini4k.bruecke;

import android.util.Log;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

/** Flugprotokoll als Datei: alles, was ins Systemprotokoll geht, dazu Abstuerze. Geschrieben wird in eigenem Thread; wer etwas meldet, wartet nie.
 *  Liegt im App-Ordner (Android/data/.../files/flug), je App-Start eine Datei, die letzten 12 bleiben. Koordinaten stehen nicht darin, nur Meter ab Startpunkt. */
final class Protokoll {
    private static final int BEHALTEN=12; private static final long GROSS=12<<20;
    private static final BlockingQueue<String> q=new ArrayBlockingQueue<>(4000); private static volatile File datei; private static volatile int verloren=0;
    static void i(String tag,String t){ Log.i(tag,t); merke(t); }
    static void e(String tag,String t,Throwable x){ Log.e(tag,t,x); merke("FEHLER "+t+" "+Log.getStackTraceString(x)); }
    private static void merke(String t){ Rekorder.text('L',t); if(datei!=null&&!q.offer(System.currentTimeMillis()+" "+t)) verloren++; }
    static File datei(){ return datei; }

    static synchronized void an(File ordner){ if(datei!=null||ordner==null) return; ordner.mkdirs(); File[] alt=ordner.listFiles((d,n)->n.startsWith("flug-")); if(alt!=null){ Arrays.sort(alt); for(int i=0;i<=alt.length-BEHALTEN;i++) alt[i].delete(); }
        final File f=new File(ordner,"flug-"+new SimpleDateFormat("yyyyMMdd-HHmmss",Locale.ROOT).format(new Date())+".txt"); datei=f; Thread t=new Thread(()->schreibe(f),"protokoll"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY); t.start();
        final Thread.UncaughtExceptionHandler vor=Thread.getDefaultUncaughtExceptionHandler(); Thread.setDefaultUncaughtExceptionHandler((th,x)->{ merke("ABSTURZ in "+th.getName()+" "+Log.getStackTraceString(x)); try{ for(int i=0;i<20&&!q.isEmpty();i++) Thread.sleep(25); Thread.sleep(60); }catch(InterruptedException e){} if(vor!=null) vor.uncaughtException(th,x); }); }
    private static void schreibe(File f){ SimpleDateFormat z=new SimpleDateFormat("HH:mm:ss.SSS ",Locale.ROOT); long n=0;
        try(Writer w=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(f),"UTF-8"),16384)){ boolean offen=false;
            while(n<GROSS){ String s=q.poll(offen?40:5000,TimeUnit.MILLISECONDS); if(s==null){ if(offen){ w.flush(); offen=false; } continue; }
                int k=s.indexOf(' '); String t=z.format(new Date(Long.parseLong(s.substring(0,k))))+s.substring(k+1)+"\n"; if(verloren>0){ t+="("+verloren+" Zeilen verloren)\n"; verloren=0; } w.write(t); n+=t.length(); offen=true; }
            w.write("Datei voll\n"); } catch(Exception e){ Log.e(MainActivity.TAG,"PROTOKOLL",e); } datei=null; q.clear(); }
}
