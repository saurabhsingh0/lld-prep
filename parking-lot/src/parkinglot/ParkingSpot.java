package parkinglot;

import java.util.concurrent.atomic.AtomicBoolean;

public class ParkingSpot {
    private final String id;
    private final int floor;
    private final SpotSize size;
    private final AtomicBoolean occupied = new AtomicBoolean(false);

    public ParkingSpot(String id, int floor, SpotSize size) {
        this.id = id;
        this.floor = floor;
        this.size = size;
    }

    /** True if this spot is free and the vehicle's type is allowed here. A hint, not a guarantee. */
    public boolean canFitVehicle(Vehicle vehicle){
        return !occupied.get() && vehicle.type().canPark(size);
    }

    /** Atomically claims the spot. Returns true only for the one caller that wins. */
    public boolean tryOccupy() {
        return occupied.compareAndSet(false, true);
    }

    public void release(){
        occupied.set(false);
    }

    public boolean isFree() {return !occupied.get(); }
    public String id()       { return id; }
    public int floor()       { return floor; }
    public SpotSize size()   { return size; }

}
