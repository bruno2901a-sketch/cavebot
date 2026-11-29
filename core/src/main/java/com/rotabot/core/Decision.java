package com.rotabot.core;

/** One deterministic instruction emitted by Navigator. */
public final class Decision {
    public enum Action { WAIT, SEARCH_CURRENT_PIN, CLICK_CURRENT_PIN, ARRIVED, ADVANCE, PAUSE }
    public final Action action;
    public final int targetPin;
    public final String reason;

    public Decision(Action action, int targetPin, String reason) {
        this.action = action;
        this.targetPin = targetPin;
        this.reason = reason == null ? "" : reason;
    }

    @Override public String toString() { return action + " pin=" + targetPin + " reason=" + reason; }
}
