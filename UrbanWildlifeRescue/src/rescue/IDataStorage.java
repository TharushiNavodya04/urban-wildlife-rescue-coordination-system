package rescue;

import java.util.Collections;
import java.util.List;

// Interface (realization): loading and saving data. Today the data lives in CSV files (FileManager);
// a database class could replace it later without changing IncidentManager.
public interface IDataStorage {

    List<RescueTeam> loadTeams() throws RescueException;

    // Call loadTeams() first: an incident that already has a team is linked to it while loading
    List<RescueIncident> loadIncidents() throws RescueException;

    // Inserts the incident, or updates it if an incident with the same ID is already saved
    void saveIncident(RescueIncident incident) throws RescueException;

    // Saves all teams (status and workload included)
    void saveTeams(List<RescueTeam> teams) throws RescueException;

    void saveReport(String reportText) throws RescueException;

    // Messages about rows that were skipped while loading (default: none)
    default List<String> getWarnings() {
        return Collections.emptyList();
    }
}
