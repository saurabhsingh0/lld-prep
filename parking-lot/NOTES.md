# Parking Lot — LLD Notes

**Date:** 2026-12-03 (Steps 1–6 in progress)
**Time taken:**
**Self-score (1–4):**

---

## 1. Clarify — questions & answers

### Vehicles and spots
- Which vehicle types are supported?
  - Bike, Car, Truck, Bus.
- Does each type need its own spot size? Can a smaller vehicle use a bigger spot?
  - Three spot sizes: SMALL (bike), MEDIUM (car), LARGE (truck, bus).
  - A vehicle prefers its own size; if none is free it may take a larger spot (bike → car spot), never a smaller one.
  - A bus takes one LARGE spot (keeps the model simple; multi-spot buses are an extension).
- One floor or multiple floors?
  - Multiple floors, each with a mix of spot sizes.

### Charging
- Rate model: per hour / per started hour / flat? Varies by vehicle type, spot type, or both?
  - Two pricing models: hourly (per started hour) and flat day rate (per started 24 hours).
  - The lot is configured with one model; it can be swapped without changing other code.
  - Rates vary by vehicle type (bike < car < truck < bus).
- When is the fee calculated — entry or exit?
  - At exit, from entry time to exit time.
- Is payment in scope, or do we just return the amount owed?
  - Return the amount owed; actual payment processing is out of scope.

### Operations
- One entry/exit gate or several? (Concurrency?)
  - Several entry and exit gates running at the same time.
- What happens when the lot is full?
  - Entry is rejected with a "no spot available" message for that vehicle type.
- Does anyone need to see availability (e.g. a display board)?
  - Yes: a display board shows free spots per floor and per spot size, updated on every entry and exit.

## Functional requirements
1. A vehicle (bike, car, truck, bus) can enter, be assigned the nearest free spot that fits it, and receive a ticket.
2. A vehicle can exit with its ticket; the system calculates the fee, frees the spot, and closes the ticket.
3. The system calculates fees with a configurable pricing model: hourly or flat day rate, with rates per vehicle type.
4. The system shows free spots per floor and per spot size, updated on every entry and exit.
5. The system rejects entry when no suitable spot is free, and rejects a vehicle that is already parked.

## Non-functional requirements
1. Multiple entry and exit gates operate concurrently; two entries must never be assigned the same spot.
2. Adding a new vehicle type or pricing model should need a new class or enum value, not edits across the code.

## Out of scope
- Reservations and monthly passes
- EV charging spots
- Real payment processing (we only return the amount owed)
- Lost tickets
- Buses that need several adjacent spots

---

## 2. Entities & actors
| Entity | Kind | Responsibility |
|--------|------|----------------|
| `SpotSize` | enum | Lists the fixed spot sizes: SMALL, MEDIUM, LARGE. |
| `VehicleType` | enum | Lists BIKE, CAR, TRUCK, BUS and answers `canPark(spotSize)`. The fit rule lives here only. |
| `Vehicle` | record | Identifies one vehicle by plate and type. |
| `ParkingSpot` | class | Knows its id, floor and size; claims itself for a vehicle and releases itself safely. |
| `ParkingFloor` | class | Owns its spots and counts free spots per size. |
| `Ticket` | record | Records ticket id, vehicle, spot and entry time; never changes after creation. |
| `SpotAllocationStrategy` | interface | Chooses a free spot that fits a vehicle. Default: `LowestFloorFirstAllocation`. |
| `PricingStrategy` | interface | Calculates the fee in cents for a stay. Implementations: `HourlyPricing`, `FlatDayPricing` (rates per vehicle type). |
| `AvailabilityListener` | interface | Gets notified when a floor's availability changes. |
| `DisplayBoard` | class | Implements `AvailabilityListener`; shows free spots per floor and size. |
| `ParkingLot` | class | Coordinates everything: `park(vehicle)` → ticket, `exit(ticket)` → fee; tracks active tickets. Gates call this. |

**Not classes, and why**
- **Fee:** a `long` in cents returned by `exit()`. Payment is out of scope, and money is never a `double`.
- **Gate:** each gate is a thread calling `park()` / `exit()` on `ParkingLot`; a class adds nothing until gates have their own behaviour.

## 3. Relationships
- `ParkingLot` —(composition, 1..*)→ `ParkingFloor`
- `ParkingFloor` —(composition, 1..*)→ `ParkingSpot`
- `Ticket` —(association, 1)→ `Vehicle`
- `Ticket` —(association, 1)→ `ParkingSpot`
- `ParkingLot` —(association, 0..*)→ `Ticket` (active tickets; removed at exit)
- `ParkingLot` —(dependency, injected, 1)→ `SpotAllocationStrategy`
- `ParkingLot` —(dependency, injected, 1)→ `PricingStrategy`
- `HourlyPricing`, `FlatDayPricing` —(implements)→ `PricingStrategy`
- `LowestFloorFirstAllocation` —(implements)→ `SpotAllocationStrategy`
- `Vehicle` —(association, 1)→ `VehicleType`
- `ParkingLot` —(association, 0..*)→ `AvailabilityListener` (interface; `DisplayBoard` implements it)

**Rules learned**
- Passed in through the constructor as an interface → dependency, not composition. Composition = "I create it and it dies with me".
- "Is a kind of" → implements. "Has a" → association or composition.

## 4. Patterns & why
| Pattern | Where | Why |
|---------|-------|-----|
| Strategy | `SpotAllocationStrategy`, `PricingStrategy` | The two rules that vary by setup. A new rule = a new class; `ParkingLot` never changes (Open/Closed). |
| Observer | Subject: `ParkingLot`. Observers: `AvailabilityListener` → `DisplayBoard` | Boards update on every park/exit. A mobile app or logger can subscribe later without changing `ParkingLot`. |
| Facade | `ParkingLot` | Gates only call `park(vehicle)` and `exit(ticket)`; floors, spots, strategies and tickets stay hidden. |
| Singleton | Rejected | Global state breaks test isolation; creating one lot and passing it around (dependency injection) gives the same benefit. |

## 5. Main flow walkthrough
**Park:** car `ABC-123` arrives at a gate.
1. Gate calls `parkingLot.park(vehicle)`.
2. `ParkingLot` checks active tickets: if `ABC-123` is already parked → reject.
3. `ParkingLot` asks `SpotAllocationStrategy` for a spot; the spot is found **and claimed in one atomic step** (no other gate can take it).
4. `ParkingLot` creates a `Ticket` (id, vehicle, spot, entry time from `Clock`).
5. `ParkingLot` records the ticket in active tickets.
6. `ParkingLot` notifies `AvailabilityListener`s (spot taken).
7. Return the ticket.
- **Failure:** no spot fits → strategy returns nothing → `park()` rejects the car.

**Exit:** same car, 2h 30m later, with its ticket.
1. Gate calls `parkingLot.exit(ticket)`.
2. `ParkingLot` removes the ticket from active tickets; if it wasn't there → reject.
3. `ParkingLot` computes duration = now (from `Clock`) − ticket entry time.
4. `PricingStrategy` calculates the fee (cents) from ticket + duration.
5. The spot releases itself.
6. `ParkingLot` notifies `AvailabilityListener`s (spot free).
7. Return the fee.
- **Failure:** ticket not in active tickets (already used or unknown) → reject.

## 6. Code notes
**Done:** `SpotSize`, `VehicleType`, `Vehicle`, `ParkingSpot`, `ParkingFloor`, `Ticket`, `SpotAllocationStrategy`, `PricingStrategy`, `AvailabilityListener`, `LowestFloorFirstAllocation`, `HourlyPricing`
**Left:** `DisplayBoard`, `ParkingLot`, `Main` (park a car, fake 2.5h passing, exit, print fee)

**Review lessons**
- Name methods for what they do: `allocate` (changes state), not `getParkingSpot` (sounds read-only).
- Return `Optional<ParkingSpot>` instead of `null` when there may be no result.
- `ParkingSpot.canFit()` is only a hint; `tryOccupy()` (`AtomicBoolean.compareAndSet`) makes the final decision.
- `final` field ≠ immutable value: a `final AtomicBoolean` can still change state.
- Store copies of collections (`List.copyOf`) so outsiders can't add or remove spots.
- Use records for immutable data (`Vehicle`, `Ticket`) and `id()`-style accessors throughout.
- Use `Duration` for stays and `long` cents for money; inject a `Clock` so time is testable.
- Spell type names carefully (`Strategy`, not `Stratergy`); the file name must match the public type.

## 7. Extensions & hardening
- Concurrency:
- Edge cases:
- How to add a new vehicle type / pricing rule:

---

## Decisions (5-line summary)
1. Entities:
2. Patterns used and why:
3. One trade-off:
4. What I'd change next time:
5. Time taken: