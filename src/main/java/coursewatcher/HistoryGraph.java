package coursewatcher;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import javax.swing.JPanel;

// draws how many seats were taken over time
public class HistoryGraph extends JPanel {
    private static final int LEFT = 50;
    private static final int RIGHT = 60;
    private static final int TOP = 25;
    private static final int BOTTOM = 35;

    private List<SeatRecord> history;
    private LocalDateTime start;
    private LocalDateTime end = LocalDateTime.now();
    private int highest = 1; // the biggest number the graph has to fit

    public HistoryGraph(List<SeatRecord> history) {
        this.history = history;
        this.start = history.get(0).getTime();
        for (SeatRecord record : history) {
            highest = Math.max(highest, record.getSeats().getCapacity());
            highest = Math.max(highest, record.getSeats().getEnrolled());
        }
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(620, 260));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int right = getWidth() - RIGHT;
        Seats latest = history.get(history.size() - 1).getSeats();

        // lines at 0, halfway and the top
        int[] marks = {0, highest / 2, highest};
        for (int mark : marks) {
            g.setColor(new Color(225, 225, 225));
            g.drawLine(LEFT, getY(mark), right, getY(mark));
            g.setColor(Color.DARK_GRAY);
            String text = String.valueOf(mark);
            g.drawString(text, LEFT - 8 - g.getFontMetrics().stringWidth(text), getY(mark) + 4);
        }
        g.drawString("seats taken", LEFT, TOP - 9);

        DateTimeFormatter format = DateTimeFormatter.ofPattern("MMM d, h:mm a");
        g.drawString(start.format(format), LEFT, getHeight() - 12);
        g.drawString("now", right - g.getFontMetrics().stringWidth("now"), getHeight() - 12);

        // the number stays the same until the next record, so it looks like stairs
        g.setColor(new Color(61, 90, 153));
        g.setStroke(new BasicStroke(2));
        for (int i = 0; i < history.size(); i++) {
            int x = getX(history.get(i).getTime());
            int y = getY(history.get(i).getSeats().getEnrolled());
            int nextX = right;
            if (i + 1 < history.size()) {
                nextX = getX(history.get(i + 1).getTime());
                int nextY = getY(history.get(i + 1).getSeats().getEnrolled());
                g.drawLine(nextX, y, nextX, nextY);
            }
            g.drawLine(x, y, nextX, y);
        }
        g.drawString(latest.getSeatsText(), right + 8, getY(latest.getEnrolled()) + 4);
    }

    private int getX(LocalDateTime time) {
        double total = Math.max(1, Duration.between(start, end).toMillis());
        double passed = Duration.between(start, time).toMillis();
        return LEFT + (int) (passed / total * (getWidth() - LEFT - RIGHT));
    }

    private int getY(int seats) {
        int height = getHeight() - TOP - BOTTOM;
        return TOP + height - (int) ((double) seats / highest * height);
    }
}
