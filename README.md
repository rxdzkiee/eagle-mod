# Eagle Mod (Forge 1.8.9)
Allows you to automate legit scaffolding. Working in Public servers.

## Build (Gradle must run on a Java 8 JDK)
1. Copy `gradlew`, `gradlew.bat` and `gradle/wrapper/gradle-wrapper.jar` from the Forge
   1.8.9-11.15.1.2318 MDK into this folder. Keep this project's gradle-wrapper.properties.
2. `./gradlew setupDecompWorkspace`
3. `./gradlew build`
4. Put `build/libs/eagle-1.0.0.jar` in your `mods` folder.

## Features
- `/eagle` shows usage; `toggle`, `status`, `gui`, `bind G`, `bind NONE` work.
- The toggle key works once per press and does nothing while a GUI is open.
- GUI: sliders drag, ESC unbinds during capture, Cancel discards, Done persists after restart.
- Backing to an edge with a block held and pitch >= 60 sneaks, then releases over ground.
- Holding sneak yourself is never interrupted.
- Opening inventory, disabling Eagle or disconnecting leaves no stuck sneak.
