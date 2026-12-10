package parkinglot;

/** Observer: notified whenever a floor's availability changes (a spot taken or freed). */
public interface AvailabilityListener {
    void onAvailabilityChanged(ParkingFloor floor);
}
