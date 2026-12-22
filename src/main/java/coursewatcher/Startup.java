package coursewatcher;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

// windows runs everything in the startup folder when you log in,
// so turning this on just means putting a small file in there
public class Startup {
    private Path folder;
    private Path file;

    public Startup(Path startupFolder) {
        folder = startupFolder;
        file = startupFolder.resolve("Course Watcher.cmd");
    }

    public static Path getWindowsFolder() {
        return Path.of(System.getProperty("user.home"), "AppData", "Roaming", "Microsoft", "Windows", "Start Menu", "Programs", "Startup");
    }

    // false on a mac or linux
    public boolean isSupported() {
        return Files.exists(folder);
    }

    public boolean isOn() {
        return Files.exists(file);
    }

    public void turnOn() throws IOException {
        String appFolder = System.getProperty("user.dir");
        String java = System.getProperty("java.home") + "\\bin\\javaw.exe";
        // "hidden" makes it start by the clock without opening the window
        String script = "@echo off\r\n"
                + "chcp 65001 >nul\r\n" // so folders with accents in the name work
                + "cd /d \"" + appFolder + "\"\r\n"
                + "start \"\" \"" + java + "\" -jar \"target\\course-watcher.jar\" hidden\r\n";
        Files.writeString(file, script);
    }

    public void turnOff() throws IOException {
        Files.deleteIfExists(file);
    }
}
