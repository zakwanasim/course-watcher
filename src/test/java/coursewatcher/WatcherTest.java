package coursewatcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class WatcherTest {
    @TempDir
    Path folder;

    private WatchStore store;
    private FakeSearch search = new FakeSearch();
    private FakeNotifier notifier = new FakeNotifier();
    private Watcher watcher;

    // pretends to be cuny's site so the tests don't need the internet
    private static class FakeSearch implements ClassSearch {
        Status status = Status.CLOSED;
        boolean siteDown = false;
        int timesSearched = 0;
        Status otherStatus = Status.CLOSED;

        @Override
        public List<Section> search(String term, String subject) throws IOException {
            timesSearched++;
            if (siteDown) {
                throw new IOException("site is down");
            }
            List<Section> sections = new ArrayList<>();
            sections.add(new Section("10002", "CISC 3130", "Data Structures", "TR2", "TuTh", "Staff", status, ""));
            sections.add(new Section("10003", "CISC 3130", "Data Structures", "MW9", "MoWe", "Staff", otherStatus, ""));
            return sections;
        }

        @Override
        public Seats getSeats(String term, Section section) {
            return new Seats(40, 40, 0, 6);
        }

        @Override
        public Map<String, String> getTerms() {
            return new HashMap<>();
        }

        @Override
        public Map<String, String> getSubjects(String term) {
            return new HashMap<>();
        }
    }

    private static class FakeNotifier implements Notifier {
        int alerts = 0;
        String lastTitle = "";
        boolean broken = false;

        @Override
        public void send(String title, String message) throws IOException {
            if (broken) {
                throw new IOException("no internet");
            }
            alerts++;
            lastTitle = title;
        }
    }

    @BeforeEach
    public void setUp() throws Exception {
        store = new WatchStore(folder.resolve("test.db").toString());
        store.add(new Watch("1272", "CMIS", "10002", "CISC 3130 TR2", Status.CLOSED));
        List<Notifier> notifiers = new ArrayList<>();
        notifiers.add(notifier);
        watcher = new Watcher(search, store, notifiers);
    }

    @AfterEach
    public void tearDown() throws Exception {
        store.close();
    }

    private void checkWith(Status status) throws Exception {
        search.status = status;
        watcher.checkAll();
    }

    @Test
    public void alertsOnceWhenAClassOpens() throws Exception {
        checkWith(Status.CLOSED);
        assertEquals(0, notifier.alerts);
        checkWith(Status.OPEN);
        checkWith(Status.OPEN);
        assertEquals(1, notifier.alerts);
    }

    @Test
    public void alertsAgainIfItFillsUpAndReopens() throws Exception {
        checkWith(Status.OPEN);
        checkWith(Status.WAITLIST);
        checkWith(Status.OPEN);
        assertEquals(2, notifier.alerts);
    }

    @Test
    public void nothingChangesIfTheSiteIsDown() throws Exception {
        search.siteDown = true;
        assertThrows(IOException.class, () -> watcher.checkAll());
        assertEquals(0, notifier.alerts);
        assertEquals(Status.CLOSED, store.getAll().get(0).getLastStatus());
    }

    @Test
    public void triesAgainIfTheAlertDidNotSend() throws Exception {
        notifier.broken = true;
        checkWith(Status.OPEN);
        notifier.broken = false;
        checkWith(Status.OPEN);
        assertEquals(1, notifier.alerts);
    }

    @Test
    public void sendsOneAlertIfTwoClassesOpen() throws Exception {
        store.add(new Watch("1272", "CMIS", "10003", "CISC 3130 MW9", Status.CLOSED));
        search.otherStatus = Status.OPEN;
        checkWith(Status.OPEN);
        checkWith(Status.OPEN);
        assertEquals(1, notifier.alerts);
        assertEquals("2 classes have an open seat", notifier.lastTitle);
        assertEquals(Status.OPEN, store.getAll().get(0).getLastStatus());
        assertEquals(Status.OPEN, store.getAll().get(1).getLastStatus());
    }

    @Test
    public void onlySearchesOncePerSubject() throws Exception {
        store.add(new Watch("1272", "CMIS", "10003", "CISC 3130 MW9", Status.CLOSED));
        watcher.checkAll();
        assertEquals(1, search.timesSearched);
    }

    @Test
    public void removesClassesFromOldSemesters() throws Exception {
        store.add(new Watch("1269", "CMIS", "20001", "CISC 1001", Status.CLOSED));
        store.removeOldTerms(Set.of("1272"));
        assertEquals(1, store.getAll().size());
        assertEquals("1272", store.getAll().get(0).getTerm());
    }

    @Test
    public void remembersTheListAfterClosing() throws Exception {
        store.close();
        store = new WatchStore(folder.resolve("test.db").toString());
        assertEquals("10002", store.getAll().get(0).getClassNumber());
    }
}
