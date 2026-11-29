package com.rotabot.core;

/**
 * Pure state machine. Per-frame image recognition is supplied as observations;
 * this class never performs I/O, sleeps, or reads a system clock.
 */
public final class Navigator {
    public static final class Observation {
        public final boolean pinVisible;
        public final boolean liveGreen;
        public final boolean clickWasSent;
        public final boolean minimapMoved;
        public final boolean minimapStopped;
        public final double distancePixels;
        public final int consecutiveMissingFrames;

        public Observation(boolean pinVisible, boolean liveGreen, boolean clickWasSent,
                           boolean minimapMoved, boolean minimapStopped, double distancePixels,
                           int consecutiveMissingFrames) {
            this.pinVisible = pinVisible;
            this.liveGreen = liveGreen;
            this.clickWasSent = clickWasSent;
            this.minimapMoved = minimapMoved;
            this.minimapStopped = minimapStopped;
            this.distancePixels = distancePixels;
            this.consecutiveMissingFrames = consecutiveMissingFrames;
        }
    }

    private final CoreConfig config;
    private final CoreLogger logger;
    private int target;
    private int arrivalFrames;
    private long segmentStartedAt = -1L;
    private long lastClickAt = -1L;
    private boolean clickedThisSegment;
    private boolean movementAfterClick;

    public Navigator(CoreConfig config, CoreLogger logger) {
        if (config == null) throw new IllegalArgumentException("config is required");
        config.validate();
        this.config = config;
        this.logger = logger;
        this.target = config.firstPin;
    }

    public synchronized int targetPin() { return target; }

    public synchronized void reset(long tMs) {
        target = config.firstPin;
        arrivalFrames = 0;
        segmentStartedAt = tMs;
        lastClickAt = -1L;
        clickedThisSegment = false;
        movementAfterClick = false;
        log(tMs, "RESET", "target=" + target);
    }

    public synchronized Decision step(Observation o, long tMs) {
        if (o == null) throw new IllegalArgumentException("observation is required");
        if (segmentStartedAt < 0L) segmentStartedAt = tMs;
        if (o.clickWasSent) { clickedThisSegment = true; lastClickAt = tMs; }
        if (o.minimapMoved && clickedThisSegment) movementAfterClick = true;

        boolean near = o.distancePixels >= 0 && o.distancePixels <= config.arrivalTolerancePixels;
        boolean visibleArrival = o.liveGreen && near;
        boolean stoppedArrival = clickedThisSegment && movementAfterClick && o.minimapStopped && near;
        boolean hiddenArrival = clickedThisSegment && movementAfterClick
                && o.consecutiveMissingFrames >= config.hiddenPinFrames
                && tMs - segmentStartedAt >= config.forceArrivalAfterMs;

        if (visibleArrival) arrivalFrames++; else arrivalFrames = 0;
        if (arrivalFrames >= config.arrivalFrames || stoppedArrival || hiddenArrival) {
            String why = hiddenArrival ? "HIDDEN_PIN_AFTER_CLICK_AND_MOVEMENT"
                    : stoppedArrival ? "STOPPED_AFTER_MOVEMENT" : "GREEN_PROXIMITY_CONFIRMED";
            log(tMs, "ARRIVED", why);
            int arrived = target;
            advance();
            return new Decision(Decision.Action.ADVANCE, arrived, why);
        }

        if (!o.pinVisible && !o.liveGreen) {
            if (o.consecutiveMissingFrames >= config.hiddenPinFrames && !config.allowSkip) {
                return new Decision(Decision.Action.PAUSE, target, "PIN_MISSING_NO_SKIP");
            }
            return new Decision(Decision.Action.SEARCH_CURRENT_PIN, target, "FRESH_SEARCH_ONLY");
        }

        if (o.pinVisible && !clickedThisSegment) {
            return new Decision(Decision.Action.CLICK_CURRENT_PIN, target, "CURRENT_PIN_FRESH_DETECTION");
        }
        if (clickedThisSegment && lastClickAt >= 0L && tMs - lastClickAt >= config.recliqueWithoutMovementMs
                && !movementAfterClick && o.pinVisible) {
            return new Decision(Decision.Action.CLICK_CURRENT_PIN, target, "RECLICK_CURRENT_PIN");
        }
        return new Decision(Decision.Action.WAIT, target, "WAIT_FOR_PROGRESS_OR_ARRIVAL");
    }

    private void advance() {
        if (config.forward) target = target >= config.totalPins ? 1 : target + 1;
        else target = target <= 1 ? config.totalPins : target - 1;
        arrivalFrames = 0;
        segmentStartedAt = -1L;
        lastClickAt = -1L;
        clickedThisSegment = false;
        movementAfterClick = false;
    }

    private void log(long tMs, String event, String detail) {
        if (logger != null) logger.log(tMs, event, detail);
    }
}
