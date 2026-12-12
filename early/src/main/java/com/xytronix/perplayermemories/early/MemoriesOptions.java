package com.xytronix.perplayermemories.early;

public final class MemoriesOptions {

    private static volatile boolean sharedFloor = true;
    private static volatile int[] teleporterLimits = new int[0];
    private static volatile boolean perPlayerTeleporterLimit = true;

    private MemoriesOptions() {}

    public static boolean sharedFloor() {
        return sharedFloor;
    }

    public static int[] teleporterLimits() {
        return teleporterLimits;
    }

    public static boolean perPlayerTeleporterLimit() {
        return perPlayerTeleporterLimit;
    }

    public static void set(boolean sharedFloor, int[] teleporterLimits, boolean perPlayerTeleporterLimit) {
        MemoriesOptions.sharedFloor = sharedFloor;
        MemoriesOptions.teleporterLimits = teleporterLimits.clone();
        MemoriesOptions.perPlayerTeleporterLimit = perPlayerTeleporterLimit;
    }
}
