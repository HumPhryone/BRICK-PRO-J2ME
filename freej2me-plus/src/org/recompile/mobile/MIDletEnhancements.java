/*
	This file is part of FreeJ2ME.

	FreeJ2ME is free software: you can redistribute it and/or modify
	it under the terms of the GNU General Public License as published by
	the Free Software Foundation, either version 3 of the License, or
	(at your option) any later version.

	FreeJ2ME is distributed in the hope that it will be useful,
	but WITHOUT ANY WARRANTY; without even the implied warranty of
	MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
	GNU General Public License for more details.

	You should have received a copy of the GNU General Public License
	along with FreeJ2ME.  If not, see http://www.gnu.org/licenses/
*/
package org.recompile.mobile;


public class MIDletEnhancements
{
    // A single monotonic virtual clock avoids rounding each millisecond and prevents
    // backward jumps when the menu changes rate or pauses the game.
    private static final long startNano = System.nanoTime();
    private static final long startMillis = System.currentTimeMillis();
    private static long lastReal = startNano;
    private static double virtualNanos;
    private static volatile float gameSpeed = 0f; // 0 preserves upstream standalone controls
    private static boolean clockPaused;
    private static float clockRate = 1f;

    private static float effectiveRate() {
        float rate = gameSpeed;
        if (rate > 0) return rate;
        if (MobilePlatform.pressedKeys[20]) return Mobile.fastForwardMultiplier > 0 ? Mobile.fastForwardMultiplier : 20f;
        if (Mobile.unlockFramerateHack > 2) return Mobile.limitFPS == 0 ? 20f : Mobile.limitFPS / 10f;
        return 1f;
    }

    private static void advanceClock() {
        long now = System.nanoTime();
        long elapsed = now - lastReal;
        if (!clockPaused && elapsed > 0) virtualNanos += elapsed * (double)clockRate;
        lastReal = now;
    }

    public static synchronized void setGameSpeed(float rate) {
        if (rate < 0.5f || rate > 3f || Float.isNaN(rate)) throw new IllegalArgumentException("Invalid speed");
        advanceClock();
        gameSpeed = rate;
        clockRate = rate;
    }
    public static float getGameSpeed() { return gameSpeed; }

    // Called at the actual pause/resume boundary (including the RetroArch menu).
    public static synchronized void pauseChanged(boolean paused) {
        advanceClock();
        clockPaused = paused;
        clockRate = effectiveRate();
    }

    public static float frameRateMultiplier() {
        return gameSpeed > 0 ? gameSpeed : (MobilePlatform.pressedKeys[20] ? 0f : 1f);
    }

    public static void drawSleep(long millis) throws InterruptedException { sleep(millis); }
    public static void sleep(long millis) throws InterruptedException {
        while (Mobile.isPaused) Thread.sleep(50);
        if (millis < 0) { Thread.sleep(millis); return; }
        float rate = gameSpeed;
        if (rate > 0) {
            if (millis == 0) { Thread.sleep(0); return; }
            double scaled = millis / (double)rate;
            long whole = (long)scaled;
            int nanos = (int)((scaled - whole) * 1000000d);
            Thread.sleep(whole, Math.max(0, Math.min(999999,nanos)));
        } else if (Mobile.unlockFramerateHack == 0 && !MobilePlatform.pressedKeys[20]) Thread.sleep(millis);
        else Thread.sleep(1);
        while (Mobile.isPaused) Thread.sleep(50);
    }

    private static synchronized long elapsedVirtual() {
        advanceClock();
        clockRate = effectiveRate();
        clockPaused = Mobile.isPaused;
        return (long)virtualNanos;
    }

    public static long currentTimeMillis() { return startMillis + elapsedVirtual()/1000000L; }
    public static long nanoTime() { return startNano + elapsedVirtual(); }

	/* Helps with jars that spam GC calls, causing cpu usage spikes */
	public static void noGC() { }

	/* Can reduce cpu usage in some games, and even helps fix others like Super Action Hero */
	public static void yieldOverride() throws InterruptedException
	{
		// Also park yield when paused.
		while (Mobile.isPaused) { Thread.sleep(50); }

		if(Mobile.getPlatform().hasLimited) { return; }
		Mobile.getPlatform().hasLimited = true;
		Mobile.getPlatform().limitFps();
	}

	/* Bypass for some chinese DRMs that look for random class names as an emu indicator. */
	public static String checkClassName(String name) throws ClassNotFoundException
	{
		if (name == null) { return null; }
		
		if (name != null && name.startsWith("com.sprintpcs."))
		{
			Mobile.log(Mobile.LOG_WARNING, Mobile.class.getPackage().getName() + "." + Mobile.class.getSimpleName() + ": " + "Bypassing emulator check: " + name);
			throw new ClassNotFoundException(name);
		}

		return MIDletLoader.mapInternalName(name.replace('.', '/')).replace('/', '.');
	}
}
