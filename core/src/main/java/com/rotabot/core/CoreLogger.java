package com.rotabot.core;

/** Logging boundary supplied by the Android adapter or CLI. */
public interface CoreLogger {
    void log(long tMs, String event, String detail);
}
