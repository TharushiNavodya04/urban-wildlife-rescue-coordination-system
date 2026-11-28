package rescue;

import java.util.HashMap;
import java.util.Map;

// Generalization: a Reporter is a kind of Person (a member of the public or an organisation staff member).
public class Reporter extends Person {
    private final String reporterType;      // "Public" or "Staff"

    public Reporter(String name, String contactNumber, String email, String reporterType) {
        super(name, contactNumber, email);
        this.reporterType = (reporterType == null || reporterType.trim().isEmpty()) ? "Public" : reporterType.trim();
    }

    // Dependency: the reporter submits the report through the IncidentManager.
    // The reporter's own contact details are added to the incident details automatically.
    // Throws the checked RescueException (for example MISSING_LOCATION) - the caller must handle it.
    public RescueIncident reportIncident(IncidentManager manager, Map<String, String> details)
            throws RescueException {
        Map<String, String> data = new HashMap<>(details);     // copy: do not change the caller's map
        data.put("reporterName", getName());
        data.put("reporterContact", getContactNumber());
        data.put("reporterEmail", getEmail());
        data.put("reporterType", reporterType);
        return manager.reportIncident(data);
    }

    public String getReporterType() { return reporterType; }

    // Polymorphism: overrides the abstract method of Person
    @Override
    public String getRole() {
        return "Reporter (" + reporterType + ")";
    }
}
