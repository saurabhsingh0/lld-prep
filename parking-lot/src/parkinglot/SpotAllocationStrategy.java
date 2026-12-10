package parkinglot;

import java.util.List;
import java.util.Optional;

public interface SpotAllocationStrategy {
    /** Finds a spot that fits the vehicle and claims it. Empty if the lot has no fitting free spot. */
    Optional<ParkingSpot> allocate(List<ParkingFloor> parkingFloors, Vehicle vehicle); 
}
