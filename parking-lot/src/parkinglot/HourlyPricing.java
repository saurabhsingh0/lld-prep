package parkinglot;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;

public class HourlyPricing implements PricingStrategy {

    private final Map<VehicleType, Long> centsPerHour;

    public HourlyPricing(Map<VehicleType, Long> centsPerHour) {
        this.centsPerHour = new EnumMap<>(centsPerHour);
        for (VehicleType type : VehicleType.values()) {
            if (!this.centsPerHour.containsKey(type)) {
                throw new IllegalArgumentException("Missing hourly rate for " + type);
            }
        }
    }

    @Override
    public long calculateFee(Ticket ticket, Duration parked) {
        long minutes = Math.max(1, parked.toMinutes());         // under a minute still counts as 1 hour
        long startedHours = (minutes + 59) / 60;                 // round up: 150 min → 3 hours
        long rate = centsPerHour.get(ticket.vehicle().type());
        return startedHours * rate;
    }
}
