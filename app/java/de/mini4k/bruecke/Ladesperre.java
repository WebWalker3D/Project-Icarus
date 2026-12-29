package de.mini4k.bruecke;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** Solange der Controller verbunden ist, nimmt das Geraet keinen Strom von ihm (nur mit Root). Der Controller-Akku reicht so laenger.
 *  Eine Root-Shell haelt die Sperre und hebt sie von selbst auf: Verbindung weg, App beendet oder abgestuerzt, Akku des Geraets unter 15 % (ab 20 % wieder gesperrt). Ein Neustart des Geraets loescht sie ebenfalls. */
final class Ladesperre {
    static final int AKKU_AUF=15, AKKU_ZU=20;
    private static final String AKKU="/sys/class/power_supply/battery/";
    private Process p; private boolean soll=false; volatile String stand="frei";

    static String skript(int pid){ return "N="+AKKU+"input_suspend; [ -e $N ] || { echo fehlt; exit 0; }; trap '' HUP PIPE; trap 'echo 0 > $N' EXIT; trap 'exit 0' TERM INT; w=1; a=; "
        +"while [ -d /proc/"+pid+" ]; do c=$(cat "+AKKU+"capacity); [ \"$c\" -le "+AKKU_AUF+" ] && w=0; [ \"$c\" -ge "+AKKU_ZU+" ] && w=1; [ \"$(cat $N)\" = $w ] || echo $w > $N; "
        +"[ \"$a\" = $w ] || { a=$w; echo $w; }; read -t 3 x; [ $? = 142 ] || break; done"; }       // 142 = nur die Wartezeit um; Zeile oder Ende der Leitung = aufheben

    synchronized void setze(boolean an){ if(an==soll) return; soll=an; if(!an){ ende(); return; }
        new Thread(this::lauf,"ladesperre").start(); }
    private void ende(){ Process x=p; p=null; stand="frei"; if(x!=null) try{ x.getOutputStream().close(); }catch(Exception e){} }

    private void lauf(){ Process x=null; String s="kein Root";
        try { synchronized(this){ if(!soll||p!=null) return; x=p=new ProcessBuilder("su","-c",skript(android.os.Process.myPid())).redirectErrorStream(true).start(); }
            BufferedReader r=new BufferedReader(new InputStreamReader(x.getInputStream())); String z;
            while((z=r.readLine())!=null){ s=z.equals("1")?"gesperrt":z.equals("0")?"frei, Akku unter "+AKKU_AUF+" %":z.equals("fehlt")?"geht auf diesem Gerät nicht":"kein Root"; Protokoll.i(MainActivity.TAG,"LADESPERRE "+s); synchronized(this){ if(p==x) stand=s; } }
        } catch(Exception e){ Protokoll.i(MainActivity.TAG,"LADESPERRE "+e); }
        synchronized(this){ if(p==x||x==null&&soll){ p=null; soll=false; stand=s.equals("gesperrt")?"frei":s; } } }
}
