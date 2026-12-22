package coursewatcher;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Image;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.util.ArrayList;
import java.util.List;
import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

public class Main {
    // these stay here so the lock is held until the app closes
    private static RandomAccessFile lockFile;
    private static FileLock lock;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> openApp(args.length > 0 && args[0].equals("hidden")));
    }

    private static void openApp(boolean hidden) {
        FlatLightLaf.setup(); // makes swing look more modern
        try {
            // only one copy can have the lock, so this stops the app from being opened twice
            lockFile = new RandomAccessFile("course-watcher.lock", "rw");
            lock = lockFile.getChannel().tryLock();
            if (lock == null) {
                // the copy that's already running looks for this file and opens its window
                MainWindow.SHOW_FILE.createNewFile();
                System.exit(0);
            }

            Image icon = new ImageIcon(Main.class.getResource("/icon.png")).getImage();
            List<Notifier> notifiers = new ArrayList<>();

            DesktopNotifier popups = null;
            try {
                popups = new DesktopNotifier(icon);
                notifiers.add(popups);
            } catch (IOException e) {
                System.out.println(e.getMessage());
            }

            WatchStore store = new WatchStore("course-watcher.db");
            MainWindow window = new MainWindow(new CunyClassSearch(), store, notifiers, popups, icon);
            if (popups != null) {
                popups.addMenu(window);
            }
            if (!hidden || popups == null) {
                window.setVisible(true);
            }
            window.start();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Course Watcher couldn't start: " + e.getMessage());
            System.exit(1);
        }
    }
}
