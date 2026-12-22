package coursewatcher;

// how full a class is
public class Seats {
    private int enrolled;
    private int capacity;
    private int waiting;
    private int waitlistCapacity;

    public Seats(int enrolled, int capacity, int waiting, int waitlistCapacity) {
        this.enrolled = enrolled;
        this.capacity = capacity;
        this.waiting = waiting;
        this.waitlistCapacity = waitlistCapacity;
    }

    public int getEnrolled() {
        return enrolled;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getWaiting() {
        return waiting;
    }

    public int getWaitlistCapacity() {
        return waitlistCapacity;
    }

    public boolean isFull() {
        return enrolled >= capacity;
    }

    public boolean sameAs(Seats other) {
        return enrolled == other.enrolled && capacity == other.capacity
                && waiting == other.waiting && waitlistCapacity == other.waitlistCapacity;
    }

    // like "12/40", same as schedule builder
    public String getSeatsText() {
        return enrolled + "/" + capacity;
    }

    public String getWaitlistText() {
        if (waitlistCapacity == 0) {
            return "None";
        }
        return waiting + "/" + waitlistCapacity;
    }
}
