package parkinglot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class LowestFloorFirstAllocation implements SpotAllocationStrategy {
    @Override
    public Optional<ParkingSpot> allocate(List<ParkingFloor> floors, Vehicle vehicle) {
        List<ParkingFloor> ordered = new ArrayList<>(floors);
        ordered.sort(Comparator.comparingInt(ParkingFloor::number));

        for(ParkingFloor floor: ordered){
            for(SpotSize size: SpotSize.values()){
                for(ParkingSpot spot: floor.spots()){
                    if(spot.size() == size && spot.canFitVehicle(vehicle)){
                        if(spot.tryOccupy()){
                            return Optional.of(spot);
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }
}
