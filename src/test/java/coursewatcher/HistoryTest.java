package coursewatcher;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class HistoryTest {
    @TempDir
    Path folder;

    private WatchStore store;
    private LocalDateTime time = LocalDateTime.of(2026, 12, 21, 9, 0);

    @BeforeEach
    public void setUp() throws Exception {
        store = new WatchStore(folder.resolve("test.db").toString());
    }

    @AfterEach
    public void tearDown() throws Exception {
        store.close();
    }

    // adds a record one hour after the last one
    private void save(int enrolled, int waiting) throws Exception {
        store.addHistory("1272", "10002", new SeatRecord(time, new Seats(enrolled, 40, waiting, 6)));
        time = time.plusHours(1);
    }

    @Test
    public void onlySavesChanges() throws Exception {
        save(39, 0);
        save(39, 0);
        save(40, 0);
        save(40, 1);
        List<SeatRecord> history = store.getHistory("1272", "10002");
        assertEquals(3, history.size());
        assertEquals("39/40", history.get(0).getSeats().getSeatsText());
        assertEquals("1/6", history.get(2).getSeats().getWaitlistText());
        assertEquals(LocalDateTime.of(2026, 12, 21, 11, 0), history.get(1).getTime());
    }

    @Test
    public void countsHowOftenItReopened() throws Exception {
        int[] enrolled = {38, 40, 39, 40, 37, 36};
        for (int number : enrolled) {
            save(number, 0);
        }
        assertEquals(2, HistoryWindow.countReopened(store.getHistory("1272", "10002")));
    }

    @Test
    public void summaryMakesSense() throws Exception {
        save(13, 0);
        assertEquals("It hasn't been full since you started watching it.",
                HistoryWindow.getSummary(store.getHistory("1272", "10002")));
        save(40, 0);
        assertEquals("It's full and hasn't opened back up yet.",
                HistoryWindow.getSummary(store.getHistory("1272", "10002")));
        save(39, 0);
        assertEquals("It opened back up 1 time after being full.",
                HistoryWindow.getSummary(store.getHistory("1272", "10002")));
    }

    @Test
    public void removesHistoryFromOldSemesters() throws Exception {
        store.add(new Watch("1272", "CMIS", "10002", "CISC 3130", Status.OPEN));
        save(39, 0);
        store.removeOldTerms(Set.of("1276"));
        assertEquals(0, store.getHistory("1272", "10002").size());
    }
}
