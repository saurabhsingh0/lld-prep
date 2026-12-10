package parkinglot;

public class DisplayBoard implements AvailabilityListener {
    
    @Override
    public void onAvailabilityChanged(ParkingFloor floor) {
        for (SpotSize size: SpotSize.values()){
            System.out.printf("Floor %d %s: %d free%n", floor.number(), size, floor.freeCount(size));
        }
    }
}
