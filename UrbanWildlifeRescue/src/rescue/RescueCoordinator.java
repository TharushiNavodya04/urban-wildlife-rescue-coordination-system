package rescue;

// Generalization: a RescueCoordinator is a kind of Person.
// Association: the coordinator operates the IncidentManager (1 coordinator -> 1 manager).
public class RescueCoordinator extends Person {
    private final String coordinatorId;
    private final IncidentManager manager;

    public RescueCoordinator(String name, String contactNumber, String email,
                             String coordinatorId, IncidentManager manager) {
        super(name, contactNumber, email);
        if (coordinatorId == null || coordinatorId.trim().isEmpty()) {
            throw new IllegalArgumentException("Coordinator ID must not be empty");
        }
        if (manager == null) {
            throw new IllegalArgumentException("A coordinator needs an IncidentManager");
        }
        this.coordinatorId = coordinatorId.trim();
        this.manager = manager;
    }

    // Use case: Assign Rescue Team. The manager checks availability and equipment
    // and throws RescueException (TEAM_UNAVAILABLE, MISSING_EQUIPMENT ...) if the team is not suitable.
    public void assignTeam(RescueIncident incident, RescueTeam team) throws RescueException {
        manager.assignTeam(incident, team);
    }

    // Use case: Update Incident Status
    public void updateStatus(String incidentId, IncidentStatus status) throws RescueException {
        manager.updateStatus(incidentId, status);
    }

    public String getCoordinatorId() { return coordinatorId; }

    // Polymorphism: overrides the abstract method of Person
    @Override
    public String getRole() {
        return "Rescue Coordinator";
    }
}
