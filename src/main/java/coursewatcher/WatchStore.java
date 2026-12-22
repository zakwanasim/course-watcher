package coursewatcher;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// saves the watch list in a sqlite file so it's still there after you close the app
// the methods are synchronized because the window and the background thread both use this
public class WatchStore {
    private Connection connection;

    public WatchStore(String fileName) throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite:" + fileName);
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS watches ("
                    + "term TEXT NOT NULL, "
                    + "class_number TEXT NOT NULL, "
                    + "subject TEXT NOT NULL, "
                    + "label TEXT NOT NULL, "
                    + "last_status TEXT NOT NULL, "
                    + "PRIMARY KEY (term, class_number))");
            statement.execute("CREATE TABLE IF NOT EXISTS seat_history ("
                    + "id INTEGER PRIMARY KEY, "
                    + "term TEXT NOT NULL, "
                    + "class_number TEXT NOT NULL, "
                    + "time TEXT NOT NULL, "
                    + "enrolled INTEGER NOT NULL, "
                    + "capacity INTEGER NOT NULL, "
                    + "waiting INTEGER NOT NULL, "
                    + "waitlist_capacity INTEGER NOT NULL)");
        }
    }

    public synchronized void add(Watch watch) throws SQLException {
        String sql = "INSERT OR REPLACE INTO watches (term, class_number, subject, label, last_status) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, watch.getTerm());
            statement.setString(2, watch.getClassNumber());
            statement.setString(3, watch.getSubject());
            statement.setString(4, watch.getName());
            statement.setString(5, watch.getLastStatus().name());
            statement.executeUpdate();
        }
    }

    public synchronized void updateStatus(Watch watch, Status status) throws SQLException {
        String sql = "UPDATE watches SET last_status = ? WHERE term = ? AND class_number = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, status.name());
            statement.setString(2, watch.getTerm());
            statement.setString(3, watch.getClassNumber());
            statement.executeUpdate();
        }
    }

    public synchronized void remove(String term, String classNumber) throws SQLException {
        String sql = "DELETE FROM watches WHERE term = ? AND class_number = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, term);
            statement.setString(2, classNumber);
            statement.executeUpdate();
        }
    }

    // removes classes from semesters cuny doesn't list anymore
    public synchronized void removeOldTerms(Set<String> currentTerms) throws SQLException {
        for (Watch watch : getAll()) {
            if (!currentTerms.contains(watch.getTerm())) {
                remove(watch.getTerm(), watch.getClassNumber());
                removeHistory(watch.getTerm());
            }
        }
    }

    private void removeHistory(String term) throws SQLException {
        String sql = "DELETE FROM seat_history WHERE term = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, term);
            statement.executeUpdate();
        }
    }

    // only saves it if the numbers changed, so the file stays small
    public synchronized void addHistory(String term, String classNumber, SeatRecord record) throws SQLException {
        List<SeatRecord> history = getHistory(term, classNumber);
        if (!history.isEmpty() && history.get(history.size() - 1).getSeats().sameAs(record.getSeats())) {
            return;
        }

        String sql = "INSERT INTO seat_history (term, class_number, time, enrolled, capacity, waiting, waitlist_capacity)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, term);
            statement.setString(2, classNumber);
            statement.setString(3, record.getTime().toString());
            statement.setInt(4, record.getSeats().getEnrolled());
            statement.setInt(5, record.getSeats().getCapacity());
            statement.setInt(6, record.getSeats().getWaiting());
            statement.setInt(7, record.getSeats().getWaitlistCapacity());
            statement.executeUpdate();
        }
    }

    // oldest first
    public synchronized List<SeatRecord> getHistory(String term, String classNumber) throws SQLException {
        List<SeatRecord> history = new ArrayList<>();
        String sql = "SELECT * FROM seat_history WHERE term = ? AND class_number = ? ORDER BY id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, term);
            statement.setString(2, classNumber);
            try (ResultSet row = statement.executeQuery()) {
                while (row.next()) {
                    Seats seats = new Seats(row.getInt("enrolled"), row.getInt("capacity"),
                            row.getInt("waiting"), row.getInt("waitlist_capacity"));
                    history.add(new SeatRecord(LocalDateTime.parse(row.getString("time")), seats));
                }
            }
        }
        return history;
    }

    public synchronized List<Watch> getAll() throws SQLException {
        List<Watch> watches = new ArrayList<>();
        String sql = "SELECT * FROM watches ORDER BY term, subject, class_number";
        try (Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery(sql)) {
            while (row.next()) {
                Status status = Status.valueOf(row.getString("last_status"));
                watches.add(new Watch(row.getString("term"), row.getString("subject"),
                        row.getString("class_number"), row.getString("label"), status));
            }
        }
        return watches;
    }

    public void close() throws SQLException {
        connection.close();
    }
}
