package com.xytronix.perplayermemories.early;

public final class MemoriesOptions {

    private static volatile boolean sharedFloor = true;
    private static volatile int[] teleporterLimits = new int[0];

    private MemoriesOptions() {}

    public static boolean sharedFloor() {
        return sharedFloor;
    }

    public static int[] teleporterLimits() {
        return teleporterLimits;
    }

    public static void set(boolean sharedFloor, int[] teleporterLimits) {
        MemoriesOptions.sharedFloor = sharedFloor;
        MemoriesOptions.teleporterLimits = teleporterLimits.clone();
    }
}
