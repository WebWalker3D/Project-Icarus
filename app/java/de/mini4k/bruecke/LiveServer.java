package de.mini4k.bruecke;

import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

/** Sendet das Livebild als http://<tablet>:8090/live.ts ins lokale Netz. Nur an, solange der Nutzer LIVE einschaltet. */
final class LiveServer {
    static final int PORT=8090, MAX=4;
    private final List<Zuschauer> z=new CopyOnWriteArrayList<>();
    private volatile ServerSocket ss;
    private static final long HAENGT=8000;
    private static final class Stueck { final BildTeiler.Bild b; final long us; final boolean vor; Stueck(BildTeiler.Bild b,long us,boolean vor){ this.b=b; this.us=us; this.vor=vor; } }
    private static final Stueck ENDE=new Stueck(null,0,false);
    private static final class Zuschauer { final ArrayBlockingQueue<Stueck> q=new ArrayBlockingQueue<>(120); final Socket c; boolean wartet=true, h264; /** Beginn des laufenden Schreibens in ns, 0 = keins */ volatile long schreibt=0; Zuschauer(Socket c){ this.c=c; } }

    synchronized void start() throws java.io.IOException {
        if(ss!=null) return; ServerSocket s=new ServerSocket(); s.setReuseAddress(true); s.bind(new java.net.InetSocketAddress(PORT)); ss=s;
        new Thread(()->{ while(ss==s) try{ Socket c=s.accept(); new Thread(()->bediene(c),"live-zuschauer").start(); }catch(Exception e){ break; } },"live-server").start();
    }
    synchronized void stopp(){ ServerSocket s=ss; ss=null; try{ if(s!=null) s.close(); }catch(Exception e){} for(Zuschauer x:z){ x.q.clear(); x.q.offer(ENDE); } }
    boolean an(){ return ss!=null; }
    int zuschauer(){ return z.size(); }

    /** Aufruf im USB-Empfang: nur einreihen, verpackt wird beim Zuschauer. */
    void bild(BildTeiler.Bild b,long us){
        if(ss==null||z.isEmpty()) return;
        long t=System.nanoTime();
        for(Zuschauer x:z){ long s=x.schreibt; if(s!=0&&t-s>HAENGT*1000000L){ z.remove(x); trenne(x.c); continue; }          // nimmt nichts mehr an (WLAN weg): Platz freigeben
            if(x.h264!=b.h264) x.wartet=true; if(x.wartet&&!b.schluessel) continue;
            boolean vor=x.wartet&&b.vorspann!=null; x.wartet=false; x.h264=b.h264;
            if(!x.q.offer(new Stueck(b,us,vor))){ x.q.clear(); x.wartet=true; } }       // zu langsam: bis zum naechsten Schluesselbild aussetzen
    }
    private static void trenne(Socket c){ new Thread(()->{ try{ c.close(); }catch(Exception e){} },"live-trennen").start(); }
    private void bediene(Socket c){
        Zuschauer x=null;
        try { InetAddress a=c.getInetAddress(); c.setSoTimeout(5000); c.setTcpNoDelay(true);
            if(!(a.isSiteLocalAddress()||a.isLoopbackAddress()||a.isLinkLocalAddress())) return;   // nur lokales Netz
            java.io.BufferedReader r=new java.io.BufferedReader(new java.io.InputStreamReader(c.getInputStream(),"ISO-8859-1"),2048);
            String zeile=r.readLine(); if(zeile==null) return; for(int i=0;i<60;i++){ String h=r.readLine(); if(h==null||h.isEmpty()) break; }
            OutputStream o=c.getOutputStream();
            if(!zeile.startsWith("GET /live.ts")){ byte[] t=(Sprache.t("Livebild: diese Adresse mit /live.ts in VLC oeffnen (Medien, Netzwerkstream).")+"\n").getBytes("UTF-8");
                o.write(("HTTP/1.1 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: "+t.length+"\r\nConnection: close\r\n\r\n").getBytes()); o.write(t); return; }
            if(z.size()>=MAX){ o.write("HTTP/1.1 503 Voll\r\nConnection: close\r\n\r\n".getBytes()); return; }
            o.write("HTTP/1.1 200 OK\r\nContent-Type: video/mp2t\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n".getBytes()); o.flush();
            x=new Zuschauer(c); z.add(x); TsPacker ts=new TsPacker();
            while(ss!=null){ Stueck p=x.q.poll(30,TimeUnit.SECONDS); if(p==null) continue; if(p==ENDE) break; byte[] v=p.vor?ts.bild(p.b.vorspann,true,p.b.h264,p.us-20000):null, w=ts.bild(p.b.daten,p.b.schluessel,p.b.h264,p.us); x.schreibt=Math.max(1,System.nanoTime()); if(v!=null) o.write(v); o.write(w); o.flush(); x.schreibt=0; }
        } catch(Exception e){} finally { if(x!=null) z.remove(x); try{ c.close(); }catch(Exception e){} }
    }
}
