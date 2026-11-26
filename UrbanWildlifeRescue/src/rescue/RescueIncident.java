package rescue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RescueIncident {
    private final String incidentId;
    private final String location;
    private final int numberOfAnimals;
    private final boolean immediateDanger;
    private final List<Equipment> requiredEquipment;
    private final LocalDateTime reportedAt;
    private int priorityScore;
    private PriorityLevel priorityLevel;
    private IncidentStatus status;
    private RescueTeam assignedTeam;

    public RescueIncident(String incidentId, String location, int numberOfAnimals,
                          boolean immediateDanger, List<Equipment> requiredEquipment) {
        if (incidentId == null || incidentId.isBlank()) {
            throw new IllegalArgumentException("Incident ID is required");
        }
        if (location == null || location.isBlank()) {
            throw new IllegalArgumentException("Location is required");
        }
        if (numberOfAnimals <= 0) {
            throw new IllegalArgumentException("Number of animals must be positive");
        }
        this.incidentId = incidentId;
        this.location = location;
        this.numberOfAnimals = numberOfAnimals;
        this.immediateDanger = immediateDanger;
        this.requiredEquipment = new ArrayList<>(requiredEquipment);
        this.reportedAt = LocalDateTime.now();
        this.status = IncidentStatus.REPORTED;
    }

    public String getIncidentId() {
        return incidentId;
    }

    public String getLocation() {
        return location;
    }

    public int getNumberOfAnimals() {
        return numberOfAnimals;
    }

    public boolean isImmediateDanger() {
        return immediateDanger;
    }

    public List<Equipment> getRequiredEquipment() {
        return Collections.unmodifiableList(requiredEquipment);
    }

    public LocalDateTime getReportedAt() {
        return reportedAt;
    }

    public int getPriorityScore() {
        return priorityScore;
    }

    public PriorityLevel getPriorityLevel() {
        return priorityLevel;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public RescueTeam getAssignedTeam() {
        return assignedTeam;
    }

    public void setPriority(int score, PriorityLevel level) {
        this.priorityScore = score;
        this.priorityLevel = level;
    }

    public boolean isPending() {
        return status == IncidentStatus.PENDING_ASSIGNMENT;
    }

    public void markPending() {
        if (assignedTeam != null) {
            throw new IllegalStateException("Incident " + incidentId + " already has a team");
        }
        status = IncidentStatus.PENDING_ASSIGNMENT;
    }

    public void assignTeam(RescueTeam team) {
        if (assignedTeam != null) {
            throw new IllegalStateException("Incident " + incidentId + " already has a team");
        }
        if (!team.hasEquipment(requiredEquipment)) {
            throw new IllegalStateException("Team " + team.getTeamId() + " lacks the required equipment");
        }
        team.addIncident();
        assignedTeam = team;
        status = IncidentStatus.ASSIGNED;
    }

    public void updateStatus(IncidentStatus newStatus) {
        boolean needsTeam = newStatus == IncidentStatus.IN_PROGRESS || newStatus == IncidentStatus.COMPLETED;
        if (needsTeam && assignedTeam == null) {
            throw new IllegalStateException("Incident " + incidentId + " has no team assigned");
        }
        if (newStatus == IncidentStatus.COMPLETED) {
            assignedTeam.releaseIncident();
        }
        status = newStatus;
    }

    @Override
    public String toString() {
        return incidentId + " at " + location + " [" + status + ", priority " + priorityLevel + "]";
    }
}
