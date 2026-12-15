package rescue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

// Realization: TeamMatcher implements ITeamMatcher.
public class TeamMatcher implements ITeamMatcher {

    @Override
    public List<RescueTeam> findSuitableTeams(RescueIncident incident, List<RescueTeam> teams) {
        List<RescueTeam> suitable = new ArrayList<>();
        for (RescueTeam team : teams) {
            if (team.isAvailable()
                    && team.canHandle(incident.getAnimal().getAnimalType())
                    && team.hasSkills(incident.getRequiredSkills())
                    && team.hasEquipment(incident.getRequiredEquipment())) {
                suitable.add(team);
            }
        }
        suitable.sort(Comparator.comparingInt((RescueTeam team) -> matchScore(team)).reversed()
                .thenComparing(RescueTeam::getTeamId));
        return suitable;
    }

    private int matchScore(RescueTeam team) {
        int score = 50;
        score += (team.getMaxSimultaneousIncidents() - team.getActiveIncidents()) * 10;
        if (team.getStatus() == TeamStatus.AVAILABLE) {
            score += 20;
        }
        score -= (team.getAnimalCategories().size() - 1) * 5;      // fewer categories = more specialised
        return score;
    }
}
