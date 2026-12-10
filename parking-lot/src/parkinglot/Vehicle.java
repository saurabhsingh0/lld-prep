package parkinglot;

public record Vehicle(String plate, VehicleType type) {
    public Vehicle {
        if(plate == null || plate.isBlank()) throw new IllegalArgumentException("Plate is equired");
        if(type == null) throw new IllegalArgumentException("Vechicle Type is required");
    }
    
}
