package rescue;

import java.util.Collections;
import java.util.List;

// Interface (realization): loading and saving data. Today the data lives in CSV files (FileManager);
public interface IDataStorage {

    List<RescueTeam> loadTeams() throws RescueException;

    List<RescueIncident> loadIncidents() throws RescueException;
    void saveIncident(RescueIncident incident) throws RescueException;
    void saveTeams(List<RescueTeam> teams) throws RescueException;
    void saveReport(String reportText) throws RescueException;
    default List<String> getWarnings() {
        return Collections.emptyList();
    }
}
