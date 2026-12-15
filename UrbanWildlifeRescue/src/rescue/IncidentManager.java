package rescue;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

// The central controller: every use case goes through this class.
// Aggregation: it keeps teams that are created outside and passed in (registerTeam).
// Association: it uses a priority evaluator, a team matcher and a data storage - only their interface types.
public class IncidentManager {
    private static final Logger LOG = Logger.getLogger(IncidentManager.class.getName());

    private final Map<String, RescueIncident> incidents = new ConcurrentHashMap<>();
    private final List<RescueTeam> teams = new CopyOnWriteArrayList<>();
    private final IPriorityEvaluator evaluator;
    private final ITeamMatcher matcher;
    private final IDataStorage storage;
    private final AtomicInteger idCounter = new AtomicInteger(0);     // thread-safe unique numbers
    private final List<String> warnings = new CopyOnWriteArrayList<>();

    public IncidentManager(IPriorityEvaluator evaluator, ITeamMatcher matcher, IDataStorage storage) {
        this.evaluator = evaluator;
        this.matcher = matcher;
        this.storage = storage;
    }

    // ------------------------------------------------------------------ start-up

    // Loads teams first (incidents are linked to their teams), then incidents, and continues the ID numbering
    public void loadData() throws RescueException {
        warnings.clear();
        teams.addAll(storage.loadTeams());
        int highest = 0;
        for (RescueIncident incident : storage.loadIncidents()) {
            if (incidents.putIfAbsent(incident.getIncidentId(), incident) != null) {
                warnings.add("Duplicate incident ID skipped: " + incident.getIncidentId());
                continue;
            }
            highest = Math.max(highest, numberIn(incident.getIncidentId()));
        }
        idCounter.set(highest);
        warnings.addAll(storage.getWarnings());
    }

    private int numberIn(String id) {
        try {
            return Integer.parseInt(id.replaceAll("\\D", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }


    public String generateUniqueIncidentId() {
        String id;
        do {
            id = String.format("INC-%04d", idCounter.incrementAndGet());
        } while (incidents.containsKey(id));
        return id;
    }

    public RescueIncident reportIncident(Map<String, String> details) throws RescueException {
        AnimalType type = parseAnimalType(details.get("animalType"));
        AnimalCondition condition = parseCondition(details.get("condition"));
        String name = details.get("reporterName");
        String contact = details.get("reporterContact");
        if (name == null || name.trim().isEmpty() || contact == null || contact.trim().isEmpty()) {
            throw new RescueException("Reporter name and contact number are required.", RescueException.MISSING_CONTACT);
        }
        int count = parseInt(details.get("numberOfAnimals"), "number of animals");
        int risk = parseInt(details.getOrDefault("environmentalRisk", "1"), "environmental risk");
        boolean danger = parseYesNo(details.get("immediateDanger"));
        List<String> equipment = new ArrayList<>();
        String requirements = details.get("specialRequirements");
        if (requirements != null) {
            for (String item : requirements.split("[;,]")) {
                if (!item.trim().isEmpty()) {
                    equipment.add(item.trim());
                }
            }
        }
        String id = details.get("incidentId");
        if (id == null || id.trim().isEmpty()) {
            id = generateUniqueIncidentId();
        } else if (incidents.containsKey(id.trim())) {
            throw new RescueException("Incident ID " + id.trim() + " already exists.", RescueException.DUPLICATE_ID);
        }

        Reporter reporter = new Reporter(name, contact, details.get("reporterEmail"));
        RescueIncident incident = new RescueIncident(id, type, details.get("species"), condition,
                details.get("location"), risk, count, danger, equipment, reporter);
        incident.validateDetails();                                  // throws a specific RescueException if invalid
        assessPriority(incident);
        if (incidents.putIfAbsent(incident.getIncidentId(), incident) != null) {
            throw new RescueException("Incident ID " + incident.getIncidentId() + " already exists.",
                    RescueException.DUPLICATE_ID);
        }
        try {
            storage.saveIncident(incident);
        } catch (RescueException e) {
            incidents.remove(incident.getIncidentId());
            throw e;
        }
        LOG.info("Reported incident " + incident.getIncidentId() + " priority " + incident.getPriorityLevel());
        return incident;
    }

    // IllegalArgumentException (unchecked, from the enum) is turned into the checked RescueException
    private AnimalType parseAnimalType(String text) throws RescueException {
        try {
            return AnimalType.fromString(text);
        } catch (IllegalArgumentException e) {
            throw new RescueException(e.getMessage(), RescueException.INVALID_ANIMAL_TYPE, e);
        }
    }

    private AnimalCondition parseCondition(String text) throws RescueException {
        try {
            return AnimalCondition.fromString(text);
        } catch (IllegalArgumentException e) {
            throw new RescueException(e.getMessage(), RescueException.INVALID_CONDITION, e);
        }
    }

    private int parseInt(String text, String label) throws RescueException {
        try {
            return Integer.parseInt(text == null ? "" : text.trim());
        } catch (NumberFormatException e) {
            throw new RescueException("The " + label + " must be a whole number.", RescueException.INVALID_INPUT, e);
        }
    }

    private boolean parseYesNo(String text) throws RescueException {
        String t = (text == null) ? "" : text.trim().toLowerCase();
        if (t.equals("yes") || t.equals("y") || t.equals("true")) return true;
        if (t.equals("no") || t.equals("n") || t.equals("false")) return false;
        throw new RescueException("Immediate danger must be Yes or No.", RescueException.INVALID_INPUT);
    }

    public RescueIncident viewIncident(String id) throws RescueException {
        RescueIncident incident = (id == null) ? null : incidents.get(id.trim().toUpperCase());
        if (incident == null) {
            throw new RescueException("No incident found with ID '" + id + "'.", RescueException.INCIDENT_NOT_FOUND);
        }
        return incident;
    }

    public List<RescueIncident> getAllIncidents() {
        List<RescueIncident> list = new ArrayList<>(incidents.values());
        list.sort(Comparator.comparingInt((RescueIncident i) -> i.getPriorityLevel().ordinal())
                .thenComparing(RescueIncident::getReportedAt));
        return list;
    }

    public List<RescueTeam> getTeams() {
        return new ArrayList<>(teams);
    }

    public List<String> getWarnings() {
        return new ArrayList<>(warnings);
    }

    public RescueTeam findTeam(String teamId) throws RescueException {
        if (teamId != null) {
            for (RescueTeam team : teams) {
                if (team.getTeamId().equalsIgnoreCase(teamId.trim())) {
                    return team;
                }
            }
        }
        throw new RescueException("No rescue team found with ID '" + teamId + "'.", RescueException.INVALID_TEAM);
    }

    public List<RescueIncident> getIncidentsForTeam(String teamId) {
        List<RescueIncident> mine = new ArrayList<>();
        for (RescueIncident incident : getAllIncidents()) {
            RescueTeam team = incident.getAssignedTeam();
            if (team != null && team.getTeamId().equalsIgnoreCase(teamId)) {
                mine.add(incident);
            }
        }
        return mine;
    }

    public void assessPriority(RescueIncident incident) throws RescueException {
        int score = evaluator.calculateScore(incident);
        PriorityLevel level = evaluator.classify(score);
        incident.setPriority(score, level);
        if (incidents.get(incident.getIncidentId()) == incident) {
            storage.saveIncident(incident);
        }
    }


    public void registerTeam(RescueTeam team) throws RescueException {
        if (team == null) {
            throw new RescueException("Team information is missing.", RescueException.INVALID_TEAM);
        }
        team.validateProfile();                                      // throws INVALID_TEAM with the exact reason
        synchronized (teams) {
            for (RescueTeam existing : teams) {
                if (existing.getTeamId().equalsIgnoreCase(team.getTeamId())) {
                    throw new RescueException("Team ID " + team.getTeamId() + " already exists.", RescueException.INVALID_TEAM);
                }
            }
            teams.add(team);
            storage.saveTeams(new ArrayList<>(teams));
        }
        LOG.info("Registered team " + team.getTeamId());
    }

    public List<RescueTeam> previewSuitableTeams(RescueIncident incident) {
        return matcher.findSuitableTeams(incident, new ArrayList<>(teams));
    }

    public List<RescueTeam> searchAvailableTeams(RescueIncident incident) throws RescueException {
        if (!incident.isPending()) {
            throw new RescueException("Incident " + incident.getIncidentId() + " is already " + incident.getStatus()
                    + ", so no team search is needed.", RescueException.INVALID_STATUS_CHANGE);
        }
        List<RescueTeam> suitable = matcher.findSuitableTeams(incident, new ArrayList<>(teams));
        boolean becamePending = false;
        synchronized (incident) {
            if (suitable.isEmpty() && incident.getStatus() == IncidentStatus.REPORTED) {
                incident.updateStatus(IncidentStatus.PENDING_ASSIGNMENT);
                becamePending = true;
            }
        }
        if (becamePending) {
            storage.saveIncident(incident);          // saved outside the lock to avoid a deadlock with the file manager
            LOG.info("Incident " + incident.getIncidentId() + " is pending assignment");
        }
        return suitable;
    }

    public synchronized void assignTeam(RescueIncident incident, RescueTeam team) throws RescueException {
        if (!incident.isPending()) {
            throw new RescueException("Incident " + incident.getIncidentId() + " is already " + incident.getStatus() + ".",
                    RescueException.INVALID_STATUS_CHANGE);
        }
        if (!team.isAvailable()) {
            throw new RescueException("Team " + team.getTeamId() + " is not available.", RescueException.TEAM_UNAVAILABLE);
        }
        if (!team.canHandle(incident.getAnimal().getAnimalType())) {
            throw new RescueException("Team " + team.getTeamId() + " cannot handle "
                    + incident.getAnimal().getAnimalType() + " incidents.", RescueException.INVALID_TEAM);
        }
        if (!team.hasEquipment(incident.getRequiredEquipment())) {
            throw new RescueException("Team " + team.getTeamId() + " does not have the required equipment: "
                    + incident.getRequiredEquipment(), RescueException.MISSING_EQUIPMENT);
        }
        IncidentStatus oldStatus = incident.getStatus();
        team.takeIncident();
        incident.assignTeam(team);
        incident.updateStatus(IncidentStatus.ASSIGNED);
        try {
            storage.saveIncident(incident);
            storage.saveTeams(new ArrayList<>(teams));
        } catch (RescueException e) {
            team.releaseIncident();
            incident.assignTeam(null);
            incident.updateStatus(oldStatus);
            throw e;
        }
        LOG.info("Assigned team " + team.getTeamId() + " to " + incident.getIncidentId());
    }


    public synchronized void updateStatus(String id, IncidentStatus newStatus) throws RescueException {
        RescueIncident incident = viewIncident(id);
        IncidentStatus current = incident.getStatus();
        boolean allowed = (current == IncidentStatus.ASSIGNED
                && (newStatus == IncidentStatus.IN_PROGRESS || newStatus == IncidentStatus.COMPLETED))
                || (current == IncidentStatus.IN_PROGRESS && newStatus == IncidentStatus.COMPLETED);
        if (!allowed) {
            throw new RescueException("Cannot change the status from " + current + " to " + newStatus + ".",
                    RescueException.INVALID_STATUS_CHANGE);
        }
        incident.updateStatus(newStatus);
        RescueTeam released = null;
        try {
            if (newStatus == IncidentStatus.COMPLETED && incident.getAssignedTeam() != null) {
                released = incident.getAssignedTeam();
                released.releaseIncident();
                storage.saveTeams(new ArrayList<>(teams));
            }
            storage.saveIncident(incident);
        } catch (RescueException e) {                                // saving failed: keep the old status
            incident.updateStatus(current);
            if (released != null) {
                try { released.takeIncident(); } catch (RescueException ignored) { }
            }
            throw e;
        }
        LOG.info("Incident " + incident.getIncidentId() + " status " + current + " -> " + newStatus);
    }

    public static List<IncidentStatus> selectableStatuses() {
        return List.of(IncidentStatus.IN_PROGRESS, IncidentStatus.COMPLETED);
    }

    public String generateReport() throws RescueException {
        List<RescueIncident> completed = new ArrayList<>();
        List<RescueIncident> pending = new ArrayList<>();
        for (RescueIncident incident : getAllIncidents()) {
            if (incident.getStatus() == IncidentStatus.COMPLETED) {
                completed.add(incident);
            } else {
                pending.add(incident);
            }
        }
        if (completed.isEmpty() && pending.isEmpty()) {
            throw new RescueException("There are no incidents to report.", RescueException.NO_INCIDENTS);
        }
        StringBuilder sb = new StringBuilder();
        sb.append("URBAN WILDLIFE RESCUE - INCIDENT REPORT\n");
        sb.append("Generated: ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append("\n");
        sb.append("Total incidents: ").append(completed.size() + pending.size())
                .append(" (completed: ").append(completed.size()).append(", pending: ").append(pending.size()).append(")\n");
        sb.append("Incidents by priority:");
        for (PriorityLevel level : PriorityLevel.values()) {
            int count = 0;
            for (RescueIncident incident : completed) {
                if (incident.getPriorityLevel() == level) count++;
            }
            for (RescueIncident incident : pending) {
                if (incident.getPriorityLevel() == level) count++;
            }
            sb.append(" ").append(level).append(": ").append(count);
        }
        sb.append("\n\n");
        sb.append("COMPLETED INCIDENTS\n");
        appendSection(sb, completed);
        sb.append("\nPENDING INCIDENTS (most urgent first)\n");
        appendSection(sb, pending);
        return sb.toString();
    }

    public void saveReport(String reportText) throws RescueException {
        if (reportText == null || reportText.trim().isEmpty()) {
            throw new RescueException("There is no report to save.", RescueException.INVALID_INPUT);
        }
        storage.saveReport(reportText);
        LOG.info("Rescue report saved");
    }

    private void appendSection(StringBuilder sb, List<RescueIncident> list) {
        if (list.isEmpty()) {
            sb.append("  None\n");
        }
        for (RescueIncident incident : list) {
            RescueTeam team = incident.getAssignedTeam();
            sb.append("  ").append(incident).append(" | team: ").append(team == null ? "-" : team.getTeamId()).append("\n");
        }
    }
}