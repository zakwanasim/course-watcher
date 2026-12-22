package coursewatcher;

import java.time.LocalDateTime;

// how full a class was at a certain time
public class SeatRecord {
    private LocalDateTime time;
    private Seats seats;

    public SeatRecord(LocalDateTime time, Seats seats) {
        this.time = time;
        this.seats = seats;
    }

    public LocalDateTime getTime() {
        return time;
    }

    public Seats getSeats() {
        return seats;
    }
}
