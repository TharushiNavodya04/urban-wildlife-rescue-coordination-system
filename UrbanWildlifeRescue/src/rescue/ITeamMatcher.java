package rescue;

import java.util.List;

public interface ITeamMatcher {
    List<RescueTeam> findSuitableTeams(RescueIncident incident, List<RescueTeam> teams);
}
