package coursewatcher;

import java.awt.AWTException;
import java.awt.Image;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.io.IOException;

// shows pop-ups using an icon down by the clock
public class DesktopNotifier implements Notifier {
    private TrayIcon trayIcon;

    public DesktopNotifier(Image image) throws IOException {
        if (!SystemTray.isSupported()) {
            throw new IOException("This computer doesn't support pop-ups.");
        }
        trayIcon = new TrayIcon(image.getScaledInstance(32, 32, Image.SCALE_SMOOTH), "Course Watcher");
        trayIcon.setImageAutoSize(true);
        try {
            SystemTray.getSystemTray().add(trayIcon);
        } catch (AWTException e) {
            throw new IOException("Couldn't add the icon by the clock.");
        }
    }

    @Override
    public void send(String title, String message) {
        trayIcon.displayMessage(title, message, TrayIcon.MessageType.INFO);
    }

    // the menu you get when you right click the icon
    public void addMenu(MainWindow window) {
        MenuItem open = new MenuItem("Open");
        open.addActionListener(e -> window.reopen());
        MenuItem quit = new MenuItem("Quit");
        quit.addActionListener(e -> System.exit(0));

        PopupMenu menu = new PopupMenu();
        menu.add(open);
        menu.add(quit);
        trayIcon.setPopupMenu(menu);

        // double clicking the icon or clicking a pop-up opens the window
        trayIcon.addActionListener(e -> window.reopen());
    }
}
