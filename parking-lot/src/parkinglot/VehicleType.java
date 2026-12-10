package parkinglot;

import java.util.EnumSet;
import java.util.Set;


public enum VehicleType {
    BIKE  (EnumSet.of(SpotSize.SMALL, SpotSize.MEDIUM, SpotSize.LARGE)),
    CAR   (EnumSet.of(SpotSize.MEDIUM, SpotSize.LARGE)),
    TRUCK (EnumSet.of(SpotSize.LARGE)),
    BUS   (EnumSet.of(SpotSize.LARGE));

    private final Set<SpotSize> allowedSizes;

    VehicleType(Set<SpotSize> allowedSizes) {
        this.allowedSizes = allowedSizes;
    }

    public boolean canPark(SpotSize size) {
        return allowedSizes.contains(size);
    }
}
