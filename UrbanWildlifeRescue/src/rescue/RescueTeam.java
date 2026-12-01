package rescue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// A rescue team with its members, skills, equipment and workload.
// Composition: the TeamMembers are created INSIDE the team (addMember) and have no meaning without it.
// Aggregation: the Equipment is created outside and passed in (addEquipment); it can exist on its own.
public class RescueTeam {
    private final String teamId;
    private final List<TeamMember> members = new ArrayList<>();          // composition
    private final List<Equipment> equipment = new ArrayList<>();         // aggregation
    private final List<AnimalType> animalCategories;
    private final List<String> rescueSkills;
    private final int maxSimultaneousIncidents;
    private TeamStatus status = TeamStatus.AVAILABLE;
    private int activeIncidents = 0;

    // The constructor only stores the data. IncidentManager calls validateProfile() before it registers the team.
    public RescueTeam(String teamId, List<AnimalType> animalCategories, List<String> rescueSkills,
                      int maxSimultaneousIncidents) {
        this.teamId = (teamId == null) ? "" : teamId.trim();
        this.animalCategories = (animalCategories == null) ? new ArrayList<>() : new ArrayList<>(animalCategories);
        this.rescueSkills = (rescueSkills == null) ? new ArrayList<>() : new ArrayList<>(rescueSkills);
        this.maxSimultaneousIncidents = maxSimultaneousIncidents;
    }

    // Composition: the member is created inside the team
    public void addMember(String name, String contactNumber, String email, String memberId, List<String> skills) {
        members.add(new TeamMember(name, contactNumber, email, memberId, skills));
    }

    // Aggregation: the equipment object already exists and is passed in
    public void addEquipment(Equipment item) {
        if (item == null) {
            throw new IllegalArgumentException("Equipment must not be null");
        }
        equipment.add(item);
    }

    // Checks that the team information is acceptable. Returns true when it is valid; otherwise it throws
    // a RescueException (INVALID_TEAM) that says exactly what is wrong - a plain true/false could not do that.
    public boolean validateProfile() throws RescueException {
        if (teamId.isEmpty()) {
            throw new RescueException("Team ID must not be empty.", RescueException.INVALID_TEAM);
        }
        if (members.isEmpty()) {
            throw new RescueException("Team " + teamId + " must have at least one member.", RescueException.INVALID_TEAM);
        }
        if (animalCategories.isEmpty()) {
            throw new RescueException("Team " + teamId + " must handle at least one animal category.",
                    RescueException.INVALID_TEAM);
        }
        if (maxSimultaneousIncidents < 1) {
            throw new RescueException("Maximum simultaneous incidents must be at least 1.", RescueException.INVALID_TEAM);
        }
        return true;
    }

    // Used when a team is loaded from a file: restores the saved status and workload
    synchronized void restoreState(TeamStatus savedStatus, int savedActiveIncidents) throws RescueException {
        if (savedStatus == null || savedActiveIncidents < 0 || savedActiveIncidents > maxSimultaneousIncidents) {
            throw new RescueException("Invalid saved state for team " + teamId + ".", RescueException.INVALID_TEAM);
        }
        this.status = savedStatus;
        this.activeIncidents = savedActiveIncidents;
    }

    // Can the team take one more incident without passing its limit?
    public synchronized boolean hasCapacity() {
        return activeIncidents < maxSimultaneousIncidents;
    }

    // Available = not marked UNAVAILABLE and still has capacity
    public synchronized boolean isAvailable() {
        return status != TeamStatus.UNAVAILABLE && hasCapacity();
    }

    public boolean canHandle(AnimalType type) {
        return animalCategories.contains(type);
    }

    // True if the team has every required skill (ignoring upper/lower case)
    public boolean hasSkills(List<String> required) {
        for (String need : required) {
            boolean found = false;
            for (String skill : rescueSkills) {
                if (skill.equalsIgnoreCase(need.trim())) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    // True if the team owns a usable item for every requirement
    public boolean hasEquipment(List<String> required) {
        for (String need : required) {
            boolean found = false;
            for (Equipment item : equipment) {
                if (item.matches(need)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    // Adds one incident to the workload. Synchronized: two threads must not both take the last free place.
    public synchronized void takeIncident() throws RescueException {
        if (!isAvailable()) {
            throw new RescueException("Team " + teamId + " is not available.", RescueException.TEAM_UNAVAILABLE);
        }
        activeIncidents++;
        status = TeamStatus.ASSIGNED;
    }

    // Removes one incident from the workload; the team becomes AVAILABLE when it has none left
    public synchronized void releaseIncident() {
        if (activeIncidents > 0) {
            activeIncidents--;
        }
        if (activeIncidents == 0 && status == TeamStatus.ASSIGNED) {
            status = TeamStatus.AVAILABLE;
        }
    }

    public String getTeamId() { return teamId; }
    public List<TeamMember> getMembers() { return Collections.unmodifiableList(members); }
    public List<Equipment> getEquipment() { return Collections.unmodifiableList(equipment); }
    public List<AnimalType> getAnimalCategories() { return Collections.unmodifiableList(animalCategories); }
    public List<String> getRescueSkills() { return Collections.unmodifiableList(rescueSkills); }
    public synchronized TeamStatus getStatus() { return status; }
    public int getMaxSimultaneousIncidents() { return maxSimultaneousIncidents; }
    public synchronized int getActiveIncidents() { return activeIncidents; }

    @Override
    public synchronized String toString() {
        return String.format("%s | %-11s | workload %d/%d | handles %s | skills %s",
                teamId, status, activeIncidents, maxSimultaneousIncidents, animalCategories, rescueSkills);
    }
}
