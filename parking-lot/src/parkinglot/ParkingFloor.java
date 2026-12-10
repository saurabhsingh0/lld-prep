package parkinglot;

import java.util.List;

public class ParkingFloor {
    private final int number;
    private final List<ParkingSpot> spots;

    ParkingFloor(int number, List<ParkingSpot> spots){
        this.number  = number;
        this.spots = List.copyOf(spots);
    }

    public int number() {
        return number;
    }

    public List<ParkingSpot> spots() {
        return spots;   // safe: List.copyOf made it unmodifiable
    }

    public long freeCount(SpotSize size){
        return spots.stream().filter(s -> s.size() == size && s.isFree()).count();
    }
}
