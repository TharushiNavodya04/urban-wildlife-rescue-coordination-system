package rescue;

import java.util.List;

// Interface (realization): anything that can find the teams suitable for an incident.
public interface ITeamMatcher {

    // Returns the suitable teams, best match first. The list is empty when no team fits.
    List<RescueTeam> findSuitableTeams(RescueIncident incident, List<RescueTeam> teams);
}
