package parkinglot;

import java.time.Duration;

public interface PricingStrategy {
    long calculateFee(Ticket ticket, Duration duration);
}
