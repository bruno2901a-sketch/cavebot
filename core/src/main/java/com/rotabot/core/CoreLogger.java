package com.rotabot.core;

/** Log do núcleo. O app Android liga isto ao LogRota; os testes ligam ao System.out. */
public interface CoreLogger {
    void log(String msg);
    CoreLogger NOP = msg -> { };
}
