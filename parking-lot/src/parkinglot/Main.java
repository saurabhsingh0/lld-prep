package parkinglot;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class Main {
    public static void main(String[] args) {
        List<ParkingFloor> floors = List.of(
                buildFloor(0, 2, 3, 1),
                buildFloor(1, 2, 3, 1));

        MutableClock clock = new MutableClock(Instant.parse("2026-12-10T09:00:00Z"));

        // Rates in cents per started hour; adjust to match your HourlyPricing constructor
        PricingStrategy pricing = new HourlyPricing(Map.of(
                VehicleType.BIKE, 100L,
                VehicleType.CAR, 300L,
                VehicleType.TRUCK, 500L,
                VehicleType.BUS, 800L));

        ParkingLot lot = new ParkingLot(floors, new LowestFloorFirstAllocation(), pricing, clock);
        lot.subscribe(new DisplayBoard());

        // 1. Park
        Vehicle car = new Vehicle("ABC-123", VehicleType.CAR);
        Ticket ticket = lot.park(car).orElseThrow(() -> new IllegalStateException("Lot is full"));
        System.out.println("Parked: " + ticket);

        // 2. Same car again -> rejected
        try {
            lot.park(car);
        } catch (IllegalStateException e) {
            System.out.println("Rejected: " + e.getMessage());
        }

        // 3. Exit 2h30m later -> charged 3 started hours
        clock.advance(Duration.ofMinutes(150));
        long fee = lot.exit(ticket);
        System.out.printf("Fee: $%d.%02d%n", fee / 100, fee % 100);   // expect $9.00

        // 4. Reuse the same ticket -> rejected
        try {
            lot.exit(ticket);
        } catch (IllegalStateException e) {
            System.out.println("Rejected: " + e.getMessage());
        }
    }

    private static ParkingFloor buildFloor(int number, int small, int medium, int large) {
        List<ParkingSpot> spots = new ArrayList<>();
        addSpots(spots, number, SpotSize.SMALL, small);
        addSpots(spots, number, SpotSize.MEDIUM, medium);
        addSpots(spots, number, SpotSize.LARGE, large);
        return new ParkingFloor(number, spots);
    }

    private static void addSpots(List<ParkingSpot> spots, int floor, SpotSize size, int count) {
        for (int i = 1; i <= count; i++) {
            spots.add(new ParkingSpot("F" + floor + "-" + size + "-" + i, floor, size));
        }
    }

    /** Test clock you can move forward, so "2.5 hours later" doesn't mean waiting 2.5 hours. */
    static final class MutableClock extends Clock {
        private volatile Instant now;

        MutableClock(Instant start) { this.now = start; }

        void advance(Duration d) { now = now.plus(d); }

        @Override public Instant instant()          { return now; }
        @Override public ZoneId getZone()           { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
    }
}
