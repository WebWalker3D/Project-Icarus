package de.mini4k.bruecke;

/** Verpackt H.264-/H.265-Bilder als MPEG-TS (ein Programm, Video-PID 0x100), lesbar fuer VLC, OBS, ffmpeg. */
final class TsPacker {
    private int ccPat=0, ccPmt=0, ccV=0;
    private static final int[] CRC=new int[256];
    static { for(int i=0;i<256;i++){ int c=i<<24; for(int k=0;k<8;k++) c=(c<0)?(c<<1)^0x04C11DB7:c<<1; CRC[i]=c; } }

    private byte[] o; private int n;
    /** us = Zeitstempel in Mikrosekunden. Ergebnis: ganze TS-Pakete, direkt in ein Feld passender Laenge geschrieben. */
    byte[] bild(byte[] au,boolean schluessel,boolean h264,long us){
        int ges=14+au.length, mehr=Math.max(0,ges-176); o=new byte[188*(3+(mehr+183)/184)]; n=0; long takt=us*9/100;
        tabelle(0,ccPat++,PAT); tabelle(0x1000,ccPmt++,h264?PMT264:PMT265);          // PAT -> PMT 0x1000
        long pts=(takt+9000)&0x1ffffffffL;                                                                          // 100 ms Vorlauf
        byte[] k={0,0,1,(byte)0xe0,0,0,(byte)0x84,(byte)0x80,5,
            (byte)(0x21|((pts>>29)&0x0e)),(byte)(pts>>22),(byte)(((pts>>14)&0xfe)|1),(byte)(pts>>7),(byte)(((pts<<1)&0xfe)|1)};
        int i=0; boolean erst=true;
        while(i<ges){
            int q=n; n+=188; o[q]=0x47; o[q+1]=(byte)(0x01|(erst?0x40:0));
            int rest=ges-i, af=erst?8:0;                              // af = Laenge des Adaptionsfelds inkl. Laengenbyte
            if(184-af>rest) af=184-rest;
            o[q+3]=(byte)((af>0?0x30:0x10)|(ccV++&15));
            if(af>0){ o[q+4]=(byte)(af-1); if(af>1){ o[q+5]=(byte)(erst?(schluessel?0x50:0x10):0); int s=6;
                if(erst){ long c=takt&0x1ffffffffL; o[q+6]=(byte)(c>>25); o[q+7]=(byte)(c>>17); o[q+8]=(byte)(c>>9); o[q+9]=(byte)(c>>1); o[q+10]=(byte)(((c&1)<<7)|0x7e); o[q+11]=0; s=12; }
                for(;s<4+af;s++) o[q+s]=(byte)0xff; } }
            int l=184-af, z=q+4+af; if(erst){ System.arraycopy(k,0,o,z,14); System.arraycopy(au,0,o,z+14,l-14); } else System.arraycopy(au,i-14,o,z,l); i+=l; erst=false;
        }
        byte[] r=n==o.length?o:java.util.Arrays.copyOf(o,n); o=null; return r;
    }
    private static final byte[] PAT={0,(byte)0xb0,13,0,1,(byte)0xc1,0,0, 0,1,(byte)0xf0,0}, PMT264=pmt(0x1b), PMT265=pmt(0x24);              // 0x1b = H.264, 0x24 = H.265
    private static byte[] pmt(int art){ return new byte[]{2,(byte)0xb0,18,0,1,(byte)0xc1,0,0, (byte)0xe1,0,(byte)0xf0,0,(byte)art,(byte)0xe1,0,(byte)0xf0,0}; }
    private void tabelle(int pid,int cc,byte[] s){
        int q=n; n+=188; java.util.Arrays.fill(o,q,n,(byte)0xff);
        o[q]=0x47; o[q+1]=(byte)(0x40|(pid>>8)); o[q+2]=(byte)pid; o[q+3]=(byte)(0x10|(cc&15)); o[q+4]=0;
        System.arraycopy(s,0,o,q+5,s.length); int c=-1; for(byte b:s) c=(c<<8)^CRC[((c>>>24)^(b&0xff))&0xff];
        int e=q+5+s.length; o[e]=(byte)(c>>24); o[e+1]=(byte)(c>>16); o[e+2]=(byte)(c>>8); o[e+3]=(byte)c;
    }
}
