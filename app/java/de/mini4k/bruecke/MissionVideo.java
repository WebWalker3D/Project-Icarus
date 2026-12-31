package de.mini4k.bruecke;

/** Tracks recording ownership independently of Android, USB and the UI. */
final class MissionVideo {
    enum Action { NONE, START, STOP, WARN }
    private enum State { IDLE, WAITING, REQUESTED, RECORDING }
    private State state = State.IDLE;
    private int from;
    private boolean untilEnd;
    private long requestedAt;

    synchronized void reset() { state = State.IDLE; }

    synchronized Action begin(int reached, boolean circle, boolean immediate,
                              boolean recording, long now) {
        from = reached;
        untilEnd = circle;
        state = State.WAITING;
        return immediate ? start(recording, now) : Action.NONE;
    }

    private Action start(boolean recording, long now) {
        // The pilot can start recording between mission launch and the first point.
        if (recording) {
            reset();
            return Action.NONE;
        }
        state = State.REQUESTED;
        requestedAt = now;
        return Action.START;
    }

    synchronized Action tick(boolean flying, int reached, int count, boolean recording, long now) {
        if (state == State.IDLE) return Action.NONE;
        if (state == State.WAITING) {
            if (!flying || recording) reset();
            else if (reached != from) return start(false, now);
            return Action.NONE;
        }
        if (recording) state = State.RECORDING;
        if (state == State.RECORDING && !recording) {
            reset(); // Never claim a later recording after this one ends.
            return Action.NONE;
        }
        if (state == State.REQUESTED && now - requestedAt > 4000) {
            reset();
            return Action.WARN;
        }
        if (!flying || (!untilEnd && reached >= count)) {
            reset();
            return Action.STOP;
        }
        return Action.NONE;
    }

    synchronized boolean active() { return state != State.IDLE; }
}
