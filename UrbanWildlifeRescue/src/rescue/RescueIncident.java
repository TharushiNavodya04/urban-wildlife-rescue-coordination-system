package rescue;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// A reported wildlife incident.
// Composition: the Animal is created INSIDE the incident and has no meaning without it.
// Association: Reporter (who reported it) and RescueTeam (0..1, set when a team is assigned).
// Mutable fields are changed only through synchronized methods, so several threads can use one incident safely.
public class RescueIncident {
    private final String incidentId;
    private final Animal animal;                       // composition
    private final Reporter reporter;                   // association
    private final String location;
    private final int environmentalRisk;               // 1 (low) to 5 (high)
    private final int numberOfAnimals;
    private final boolean immediateDanger;
    private final List<String> requiredSkills;         // worked out from the animal type and condition
    private final List<String> requiredEquipment;      // the "special requirements" entered by the reporter
    private final LocalDateTime reportedAt;
    private int priorityScore;
    private PriorityLevel priorityLevel;
    private IncidentStatus status;
    private RescueTeam assignedTeam;                   // association 0..1

    // Creates a new incident: status REPORTED, priority not yet assessed.
    // The constructor only stores the data. IncidentManager calls validateDetails() before it registers the incident.
    public RescueIncident(String incidentId, AnimalType animalType, String species, AnimalCondition condition,
                          String location, int environmentalRisk, int numberOfAnimals, boolean immediateDanger,
                          List<String> requiredEquipment, Reporter reporter) {
        this(incidentId, animalType, species, condition, location, environmentalRisk, numberOfAnimals,
                immediateDanger, requiredEquipment, reporter, LocalDateTime.now().withNano(0),
                0, PriorityLevel.LOW, IncidentStatus.REPORTED);
    }

    // Full constructor, used by FileManager when an incident is loaded from a file (package-private)
    RescueIncident(String incidentId, AnimalType animalType, String species, AnimalCondition condition,
                   String location, int environmentalRisk, int numberOfAnimals, boolean immediateDanger,
                   List<String> requiredEquipment, Reporter reporter, LocalDateTime reportedAt,
                   int priorityScore, PriorityLevel priorityLevel, IncidentStatus status) {
        if (incidentId == null || incidentId.trim().isEmpty()) {
            throw new IllegalArgumentException("Incident ID must not be empty");
        }
        if (reporter == null) {
            throw new IllegalArgumentException("An incident needs a reporter");
        }
        this.incidentId = incidentId.trim();
        this.animal = new Animal(animalType, species, condition);        // composition: created inside
        this.reporter = reporter;
        this.location = (location == null) ? "" : location.trim();
        this.environmentalRisk = environmentalRisk;
        this.numberOfAnimals = numberOfAnimals;
        this.immediateDanger = immediateDanger;
        this.requiredEquipment = (requiredEquipment == null) ? new ArrayList<>() : new ArrayList<>(requiredEquipment);
        this.requiredSkills = buildRequiredSkills(animalType, condition);
        this.reportedAt = reportedAt;
        this.priorityScore = priorityScore;
        this.priorityLevel = priorityLevel;
        this.status = status;
    }

    // The skills a team needs: one handling skill for the animal type, plus first aid or trapped rescue
    private static List<String> buildRequiredSkills(AnimalType type, AnimalCondition condition) {
        List<String> skills = new ArrayList<>();
        skills.add(type.name().toLowerCase() + " handling");           // e.g. "bird handling"
        if (condition == AnimalCondition.INJURED) {
            skills.add("first aid");
        } else if (condition == AnimalCondition.TRAPPED) {
            skills.add("trapped rescue");
        }
        return skills;
    }

    // Checks the incident details. Returns true when they are valid; otherwise it throws a RescueException
    // that says exactly what is wrong (MISSING_LOCATION, INVALID_INPUT) - a plain true/false could not do that.
    public boolean validateDetails() throws RescueException {
        if (location.isEmpty()) {
            throw new RescueException("The incident location is missing.", RescueException.MISSING_LOCATION);
        }
        if (environmentalRisk < 1 || environmentalRisk > 5) {
            throw new RescueException("Environmental risk must be between 1 and 5.", RescueException.INVALID_INPUT);
        }
        if (numberOfAnimals < 1) {
            throw new RescueException("The number of animals must be at least 1.", RescueException.INVALID_INPUT);
        }
        return true;
    }

    public synchronized void setPriority(int score, PriorityLevel level) {
        this.priorityScore = score;
        this.priorityLevel = level;
    }

    public synchronized void updateStatus(IncidentStatus newStatus) {
        this.status = newStatus;
    }

    // Records the team that was assigned (the status is changed separately by IncidentManager)
    public synchronized void assignTeam(RescueTeam team) {
        this.assignedTeam = team;
    }

    // An incident is pending while it is waiting for a team
    public synchronized boolean isPending() {
        return status == IncidentStatus.REPORTED || status == IncidentStatus.PENDING_ASSIGNMENT;
    }

    public String getIncidentId() { return incidentId; }
    public Animal getAnimal() { return animal; }
    public Reporter getReporter() { return reporter; }
    public String getLocation() { return location; }
    public int getEnvironmentalRisk() { return environmentalRisk; }
    public int getNumberOfAnimals() { return numberOfAnimals; }
    public boolean isImmediateDanger() { return immediateDanger; }
    public List<String> getRequiredSkills() { return Collections.unmodifiableList(requiredSkills); }
    public List<String> getRequiredEquipment() { return Collections.unmodifiableList(requiredEquipment); }
    public LocalDateTime getReportedAt() { return reportedAt; }
    public synchronized int getPriorityScore() { return priorityScore; }
    public synchronized PriorityLevel getPriorityLevel() { return priorityLevel; }
    public synchronized IncidentStatus getStatus() { return status; }
    public synchronized RescueTeam getAssignedTeam() { return assignedTeam; }

    // One-line summary used in lists
    @Override
    public synchronized String toString() {
        return String.format("%-9s | %-8s | %-7s %-9s | %-18s | %s",
                incidentId, priorityLevel, animal.getAnimalType(), animal.getCondition(), status, location);
    }

    // Multi-line description used by "View Incident"
    public synchronized String toDetailedString() {
        return "Incident ID         : " + incidentId + "\n"
                + "Reported at         : " + reportedAt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + "\n"
                + "Animal              : " + animal.getAnimalType() + " (" + animal.getSpecies() + ")\n"
                + "Condition           : " + animal.getCondition() + "\n"
                + "Number of animals   : " + numberOfAnimals + "\n"
                + "Immediate danger    : " + (immediateDanger ? "Yes" : "No") + "\n"
                + "Location            : " + location + " (environmental risk " + environmentalRisk + "/5)\n"
                + "Special requirements: " + (requiredEquipment.isEmpty() ? "None" : String.join(", ", requiredEquipment)) + "\n"
                + "Reporter            : " + reporter.getContactDetails() + "\n"
                + "Priority            : " + priorityLevel + " (score " + priorityScore + ")\n"
                + "Status              : " + status + "\n"
                + "Assigned team       : " + (assignedTeam == null ? "None" : assignedTeam.getTeamId());
    }
}
