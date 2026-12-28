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
package org.recompile.freej2me;

import org.recompile.mobile.Mobile;
import org.recompile.mobile.MobilePlatform;

import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.jar.JarFile;

public class Libretro
{
	private static final PrintStream FRAME_OUTPUT = System.out;
	private int lcdWidth, lcdHeight, lastPressedKey = -1;
	private volatile int[] lcdData;
	private volatile boolean hasRepainted = false;
	private boolean previousMenuFrame;
	private static final int L2 = 12, R2 = 13;
	private static final long CHORD_WINDOW_NS = 150000000L;
	private final ValueMenu valueMenu = new ValueMenu();
	private final DataInputStream commands = new DataInputStream(System.in);
	private GameLibrary library;
	private boolean gameLoaded;
	private final boolean[] held = new boolean[MobilePlatform.pressedKeys.length];
	private int waitingShoulder = -1;
	private long shoulderDeadline;

	private static volatile boolean canPause = false;

	// Key press delay before becoming a key repeat
	private final int REPEAT_START_DELAY = 350;
	private long keyPressTime = 0;
	// 1/10th of a second of pause delay to be extra safe, the core may stall a bit at boot.
	private static final long PAUSE_DELAY_MS = 100;
	private static volatile long lastCoreUpdateTime = 0; // Tracks last core update for pause checks

	private byte[] frameBuffer = new byte[480*854*3];
	private final byte[] frameHeader = new byte[]{(byte)0xFE,
		0, 0, 0, 0, // Display data
		0,          // Rotation enabled
		0, 0, 0, 0, // Vibration duration
		0, 0, 0, 0, // Vibration Strength
		0, 0};      // Restart requested, and encoding requested

	/*
	 * StringBuilder used to get the updated configs from the libretro core
	 * String[] used to tokenize each setting as its own string.
	 */
	private String[] cfgtokens;

	LibretroIO lio;

	public static void main(String args[])
	{
		// Keep MIDlet diagnostics off the binary libretro pipe.
		System.setOut(System.err);
		Mobile.clearOldLog();
		Libretro app = new Libretro(args);
	}

	public Libretro(String args[])
	{
		/*
		 * Notify the MIDlet class that this version of FreeJ2ME is for Libretro, which disables
		 * the ability to close the jar when a J2ME app requests an exit as this can cause segmentation
		 * faults on libretro frontends and also close them unexpectedly.
		*/
		Mobile.getPlatform().isLibretro = true;

		/*
		 * Checks if the boot-time arguments were received -> width, height
		 *
		 * NOTE:
		 * Due to differences in how linux and win32 pass their cmd arguments,
		 * we can't explicitly check for a given size
		 * on the argv array. Linux includes the "java", "-jar" and
		 * "path/to/freej2me" into the array while WIN32 doesn't.
		 */
		lcdWidth =  Integer.parseInt(args[0]);
		lcdHeight = Integer.parseInt(args[1]);

		/* Once it finishes parsing all arguments, it's time to set up freej2me-lr */

		Mobile.setPlatform(new MobilePlatform(lcdWidth, lcdHeight), new Runnable() { public void run() { settingsChanged(); } });
		lcdData = Mobile.getPlatform().getLcdFrontbuffer().getDataBuffer();

		// The painter here is only really used to check for frontend pauses
		Mobile.getPlatform().setPainter(new Runnable()
		{
			public void run()
			{ 
				updatePauseTimer();
				hasRepainted = true;
			}
		});

		lio = new LibretroIO();

		lio.start();

		FRAME_OUTPUT.println("+READY");
		FRAME_OUTPUT.flush();
	}

	private class LibretroIO implements Runnable
	{
		private Thread ioThread;

		public void start()
		{
			ioThread = new Thread(this, "Libretro-IO-Thread");
			ioThread.setDaemon(true);
			ioThread.start();
		}

		@Override
		public void run()
		{
			int bin;
			int[] din = new int[5];
			int count = 0;
			int code;

			try // to read keys
			{
				while(true)
				{
					bin = commands.read(); // Blocks until there's data available
					if(bin==-1) { return; }

					din[count] = (int)(bin & 0xFF);
					count++;

					/* Check inputs */
					if (count==5)
					{
						count = 0;
						code = (din[1]<<24) | (din[2]<<16) | (din[3]<<8) | din[4];
						switch(din[0])
						{
							case 2: // joypad key up
							case 3: // joypad key down
								handleJoypad(code, din[0] == 3);
							break;

							// Mouse events are all handled similarly
							case 4: // mouse up
							case 5: // mouse down
							case 6: // mouse drag
							{
								if (!gameLoaded || valueMenu.visible()) { break; }
								int rawX = (din[1] << 8) | din[2];
								int rawY = (din[3] << 8) | din[4];

								int x = rawX, y = rawY;
								switch (Mobile.rotateDisplay)
								{
									case 90:  x = rawY;            y = lcdHeight - rawX; break;
									case 180: x = lcdWidth - rawX; y = lcdHeight - rawY; break;
									case 270: x = lcdWidth - rawY; y = rawX;             break;
								}

								switch (din[0])
								{
									case 4: MobilePlatform.pointerReleased(x, y); break;
									case 5: MobilePlatform.pointerPressed(x, y);  break;
									case 6: MobilePlatform.pointerDragged(x, y);  break;
								}
								break;
							}

							case 10: // load content
								openContent(readPayload(code));
								if (library == null && !gameLoaded) { return; }
							break;

							case 11: // set save path
								Mobile.getPlatform().dataPath = readPayload(code);
							break;

							case 12: // Core options may arrive while the game library is showing.
								cfgtokens = readPayload(code).split("[| x]", 0);
								applyCoreOptions();
							break;

							case 13: // Run jar
								if (code > 0) { readPayload(code); }
								runLoadedGame();
							break;

							case 15: // Libretro core requested a new frame.
								if (waitingShoulder != -1 && System.nanoTime() - shoulderDeadline >= 0)
								{
									deliverJoypad(waitingShoulder, true);
									waitingShoulder = -1;
								}

								// Fire repeats for the last key to be held on
								// every libretro frame request tick (similar to
								// how AWT and real devices handle this)
								if (lastPressedKey != -1 && din[3] == 0 && MobilePlatform.pressedKeys[lastPressedKey])
								{
									long now = System.currentTimeMillis();
									if (now - keyPressTime >= REPEAT_START_DELAY)
									{
										MobilePlatform.keyRepeated(Mobile.getMobileKey(lastPressedKey));
										keyPressTime = now - REPEAT_START_DELAY + 33; // Repeats will happen each 33ms, like on standalone.
									}
								}

								int multiplierScaled = (din[1] << 8) | din[2];

								if(din[3] == 1) // Frontend has processed the last sent frame, start counting for pause
								{
									lastCoreUpdateTime = System.currentTimeMillis();
									canPause = true;
									break;
								}
								else // The frontend is requesting a new frame
								{
									canPause = false;
									if(Mobile.isPaused && !valueMenu.visible()) // Resume if it was paused previously
									{
										MobilePlatform.pauseResumeApp();
									}
								}

                                // The in-game speed selector owns pacing, not the frontend's frame requests.
                                // Key 20 is a virtual fast-forward flag, not a MIDlet button.
                                MobilePlatform.pressedKeys[20] = false;

								/* Send Frame to Libretro */
								try
								{
									//frameHeader[0] = (byte)0xFE;
									final boolean menuFrame = valueMenu.visible();
                                    final int outputWidth = menuFrame ? ValueMenu.WIDTH : lcdWidth;
                                    final int outputHeight = menuFrame ? ValueMenu.HEIGHT : lcdHeight;
                                    frameHeader[1] = (byte)((outputWidth >> 8)&0xFF);
                                    frameHeader[2] = (byte)(outputWidth&0xFF);
                                    frameHeader[3] = (byte)((outputHeight >> 8)&0xFF);
                                    frameHeader[4] = (byte)(outputHeight&0xFF);
                                    frameHeader[5] = menuFrame ? 0 : (byte)(Mobile.rotateDisplay/90);

									frameHeader[6] = (byte)((Mobile.vibrationDuration>>24) & 0xFF);
									frameHeader[7] = (byte)((Mobile.vibrationDuration>>16) & 0xFF);
									frameHeader[8] = (byte)((Mobile.vibrationDuration>>8) & 0xFF);
									frameHeader[9] = (byte)((Mobile.vibrationDuration) & 0xFF);

									frameHeader[10] = (byte)((Mobile.vibrationStrength>>24) & 0xFF);
									frameHeader[11] = (byte)((Mobile.vibrationStrength>>16) & 0xFF);
									frameHeader[12] = (byte)((Mobile.vibrationStrength>>8) & 0xFF);
									frameHeader[13] = (byte)((Mobile.vibrationStrength) & 0xFF);

									frameHeader[14] = ReturnFlow.restartFlag();
									frameHeader[15] = Mobile.libretroEncodingRequested;

									FRAME_OUTPUT.write(frameHeader, 0, 16);

									/* Vibration duration should be set to zero to prevent constant sends of the same data, so update it here */
									Mobile.vibrationDuration = 0;

									/* Send display data to libretro */
									synchronized (Mobile.getPlatform().getLcdFrontbuffer())
									{
										final boolean picker = library != null && !gameLoaded;
										final boolean edit = valueMenu.visible();
										final int[] lcd = picker ? library.pixels(lcdWidth, lcdHeight)
												: edit ? valueMenu.pixels(ValueMenu.WIDTH, ValueMenu.HEIGHT) : lcdData;
										final byte[] fb = frameBuffer;
										// Copy right away if there is no repaint. Framebuffer didn't change.
										if(hasRepainted || edit || picker || previousMenuFrame != edit)
										{ 
											for(int i=0,j=0; i<lcd.length; i++,j+=3)
											{
												int px = lcd[i];
												fb[j]   = (byte)(px>>16);
												fb[j+1] = (byte)(px>>8);
												fb[j+2] = (byte)px;
											}
											hasRepainted = false; // We must now wait for a new repaint.
										}
										previousMenuFrame = edit;
										FRAME_OUTPUT.write(fb, 0, lcd.length*3);
										FRAME_OUTPUT.flush();
									}
								}
								catch (Exception e)
								{
									Mobile.log(Mobile.LOG_ERROR, Libretro.class.getPackage().getName() + "." + Libretro.class.getSimpleName() + ": " + "Error sending frame: "+e.getMessage());
									System.exit(0);
								}
								// We are now ready to start monitoring for pauses, the first frame was requested and sent
							break;
						}
					}
				}
			}
			catch (Exception e)
			{
				Mobile.log(Mobile.LOG_ERROR, "Libretro command failed: " + e);
				System.exit(0);
			}
		} // run()
	} // LibretroIO

	private String readPayload(int length) throws IOException
	{
		if (length < 0 || length > 65536) { throw new IOException("Invalid command payload length"); }
		byte[] bytes = new byte[length];
		commands.readFully(bytes);
		return new String(bytes, StandardCharsets.UTF_8);
	}

	private void openContent(String path) throws IOException
	{
		valueMenu.reset();
		cfgtokens = null;
		gameLoaded = false;
		String directory = System.getenv("BRICK_J2ME_LIBRARY");
		String session = System.getenv("BRICK_J2ME_SESSION");
		String demo = System.getenv("BRICK_J2ME_DEMO");
		if (directory != null && session != null && demo != null)
		{
			library = new GameLibrary(new File(directory), new File(demo), new File(session));
			File saved = library.restore();
			if (saved != null) { openLibraryGame(saved, false); }
			return;
		}
		File file = new File(path);
		String location = file.isFile() ? file.toURI().toString()
				: getFormattedLocation(URLDecoder.decode(path, "UTF-8"));
		gameLoaded = Mobile.getPlatform().load(location);
		if (gameLoaded && file.isFile()) valueMenu.selectGame(file);
	}

	private void openLibraryGame(File file, boolean runNow)
	{
		try
		{
			// Check the archive before touching emulator state.
			try (JarFile jar = new JarFile(file)) { jar.size(); }
			if (!Mobile.getPlatform().load(file.toURI().toString())) { throw new IOException("Game load failed"); }
			library.remember(file);
			valueMenu.selectGame(file);
			gameLoaded = true;
			hasRepainted = true;
			if (runNow)
			{
				applyCoreOptions();
				runLoadedGame();
			}
		}
		catch (IOException | RuntimeException e)
		{
			gameLoaded = false;
			Mobile.libretroRestartRequested = 0;
			Mobile.log(Mobile.LOG_ERROR, "Could not open " + file.getName() + ": " + e);
			library.showProblem("Could not open this JAR.");
		}
	}

	private void runLoadedGame()
	{
		if (gameLoaded && Mobile.libretroRestartRequested == 0) { Mobile.getPlatform().runJar(); }
	}

	private void applyCoreOptions()
	{
		if (!gameLoaded || cfgtokens == null || Mobile.libretroRestartRequested != 0) { return; }
		/* Tokens: [0]="FJ2ME_LR_OPTS:", [1]=width, [2]=height, [3]=rotate, [4]=phone, [5]=fps, ... */
		/*
		 * cfgtokens[0] is the string used to indicate that the
		 * received string is a config update. Only useful for debugging,
		 * but better leave it in there as we might make adjustments later.
		 */
		Mobile.config.settings.put("scrwidth",  ""+Integer.parseInt(cfgtokens[1]));
		Mobile.config.settings.put("scrheight", ""+Integer.parseInt(cfgtokens[2]));
		Mobile.config.settings.put("rotate", "" + (Integer.parseInt(cfgtokens[3])*90));

		if(Integer.parseInt(cfgtokens[4])==0)  { Mobile.config.settings.put("phone", "Standard"); }
		if(Integer.parseInt(cfgtokens[4])==1)  { Mobile.config.settings.put("phone", "LG");    }
		if(Integer.parseInt(cfgtokens[4])==2)  { Mobile.config.settings.put("phone", "Motorola");  }
		if(Integer.parseInt(cfgtokens[4])==3)  { Mobile.config.settings.put("phone", "MotoTriplets"); }
		if(Integer.parseInt(cfgtokens[4])==4)  { Mobile.config.settings.put("phone", "MotoV8"); }
		if(Integer.parseInt(cfgtokens[4])==5)  { Mobile.config.settings.put("phone", "MotoA1000"); }
		if(Integer.parseInt(cfgtokens[4])==6)  { Mobile.config.settings.put("phone", "MotoiDEN"); }
		if(Integer.parseInt(cfgtokens[4])==7)  { Mobile.config.settings.put("phone", "NokiaKeyboard"); }
		if(Integer.parseInt(cfgtokens[4])==8)  { Mobile.config.settings.put("phone", "Sagem"); }
		if(Integer.parseInt(cfgtokens[4])==9)  { Mobile.config.settings.put("phone", "Siemens"); }
		if(Integer.parseInt(cfgtokens[4])==10) { Mobile.config.settings.put("phone", "SKT"); }
		if(Integer.parseInt(cfgtokens[4])==11) { Mobile.config.settings.put("phone", "KDDI"); }
		if(Integer.parseInt(cfgtokens[4])==12) { Mobile.config.settings.put("phone", "BlackBerry89"); }

		Mobile.config.settings.put("fps", ""+ Integer.parseInt(cfgtokens[5]));
		Mobile.config.sysSettings.put("sound", Integer.parseInt(cfgtokens[6]) == 1 ? "on" : "off");
		Mobile.config.sysSettings.put("soundfont", Integer.parseInt(cfgtokens[7]) == 1 ? "Custom" : "Default");
		Mobile.config.sysSettings.put("dumpAudioStreams", Integer.parseInt(cfgtokens[8]) == 1 ? "on" : "off");
		Mobile.config.sysSettings.put("logLevel", "" + Integer.parseInt(cfgtokens[9]));
		Mobile.config.settings.put("spdhacknoalpha", Integer.parseInt(cfgtokens[10]) == 1 ? "on" : "off");

		if(Integer.parseInt(cfgtokens[11])==0) { Mobile.config.settings.put("backlightcolor", "Disabled"); }
		if(Integer.parseInt(cfgtokens[11])==1) { Mobile.config.settings.put("backlightcolor", "Green");    }
		if(Integer.parseInt(cfgtokens[11])==2) { Mobile.config.settings.put("backlightcolor", "Cyan");  }
		if(Integer.parseInt(cfgtokens[11])==3) { Mobile.config.settings.put("backlightcolor", "Orange"); }
		if(Integer.parseInt(cfgtokens[11])==4) { Mobile.config.settings.put("backlightcolor", "Violet"); }
		if(Integer.parseInt(cfgtokens[11])==5) { Mobile.config.settings.put("backlightcolor", "Red"); }

		Mobile.config.settings.put("compatfantasyzonefix", Integer.parseInt(cfgtokens[12]) == 1 ? "on" : "off");
		Mobile.config.settings.put("compattranstooriginonreset", Integer.parseInt(cfgtokens[13]) == 1 ? "on" : "off");
		Mobile.config.sysSettings.put("textfont", Integer.parseInt(cfgtokens[14]) == 1 ? "Custom" : "Default");
		Mobile.config.settings.put("fontoffset", "" + Integer.parseInt(cfgtokens[15]));
		Mobile.config.sysSettings.put("dumpGraphicsObjects", Integer.parseInt(cfgtokens[16]) == 1 ? "on" : "off");
		Mobile.config.sysSettings.put("deleteTempKJXFiles", Integer.parseInt(cfgtokens[17]) == 1 ? "on" : "off");
		Mobile.config.sysSettings.put("M3GUntextured", Integer.parseInt(cfgtokens[18]) == 1 ? "on" : "off");
		Mobile.config.sysSettings.put("M3GWireframe", Integer.parseInt(cfgtokens[19]) == 1 ? "on" : "off");

		if(Integer.parseInt(cfgtokens[20])==0) { Mobile.config.settings.put("fpshack", "Default"); }
		if(Integer.parseInt(cfgtokens[20])==1) { Mobile.config.settings.put("fpshack", "Safe");  }
		if(Integer.parseInt(cfgtokens[20])==2) { Mobile.config.settings.put("fpshack", "Extended");  }
		if(Integer.parseInt(cfgtokens[20])==3) { Mobile.config.settings.put("fpshack", "Aggressive");  }

		Mobile.config.settings.put("compatimmediaterepaints", Integer.parseInt(cfgtokens[21]) == 1 ? "on" : "off");
		Mobile.config.settings.put("compatoverrideplatchecks", Integer.parseInt(cfgtokens[22]) == 1 ? "on" : "off");
		Mobile.config.settings.put("compatsiemensfriendlydrawing", Integer.parseInt(cfgtokens[23]) == 1 ? "on" : "off");
		Mobile.config.settings.put("spdhackm3ghalfres", Integer.parseInt(cfgtokens[24]) == 1 ? "on" : "off");
		Mobile.config.settings.put("dojaversion", "" + Integer.parseInt(cfgtokens[25]));
		Mobile.config.settings.put("compatignorevolumechanges", Integer.parseInt(cfgtokens[26]) == 1 ? "on" : "off");
		Mobile.config.settings.put("spdhackmcv3halfres", Integer.parseInt(cfgtokens[27]) == 1 ? "on" : "off");
		Mobile.config.settings.put("spdhackmcv3nolighting", Integer.parseInt(cfgtokens[28]) == 1 ? "on" : "off");
		Mobile.config.settings.put("compatmcv3horizfovfix", Integer.parseInt(cfgtokens[29]) == 1 ? "on" : "off");
		Mobile.config.settings.put("MCV3ShowHeapUsage", Integer.parseInt(cfgtokens[30]) == 1 ? "on" : "off");
		Mobile.config.settings.put("MCV3ShowTimeMetrics", Integer.parseInt(cfgtokens[31]) == 1 ? "on" : "off");

		if(Integer.parseInt(cfgtokens[32])==0) { Mobile.config.settings.put("m3gantialiasmode", "off"); }
		if(Integer.parseInt(cfgtokens[32])==1) { Mobile.config.settings.put("m3gantialiasmode", "app");  }
		if(Integer.parseInt(cfgtokens[32])==2) { Mobile.config.settings.put("m3gantialiasmode", "on");  }

		if(Integer.parseInt(cfgtokens[33])==0) { Mobile.config.settings.put("m3gbilinearmode", "off"); }
		if(Integer.parseInt(cfgtokens[33])==1) { Mobile.config.settings.put("m3gbilinearmode", "app");  }
		if(Integer.parseInt(cfgtokens[33])==2) { Mobile.config.settings.put("m3gbilinearmode", "on");  }

		if(Integer.parseInt(cfgtokens[34])==0) { Mobile.config.settings.put("m3gditheringmode", "off"); }
		if(Integer.parseInt(cfgtokens[34])==1) { Mobile.config.settings.put("m3gditheringmode", "app");  }
		if(Integer.parseInt(cfgtokens[34])==2) { Mobile.config.settings.put("m3gditheringmode", "on");  }

		if(Integer.parseInt(cfgtokens[35])==0) { Mobile.config.settings.put("m3gperspcorrmode", "off"); }
		if(Integer.parseInt(cfgtokens[35])==1) { Mobile.config.settings.put("m3gperspcorrmode", "app");  }
		if(Integer.parseInt(cfgtokens[35])==2) { Mobile.config.settings.put("m3gperspcorrmode", "on");  }

		if(Integer.parseInt(cfgtokens[36])==3)  { Mobile.config.settings.put("m3gperspcorrsubfactor", "extra"); }
		if(Integer.parseInt(cfgtokens[36])==7)  { Mobile.config.settings.put("m3gperspcorrsubfactor", "high");  }
		if(Integer.parseInt(cfgtokens[36])==15) { Mobile.config.settings.put("m3gperspcorrsubfactor", "medium");  }
		if(Integer.parseInt(cfgtokens[36])==31) { Mobile.config.settings.put("m3gperspcorrsubfactor", "low");  }

		if(Integer.parseInt(cfgtokens[37])==3) { Mobile.config.settings.put("m3gmipmapmode", "linear"); }
		if(Integer.parseInt(cfgtokens[37])==2) { Mobile.config.settings.put("m3gmipmapmode", "nearest");  }
		if(Integer.parseInt(cfgtokens[37])==1) { Mobile.config.settings.put("m3gmipmapmode", "app");  }
		if(Integer.parseInt(cfgtokens[37])==0) { Mobile.config.settings.put("m3gmipmapmode", "off");  }

		Mobile.config.settings.put("m3gdisablefog", Integer.parseInt(cfgtokens[38]) == 1 ? "on" : "off");
		Mobile.config.settings.put("compatrepaintonsetcurrent", Integer.parseInt(cfgtokens[39]) == 1 ? "on" : "off");
		Mobile.config.settings.put("compatnotranslatedrawrgb", Integer.parseInt(cfgtokens[41]) == 1 ? "on" : "off");
		Mobile.config.settings.put("compatNightBikeFix", Integer.parseInt(cfgtokens[40]) == 1 ? "on" : "off");

		Mobile.config.sysSettings.put("numsynths", "" + Integer.parseInt(cfgtokens[42]));

		Mobile.config.settings.put("spdhacknopcmupsample", Integer.parseInt(cfgtokens[43]) == 1 ? "on" : "off");

		Mobile.config.settings.put("compatMakeFieldsVolatile", Integer.parseInt(cfgtokens[44]) == 1 ? "on" : "off");
		Mobile.config.settings.put("compatUnsyncMethods", Integer.parseInt(cfgtokens[45]) == 1 ? "on" : "off");

		Mobile.config.settings.put("mcv3perspcorrmode", Integer.parseInt(cfgtokens[46]) == 1 ? "on" : "off");

		Mobile.config.saveConfig();
		settingsChanged();
	}

	private void handleJoypad(int key, boolean down)
	{
		if (key < 0 || key >= held.length || held[key] == down) { return; }
		held[key] = down;
		if (!gameLoaded && library != null)
		{
			if (down)
			{
				File picked = library.press(key);
				if (picked != null) { openLibraryGame(picked, true); }
			}
			return;
		}
		boolean shoulder = key == L2 || key == R2;
		if (down && shoulder && held[L2] && held[R2] && Mobile.midlet != null)
		{
			waitingShoulder = -1;
			for (int i = 0; i < held.length; i++)
			{
				if (MobilePlatform.pressedKeys[i]) { deliverJoypad(i, false); }
			}
			changeMenuVisibility(true);
			return;
		}

		if (valueMenu.visible())
		{
			if (down && key <= ValueMenu.B)
			{
				valueMenu.press(key);
				if (!valueMenu.visible()) { changeMenuVisibility(false); }
			}
			return;
		}

		if (down && shoulder && Mobile.midlet != null)
		{
			waitingShoulder = key;
			shoulderDeadline = System.nanoTime() + CHORD_WINDOW_NS;
			return;
		}
		if (!down && waitingShoulder == key)
		{
			waitingShoulder = -1;
			deliverJoypad(key, true);
		}
		if (down || MobilePlatform.pressedKeys[key]) { deliverJoypad(key, down); }
	}

	private void changeMenuVisibility(boolean toggle)
	{
		if (toggle) { valueMenu.toggle(); }
		if (Mobile.isPaused != valueMenu.visible()) { MobilePlatform.pauseResumeApp(); }
		if (valueMenu.visible()) valueMenu.menuOpened();
		if (!valueMenu.visible() && Mobile.getDisplay() != null)
		{
			javax.microedition.lcdui.Displayable screen = Mobile.getDisplay().getCurrent();
			if (screen instanceof javax.microedition.lcdui.Canvas)
			{
				((javax.microedition.lcdui.Canvas) screen).repaint();
			}
		}
		hasRepainted = true;
	}

	private void deliverJoypad(int key, boolean down)
	{
		MobilePlatform.pressedKeys[key] = down;
		if (down)
		{
			keyPressTime = System.currentTimeMillis();
			lastPressedKey = key;
			MobilePlatform.keyPressed(Mobile.getMobileKey(key));
		}
		else
		{
			if (lastPressedKey == key) { lastPressedKey = findPressedKey(); }
			MobilePlatform.keyReleased(Mobile.getMobileKey(key));
		}
	}
	
	// When a key is released, this is called to find if any other key is currently pressed for repeats
	protected static int findPressedKey()
	{
		for (int i = 0; i < MobilePlatform.pressedKeys.length; i++)
		{
			if (MobilePlatform.pressedKeys[i]) { return i; }
		}
		return -1;
	}


	private static void updatePauseTimer()
	{
		// Only start counting this after libretro has finished processing the last sent frame
		if(!canPause || Mobile.isPaused) { return; }

		// Check if the timer has expired since the last core update, as anything beyond the PAUSE_DELAY_MS delta
		// between core updates means the frontend is pretty much effectively paused as well)
		if (System.currentTimeMillis() - lastCoreUpdateTime >= PAUSE_DELAY_MS)
		{
			MobilePlatform.pauseResumeApp(); // Call to pause the app
		}
	}

	private static String getFormattedLocation(String loc)
	{
		if (loc.startsWith("file://") || loc.startsWith("http://") || loc.startsWith("https://"))
			return loc;

		File file = new File(loc);
		if(!file.isFile())
		{
			Mobile.log(Mobile.LOG_ERROR, Libretro.class.getPackage().getName() + "." + Libretro.class.getSimpleName() + ": " + "File '" + loc + "' not found...");
			System.exit(0);
		}

		return file.toURI().toString();
	}

	private void settingsChanged()
	{
		Mobile.updateSettings();

		frameHeader[5] = (byte) (Mobile.rotateDisplay / 90);

		if(lcdWidth != Mobile.lcdWidth || lcdHeight != Mobile.lcdHeight)
		{
			lcdWidth = Mobile.lcdWidth;
			lcdHeight = Mobile.lcdHeight;
			Mobile.getPlatform().resizeLCD(lcdWidth, lcdHeight);
			lcdData = Mobile.getPlatform().getLcdFrontbuffer().getDataBuffer();
		}
	}
}
