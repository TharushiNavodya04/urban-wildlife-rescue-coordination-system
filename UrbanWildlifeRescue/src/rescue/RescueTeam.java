package rescue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class RescueTeam {
    private final String teamId;
    private final List<String> rescueSkills;
    private final Set<AnimalType> animalCategories;
    private final List<Equipment> equipment;
    private final int maxSimultaneousIncidents;
    private TeamStatus status;
    private int currentWorkload;

    public RescueTeam(String teamId, List<String> rescueSkills, Set<AnimalType> animalCategories,
                      List<Equipment> equipment, int maxSimultaneousIncidents) {
        if (teamId == null || teamId.isBlank()) {
            throw new IllegalArgumentException("Team ID is required");
        }
        if (animalCategories == null || animalCategories.isEmpty()) {
            throw new IllegalArgumentException("At least one animal category is required");
        }
        if (maxSimultaneousIncidents <= 0) {
            throw new IllegalArgumentException("Maximum simultaneous incidents must be positive");
        }
        this.teamId = teamId;
        this.rescueSkills = new ArrayList<>(rescueSkills);
        this.animalCategories = EnumSet.copyOf(animalCategories);
        this.equipment = new ArrayList<>(equipment);
        this.maxSimultaneousIncidents = maxSimultaneousIncidents;
        this.status = TeamStatus.AVAILABLE;
        this.currentWorkload = 0;
    }

    public String getTeamId() {
        return teamId;
    }

    public List<String> getRescueSkills() {
        return Collections.unmodifiableList(rescueSkills);
    }

    public Set<AnimalType> getAnimalCategories() {
        return Collections.unmodifiableSet(animalCategories);
    }

    public List<Equipment> getEquipment() {
        return Collections.unmodifiableList(equipment);
    }

    public int getMaxSimultaneousIncidents() {
        return maxSimultaneousIncidents;
    }

    public TeamStatus getStatus() {
        return status;
    }

    public int getCurrentWorkload() {
        return currentWorkload;
    }

    public void setStatus(TeamStatus status) {
        this.status = status;
    }

    public boolean hasCapacity() {
        return currentWorkload < maxSimultaneousIncidents;
    }

    public boolean isAvailable() {
        return status != TeamStatus.UNAVAILABLE && hasCapacity();
    }

    public boolean canHandle(AnimalType type) {
        return animalCategories.contains(type);
    }

    public boolean hasEquipment(List<Equipment> required) {
        return equipment.containsAll(required);
    }

    public void addIncident() {
        if (!isAvailable()) {
            throw new IllegalStateException("Team " + teamId + " cannot take another incident");
        }
        currentWorkload++;
        if (!hasCapacity()) {
            status = TeamStatus.ASSIGNED;
        }
    }

    public void releaseIncident() {
        if (currentWorkload == 0) {
            throw new IllegalStateException("Team " + teamId + " has no incident to release");
        }
        currentWorkload--;
        if (status == TeamStatus.ASSIGNED && hasCapacity()) {
            status = TeamStatus.AVAILABLE;
        }
    }

    @Override
    public String toString() {
        return teamId + " [" + status + ", workload " + currentWorkload + "/" + maxSimultaneousIncidents + "]";
    }
}
