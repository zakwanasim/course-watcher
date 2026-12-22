package coursewatcher;

import java.awt.BorderLayout;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

// shows the graph for one class with a list of every change under it
public class HistoryWindow extends JDialog {

    public HistoryWindow(JFrame owner, Watch watch, List<SeatRecord> history) {
        super(owner, "Seat history");

        String[] columns = {"When", "Seats", "Waitlist"};
        DefaultTableModel model = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        DateTimeFormatter format = DateTimeFormatter.ofPattern("EEE, MMM d, h:mm a");
        for (int i = history.size() - 1; i >= 0; i--) { // newest first
            SeatRecord record = history.get(i);
            model.addRow(new Object[] {record.getTime().format(format), record.getSeats().getSeatsText(),
                    record.getSeats().getWaitlistText()});
        }
        JTable table = new JTable(model);
        table.setRowHeight(26);

        JPanel top = new JPanel(new BorderLayout(0, 10));
        top.add(new JLabel(watch.getName()), BorderLayout.NORTH);
        top.add(new HistoryGraph(history), BorderLayout.CENTER);
        top.add(new JLabel(getSummary(history)), BorderLayout.SOUTH);

        JPanel main = new JPanel(new BorderLayout(0, 10));
        main.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        main.add(top, BorderLayout.NORTH);
        main.add(new JScrollPane(table), BorderLayout.CENTER);
        setContentPane(main);
        setSize(680, 580);
        setLocationRelativeTo(owner);
    }

    public static String getSummary(List<SeatRecord> history) {
        boolean wasFull = false;
        for (SeatRecord record : history) {
            if (record.getSeats().isFull()) {
                wasFull = true;
            }
        }
        if (!wasFull) {
            return "It hasn't been full since you started watching it.";
        }

        int times = countReopened(history);
        if (times == 0) {
            return "It's full and hasn't opened back up yet.";
        } else if (times == 1) {
            return "It opened back up 1 time after being full.";
        }
        return "It opened back up " + times + " times after being full.";
    }

    public static int countReopened(List<SeatRecord> history) {
        int count = 0;
        for (int i = 1; i < history.size(); i++) {
            if (history.get(i - 1).getSeats().isFull() && !history.get(i).getSeats().isFull()) {
                count++;
            }
        }
        return count;
    }
}
