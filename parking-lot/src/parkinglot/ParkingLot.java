package parkinglot;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.stream.Collectors;


public class ParkingLot {
    private final List<ParkingFloor> parkingFloors;
    private final Map<Integer, ParkingFloor> floorsByNumber;
    private final Map<String, Ticket> activeTickets;
    private final SpotAllocationStrategy spotAllocationStrategy;
    private final PricingStrategy pricingStrategy;
    private final List<AvailabilityListener> listeners;
    private final Clock clock;

    public ParkingLot(List<ParkingFloor> floors, 
                     SpotAllocationStrategy spotAllocationStrategy,
                     PricingStrategy pricingStrategy,
                     Clock clock) {
    this.parkingFloors = List.copyOf(floors);          // defensive copy
    // toMap throws on duplicate floor numbers -> bad layout fails at startup
    this.floorsByNumber = parkingFloors.stream().collect(Collectors.toMap(ParkingFloor::number, Function.identity()));
    this.spotAllocationStrategy = Objects.requireNonNull(spotAllocationStrategy);
    this.pricingStrategy = Objects.requireNonNull(pricingStrategy);
    this.clock = Objects.requireNonNull(clock);
    this.activeTickets = new ConcurrentHashMap<>();  
    this.listeners = new CopyOnWriteArrayList<>();
    }

    public void subscribe(AvailabilityListener listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    /** Parks the vehicle. Empty if no fitting spot is free; throws if it is already parked. */
    public Optional<Ticket> park(Vehicle vehicle){

        // Fast path only: cheap, but not a guarantee (another gate may insert right after)
        if (activeTickets.containsKey(vehicle.plate())) {
            throw alreadyParked(vehicle);
        }

        Optional<ParkingSpot> maybeSpot = spotAllocationStrategy.allocate(parkingFloors, vehicle);
        if (maybeSpot.isEmpty()) {
            return Optional.empty();
        }
        ParkingSpot spot = maybeSpot.get();   // already claimed by allocate()

        Ticket ticket = new Ticket(UUID.randomUUID().toString(), vehicle, spot, clock.instant());

        // The real guarantee: atomic insert. null = we won; non-null = lost the race
        Ticket existing = activeTickets.putIfAbsent(vehicle.plate(), ticket);
        if (existing != null) {
            spot.release();                    // give back the spot we claimed
            throw alreadyParked(vehicle);
        }

        notifyListeners(spot.floor());
        return Optional.of(ticket);

    }


    private void notifyListeners(int floorNumber) {
        ParkingFloor floor = floorsByNumber.get(floorNumber);
        for (AvailabilityListener listener : listeners) {
            listener.onAvailabilityChanged(floor);
        }
    }


    private static IllegalStateException alreadyParked(Vehicle vehicle) {
        return new IllegalStateException("Vehicle " + vehicle.plate() + " is already parked");
    }

    /** Closes the ticket and frees its spot. Returns the fee in cents. */
    public long exit(Ticket ticket) {
        // Atomic gate: removes only if this plate maps to THIS exact ticket.
        // Second use of the same ticket, or a stale/forged one, gets false.
        boolean removed = activeTickets.remove(ticket.vehicle().plate(), ticket);
        if (!removed) {
            throw new IllegalStateException("Ticket " + ticket.id() + " is not active");
        }

        Duration stay = Duration.between(ticket.entryTime(), clock.instant());
        long fee = pricingStrategy.calculateFee(ticket, stay);   // use your method's real name

        ticket.spot().release();
        notifyListeners(ticket.spot().floor());
        return fee;
    }


}
