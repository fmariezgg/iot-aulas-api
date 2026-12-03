package ni.edu.uam.iotaulas.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "classroom")
public class Classroom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "building_id", nullable = false)
    private Building building;

    @Column(nullable = false, length = 30)
    private String code;

    @Column(nullable = false)
    private int floor;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false)
    private boolean active = true;

    protected Classroom() {
    }

    public Classroom(Building building, String code, int floor, int capacity) {
        this.building = building;
        this.code = code;
        this.floor = floor;
        this.capacity = capacity;
    }

    public Long getId() { return id; }
    public Building getBuilding() { return building; }
    public String getCode() { return code; }
    public int getFloor() { return floor; }
    public int getCapacity() { return capacity; }
    public boolean isActive() { return active; }
}
