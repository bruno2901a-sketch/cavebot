package com.rotabot.core;

/** Platform-independent navigation configuration. All time values are milliseconds. */
public final class CoreConfig {
    public int totalPins = 20;
    public int firstPin = 1;
    public boolean forward = true;
    public boolean allowSkip = false;
    public int arrivalFrames = 2;
    public int hiddenPinFrames = 24;
    public long recliqueWithoutMovementMs = 500L;
    public long stabilizationMs = 200L;
    public long forceArrivalAfterMs = 5000L;
    public int greenMinG = 225;
    public int greenMaxR = 59;
    public int greenMaxB = 59;
    public double greenLiveFraction = 0.35;
    public int greenLivePixels = 100;
    public double trackingGreenLiveFraction = 0.30;
    public int trackingGreenLivePixels = 40;
    public double arrivalTolerancePixels = 3.0;

    public void validate() {
        if (totalPins < 1 || totalPins > 20) throw new IllegalArgumentException("totalPins must be 1..20");
        if (firstPin < 1 || firstPin > totalPins) throw new IllegalArgumentException("firstPin outside route");
        if (arrivalFrames < 1 || hiddenPinFrames < 1) throw new IllegalArgumentException("frame limits must be positive");
        if (recliqueWithoutMovementMs < 0 || stabilizationMs < 0 || forceArrivalAfterMs < 0) {
            throw new IllegalArgumentException("time limits must not be negative");
        }
        if (greenMinG < 0 || greenMinG > 255 || greenMaxR < 0 || greenMaxR > 255 || greenMaxB < 0 || greenMaxB > 255) {
            throw new IllegalArgumentException("RGB thresholds must be 0..255");
        }
        if (greenLiveFraction < 0 || greenLiveFraction > 1 || trackingGreenLiveFraction < 0 || trackingGreenLiveFraction > 1) {
            throw new IllegalArgumentException("green fractions must be 0..1");
        }
    }
}
