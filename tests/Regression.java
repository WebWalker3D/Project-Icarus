package de.mini4k.bruecke;

import static de.mini4k.bruecke.MissionVideo.Action.*;

/** Headless checks against production classes. No USB or Android dependencies. */
public final class Regression implements Flieger.Drohne {
    private long time = 10000;
    private boolean released;
    public long jetzt() { return time; }
    public long osdMs() { return 10000; }
    public boolean motoren() { return true; }
    public int modus() { return Flieger.JOYSTICK; }
    public int steuert() { return 1; }
    public int akku() { return 90; }
    public int sats() { return 16; }
    public double la() { return 45; }
    public double lo() { return -72; }
    public double hoehe() { return 10; }
    public double kurs() { return 0; }
    public double vNord() { return 0; }
    public double vOst() { return 0; }
    public double vHoch() { return 0; }
    public long sdFrei() { return 10000; }
    public double knueppel() { return 0; }
    public void foto() { throw new AssertionError(); }
    public void melde(String text) {}
    public void neu() {}
    public void zurueck(boolean land) { released = true; }

    private void simulate() {
        Flieger controller = new Flieger(this);
        Flieger.Auftrag mission = new Flieger.Auftrag();
        mission.wp = new double[][]{{45.0001, -72, 10, Double.NaN}};
        assert controller.los(controller.nummer(), mission);
        controller.schritt();
        time += 601;
        float[] neutral = controller.schritt();
        assert neutral.length == 4;
        for (float axis : neutral) assert axis == 0;
        time += 2400;
        assert controller.schritt() == null;
        assert released && !controller.fliegt;
    }

    public static void main(String[] args) {
        MissionVideo v = new MissionVideo();
        assert v.begin(0, false, false, false, 0) == NONE;
        assert v.tick(true, 1, 3, true, 100) == NONE;
        assert v.tick(false, 3, 3, true, 200) == NONE;
        assert !v.active();
        assert v.begin(0, false, false, false, 0) == NONE;
        assert v.tick(true, 1, 3, false, 100) == START;
        assert v.tick(true, 3, 3, true, 300) == STOP;
        assert v.tick(false, 3, 3, true, 400) == NONE;
        assert v.begin(0, true, true, false, 0) == START;
        assert v.tick(true, 2, 2, true, 500) == NONE;
        assert v.tick(false, 2, 2, true, 600) == STOP;
        assert v.begin(0, false, true, false, 0) == START;
        assert v.tick(true, 0, 3, false, 4001) == WARN;
        assert v.tick(false, 1, 3, true, 5000) == NONE;
        assert v.begin(0, true, true, false, 0) == START;
        assert v.tick(true, 1, 2, true, 100) == NONE;
        assert v.tick(true, 1, 2, false, 200) == NONE;
        assert v.tick(false, 2, 2, true, 300) == NONE;
        new Regression().simulate();
        System.out.println("Mission video and simulated telemetry checks passed");
    }
}
