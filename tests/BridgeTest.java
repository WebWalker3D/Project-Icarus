package de.mini4k.bruecke;

import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class BridgeTest {
    static Observation sample(long t) {
        return new Observation(t, 1000, 42, -72, 10, 11, 12, 13, 1, 2, -1, 8, 87, 1000, -32, 1000);
    }

    public static void main(String[] args) throws Exception {
        assert sample(1600).json().contains("\"lat_deg\":42.0");
        assert sample(1601).json().contains("\"flight\":null");
        assert sample(1501).json().contains("\"tilt_deg\":null");
        assert sample(6001).json().contains("\"battery_pct\":null");
        assert sample(999).json().contains("\"flight_age_ms\":null");
        try (ObservationBridge bridge = new ObservationBridge(0)) {
            try (Socket bad = new Socket("127.0.0.1", bridge.port())) {
                bad.setSoTimeout(2000);
                bad.getOutputStream().write(new byte[32]);
                assert bad.getInputStream().read() == -1;
            }
            System.out.println(bridge.port() + " " + bridge.token());
            long deadline = System.nanoTime() + 5000000000L;
            while (!bridge.connected() && System.nanoTime() < deadline) Thread.sleep(5);
            assert bridge.connected();
            for (int i = 0; i < 4; i++) {
                BildTeiler.Bild b = new BildTeiler.Bild();
                b.daten = Files.readAllBytes(Paths.get(args[i < 2 ? 0 : 1]));
                b.h264 = i < 2;
                b.schluessel = i % 2 == 1;
                bridge.offer(b, sample(1000 + i * 100));
            }
            System.in.read();
        }
    }
}
