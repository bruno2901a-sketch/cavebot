package com.rotabot.cli;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.Arrays;

/** CSV replay entry point. Expected header: tMs,pinVisible,liveGreen,clickWasSent,minimapMoved,minimapStopped,distancePixels,missingFrames */
public final class Replay {
    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("usage: Replay <decisions.csv>");
        try (BufferedReader reader = new BufferedReader(new FileReader(args[0]))) {
            String line; boolean header = true; int row = 0;
            while ((line = reader.readLine()) != null) {
                if (header) { header = false; continue; }
                if (line.trim().isEmpty()) continue;
                String[] c = line.split(",");
                if (c.length != 8) throw new IllegalArgumentException("invalid CSV row " + (++row) + ": " + Arrays.toString(c));
                row++;
                System.out.println("ROW " + row + " tMs=" + c[0]);
            }
        }
    }
}
