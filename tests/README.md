# Test notes (Windows Java 8 / ECJ 3.26)

Build first with build.py (see root README). Compile TableProbe.java into a separate fixture directory, and pack a test JAR with this manifest:

Manifest-Version: 1.0
MIDlet-Name: TableProbe
MIDlet-Vendor: Test
MIDlet-Version: 1.0
MIDlet-1: TableProbe,,fixture.TableProbe
MicroEdition-Profile: MIDP-2.0
MicroEdition-Configuration: CLDC-1.1

Compile V05Check.java with the v0.5.1 core JAR on the classpath. Do not include the fixture classes on the test JVM classpath; the actual MIDletLoader must load them. Use a scratch working directory. Point BRICK_J2ME_TABLES at a dedicated temporary directory and BRICK_FONT_ROOT at a local fontfix directory (with ../ui/NotoSansSC-VF.ttf). Run org.recompile.freej2me.V05Check separately with arguments:
- speed
- menu
- write table-probe.jar
- unloaded table-probe.jar
- read table-probe.jar
- other other-probe.jar (copy the probe JAR and add a text entry so the SHA-256 differs)
- protocol table-probe.jar

The write/read tests must run in separate JVMs. The protocol test feeds real libretro Java commands and checks header dimensions and frame byte counts; it does not execute the ARM64 native core. The menu test writes local preview PNGs. These scratch data files and test JARs must not go on the user's TF card.
