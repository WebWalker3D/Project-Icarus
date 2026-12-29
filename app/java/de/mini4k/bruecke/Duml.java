package de.mini4k.bruecke;

import java.util.ArrayList;
import java.util.List;

/** DUML-Codec, portiert aus duml.py / duml.go (byte-genau gegengeprueft).
 *  CRC8: Start 0x77, Polynom 0x8c. CRC16: Start 0x3692, Polynom 0x8408. */
public class Duml {

    private static final int[] T8 = tabelle(0x8c), T16 = tabelle(0x8408);
    private static int[] tabelle(int poly) {
        int[] t = new int[256];
        for (int k = 0; k < 256; k++) { int c = k; for (int i = 0; i < 8; i++) c = (c & 1) != 0 ? (c >> 1) ^ poly : c >> 1; t[k] = c; }
        return t;
    }

    public static int crc8(byte[] d, int off, int len) {
        int c = 0x77;
        for (int k = off; k < off + len; k++) c = T8[(c ^ d[k]) & 0xff];
        return c;
    }

    public static int crc16(byte[] d, int off, int len) {
        int c = 0x3692;
        for (int k = off; k < off + len; k++) c = (c >> 8) ^ T16[(c ^ d[k]) & 0xff];
        return c;
    }

    /** Baut ein DUML-Paket. */
    public static byte[] bauen(int src, int dst, int seq, int typ, int cset, int cid, byte[] daten) {
        if (daten == null) daten = new byte[0];
        int n = 13 + daten.length;
        byte[] k = new byte[n];
        int lenf = n | 0x400;
        k[0] = 0x55;
        k[1] = (byte) (lenf & 0xff);
        k[2] = (byte) ((lenf >> 8) & 0xff);
        k[3] = (byte) crc8(k, 0, 3);
        k[4] = (byte) src;
        k[5] = (byte) dst;
        k[6] = (byte) (seq & 0xff);
        k[7] = (byte) ((seq >> 8) & 0xff);
        k[8] = (byte) typ;
        k[9] = (byte) cset;
        k[10] = (byte) cid;
        System.arraycopy(daten, 0, k, 11, daten.length);
        int cr = crc16(k, 0, n - 2);
        k[n - 2] = (byte) (cr & 0xff);
        k[n - 1] = (byte) ((cr >> 8) & 0xff);
        return k;
    }

    /** USB-Rahmen fuer den DUML-Ausgangskanal (55 cc 49 57 + u32 Laenge). */
    public static byte[] usbFrame(byte[] p) {
        byte[] out = new byte[8 + p.length];
        out[0] = 0x55; out[1] = (byte) 0xcc; out[2] = 0x49; out[3] = 0x57;
        int L = p.length;
        out[4] = (byte) (L & 0xff);
        out[5] = (byte) ((L >> 8) & 0xff);
        out[6] = (byte) ((L >> 16) & 0xff);
        out[7] = (byte) ((L >> 24) & 0xff);
        System.arraycopy(p, 0, out, 8, p.length);
        return out;
    }

    public static class Paket {
        public int src, dst, seq, typ, set, id;
        public byte[] daten;
    }

    /** Alle gueltigen DUML-Pakete eines Blocks. */
    public static List<Paket> pakete(byte[] b, int len) {
        List<Paket> out = new ArrayList<>();
        int i = 0;
        while (i + 13 <= len) {
            if ((b[i] & 0xff) != 0x55 || crc8(b, i, 3) != (b[i + 3] & 0xff)) { i++; continue; }
            int n = ((b[i + 1] & 0xff) | ((b[i + 2] & 0xff) << 8)) & 0x3ff;
            if (n < 13 || i + n > len) { i++; continue; }
            int cr = (b[i + n - 2] & 0xff) | ((b[i + n - 1] & 0xff) << 8);
            if (crc16(b, i, n - 2) != cr) { i++; continue; }
            Paket p = new Paket();
            p.src = b[i + 4] & 0xff; p.dst = b[i + 5] & 0xff;
            p.seq = (b[i + 6] & 0xff) | ((b[i + 7] & 0xff) << 8);
            p.typ = b[i + 8] & 0xff; p.set = b[i + 9] & 0xff; p.id = b[i + 10] & 0xff;
            p.daten = new byte[n - 13];
            System.arraycopy(b, i + 11, p.daten, 0, n - 13);
            out.add(p);
            i += n;
        }
        return out;
    }

    /** USB-Strom-Reassembler: liefert DUML-Blöcke (Kanal 0x4957). Ein wachsender Puffer, kopiert wird nur der angefangene Rest. */
    public static class Strom {
        private byte[] buf = new byte[1 << 16];
        private int bis = 0;
        public int verworfen = 0;
        /** Empfaenger fuer Videobloecke (Kanal 0x4a57); darf nicht blockieren. */
        public interface Video { void block(byte[] b, int off, int n); }
        public Video video, sonst;

        public List<byte[]> rein(byte[] d, int dl) {
            if (bis + dl > buf.length) buf = java.util.Arrays.copyOf(buf, Math.max(buf.length * 2, bis + dl));
            System.arraycopy(d, 0, buf, bis, dl);
            bis += dl;
            List<byte[]> aus = new ArrayList<>(4);
            int i = 0;
            while (true) {
                int k = marke(i);
                if (k < 0) { int rest = bis > i && buf[bis - 1] == 0x55 ? 1 : 0; verworfen += bis - rest - i; i = bis - rest; break; }      // nichts Brauchbares: nicht aufheben
                if (bis < k + 8) { i = k; break; }
                int port = ((buf[k + 2] & 0xff) << 8) | (buf[k + 3] & 0xff);
                int n = (buf[k + 4] & 0xff) | ((buf[k + 5] & 0xff) << 8)
                        | ((buf[k + 6] & 0xff) << 16) | ((buf[k + 7] & 0xff) << 24);
                boolean known = port == 0x4957 || port == 0x4a57 || port == 0x3075;
                if (!known || n < 0 || n > (1 << 20)) { verworfen += 2; i = k + 2; continue; }
                if (bis < k + 8 + n) { i = k; break; }
                if (port == 0x4957) aus.add(java.util.Arrays.copyOfRange(buf, k + 8, k + 8 + n));
                else if (port == 0x4a57 && video != null) video.block(buf, k + 8, n);
                else if (port == 0x3075 && sonst != null) sonst.block(buf, k + 8, n);
                i = k + 8 + n;
            }
            if (i > 0) { System.arraycopy(buf, i, buf, 0, bis - i); bis -= i; }
            return aus;
        }

        private int marke(int von) {
            for (int i = von; i + 1 < bis; i++) if (buf[i] == 0x55 && buf[i + 1] == (byte) 0xcc) return i;
            return -1;
        }
    }

    private static final char[] Z = "0123456789abcdef".toCharArray();
    public static String hex(byte[] b, int max) {
        int n = Math.min(b.length, max);
        StringBuilder s = new StringBuilder(2 * n + 2);
        for (int i = 0; i < n; i++) s.append(Z[b[i] >> 4 & 15]).append(Z[b[i] & 15]);
        if (b.length > max) s.append("..");
        return s.toString();
    }
}
