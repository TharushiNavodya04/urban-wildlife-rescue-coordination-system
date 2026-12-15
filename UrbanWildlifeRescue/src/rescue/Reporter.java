package rescue;

import java.util.HashMap;
import java.util.Map;

// Generalization: a Reporter is a kind of Person (any member of the public or organisation staff who reports an incident).
public class Reporter extends Person {

    public Reporter(String name, String contactNumber, String email) {
        super(name, contactNumber, email);
    }

    // Dependency: the reporter submits the report through the IncidentManager.
    public RescueIncident reportIncident(IncidentManager manager, Map<String, String> details)
            throws RescueException {
        Map<String, String> data = new HashMap<>(details);
        data.put("reporterName", getName());
        data.put("reporterContact", getContactNumber());
        data.put("reporterEmail", getEmail());
        return manager.reportIncident(data);
    }

    @Override
    public String getRole() {
        return "Reporter";
    }
}