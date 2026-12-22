package coursewatcher;

import java.io.IOException;

// something that can send an alert
public interface Notifier {
    void send(String title, String message) throws IOException;
}
