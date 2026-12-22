package coursewatcher;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// checks the watched classes and sends an alert if one opened up
public class Watcher {
    private ClassSearch search;
    private WatchStore store;
    private List<Notifier> notifiers;

    public Watcher(ClassSearch search, WatchStore store, List<Notifier> notifiers) {
        this.search = search;
        this.store = store;
        this.notifiers = notifiers;
    }

    // returns the watched sections it found, grouped by term, or throws if a subject couldn't be checked
    public Map<String, List<Section>> checkAll() throws IOException, SQLException {
        // save each search so 5 cisc classes only need 1 search instead of 5
        Map<String, List<Section>> searches = new HashMap<>();
        List<String> failed = new ArrayList<>();
        Map<String, List<Section>> found = new HashMap<>();

        // these two line up with each other
        List<Watch> openedWatches = new ArrayList<>();
        List<Section> openedSections = new ArrayList<>();

        for (Watch watch : store.getAll()) {
            String key = watch.getTerm() + " " + watch.getSubject();
            if (failed.contains(key)) {
                continue;
            }
            if (!searches.containsKey(key)) {
                try {
                    searches.put(key, search.search(watch.getTerm(), watch.getSubject()));
                } catch (IOException e) {
                    System.out.println("Couldn't check " + watch.getSubject() + ": " + e.getMessage());
                    failed.add(key);
                    continue;
                }
            }

            Section section = findSection(searches.get(key), watch.getClassNumber());
            if (section == null) {
                continue;
            }
            if (!found.containsKey(watch.getTerm())) {
                found.put(watch.getTerm(), new ArrayList<>());
            }
            found.get(watch.getTerm()).add(section);

            if (section.getStatus() == Status.OPEN && watch.getLastStatus() != Status.OPEN) {
                openedWatches.add(watch);
                openedSections.add(section);
            } else {
                store.updateStatus(watch, section.getStatus());
            }
        }

        // if the alert didn't send, don't save the new status so it tries again next time
        if (!openedSections.isEmpty() && sendAlert(openedSections)) {
            for (Watch watch : openedWatches) {
                store.updateStatus(watch, Status.OPEN);
            }
        }

        if (!failed.isEmpty()) {
            throw new IOException("Some classes couldn't be checked.");
        }
        return found;
    }

    private Section findSection(List<Section> sections, String classNumber) {
        for (Section section : sections) {
            if (section.getClassNumber().equals(classNumber)) {
                return section;
            }
        }
        return null;
    }

    // sends one alert for everything, because windows only shows the last one if you send a bunch at once.
    // returns true if at least one notifier worked
    private boolean sendAlert(List<Section> opened) {
        String title;
        String message = "";
        if (opened.size() == 1) {
            Section section = opened.get(0);
            title = section.getCourse() + " has an open seat";
            message = section.getTitle() + "\n" + section.getSection() + ", " + section.getTimes()
                    + "\nClass number " + section.getClassNumber();
        } else {
            title = opened.size() + " classes have an open seat";
            for (Section section : opened) {
                message += section.getCourse() + " (" + section.getClassNumber() + ")\n";
            }
        }

        boolean sent = false;
        for (Notifier notifier : notifiers) {
            try {
                notifier.send(title, message);
                sent = true;
            } catch (IOException e) {
                System.out.println("Alert didn't send: " + e.getMessage());
            }
        }
        return sent;
    }
}
