package coursewatcher;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class StartupTest {
    @TempDir
    Path folder;

    @Test
    public void turnsOnAndOff() throws Exception {
        Startup startup = new Startup(folder);
        assertFalse(startup.isOn());
        startup.turnOn();
        assertTrue(startup.isOn());
        assertTrue(Files.readString(folder.resolve("Course Watcher.cmd")).contains("course-watcher.jar\" hidden"));
        startup.turnOff();
        assertFalse(startup.isOn());
    }
}
