package rescue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

// Realization: FileManager implements IDataStorage using CSV text files.
// Every method is synchronized, so two threads never write the same file at the same time.
public class FileManager implements IDataStorage {
    private static final Logger LOG = Logger.getLogger(FileManager.class.getName());

    private static final List<String> INCIDENT_HEADER = Arrays.asList(
            "incidentId", "animalType", "species", "condition", "numberOfAnimals", "immediateDanger",
            "location", "environmentalRisk", "requiredEquipment", "reporterName", "reporterContact",
            "reporterEmail", "reportedAt", "priorityScore", "priorityLevel", "status",
            "assignedTeamId");
    private static final List<String> LEGACY_INCIDENT_HEADER = legacyIncidentHeader();
    private static final List<String> TEAM_HEADER = Arrays.asList(
            "teamId", "members", "animalCategories", "rescueSkills", "equipment", "status",
            "maxSimultaneousIncidents", "activeIncidents");

    private static List<String> legacyIncidentHeader() {
        List<String> header = new ArrayList<>(INCIDENT_HEADER);
        header.add(12, "reporterType");
        return header;
    }

    private final String incidentsFile;
    private final String teamsFile;
    private final String reportFile;
    private final Map<String, RescueTeam> teamCache = new HashMap<>();   // lets loaded incidents find their team
    private final List<String> warnings = new ArrayList<>();

    public FileManager(String incidentsFile, String teamsFile, String reportFile) {
        this.incidentsFile = incidentsFile;
        this.teamsFile = teamsFile;
        this.reportFile = reportFile;
    }

    // ------------------------------------------------------------------ loading

    @Override
    public synchronized List<RescueTeam> loadTeams() throws RescueException {
        warnings.clear();
        teamCache.clear();
        List<RescueTeam> result = new ArrayList<>();
        List<String> lines = readLines(Paths.get(teamsFile));
        if (lines.isEmpty()) {
            return result;
        }
        checkHeader(lines.get(0), TEAM_HEADER, teamsFile);
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).trim().isEmpty()) {
                continue;
            }
            try {
                RescueTeam team = parseTeam(parseLine(lines.get(i)));
                if (teamCache.containsKey(team.getTeamId())) {
                    throw new RescueException("Duplicate team ID " + team.getTeamId(), RescueException.INVALID_TEAM);
                }
                teamCache.put(team.getTeamId(), team);
                result.add(team);
            } catch (RescueException | IllegalArgumentException e) {   // NumberFormatException is an IllegalArgumentException
                skip(teamsFile, i + 1, e);
            }
        }
        LOG.info("Loaded " + result.size() + " team(s) from " + teamsFile);
        return result;
    }

    @Override
    public synchronized List<RescueIncident> loadIncidents() throws RescueException {
        List<RescueIncident> result = new ArrayList<>();
        List<String> lines = readLines(Paths.get(incidentsFile));
        if (lines.isEmpty()) {
            return result;
        }
        if (parseLine(lines.get(0)).equals(LEGACY_INCIDENT_HEADER)) {
            lines = upgradeLegacyIncidents(Paths.get(incidentsFile), lines);
        }
        checkHeader(lines.get(0), INCIDENT_HEADER, incidentsFile);
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).trim().isEmpty()) {
                continue;
            }
            try {
                result.add(parseIncident(parseLine(lines.get(i))));
            } catch (RescueException | IllegalArgumentException | DateTimeParseException e) {
                skip(incidentsFile, i + 1, e);
            }
        }
        LOG.info("Loaded " + result.size() + " incident(s) from " + incidentsFile);
        return result;
    }

    private List<String> upgradeLegacyIncidents(Path path, List<String> lines) throws RescueException {
        List<String> upgraded = new ArrayList<>();
        upgraded.add(join(INCIDENT_HEADER));
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).trim().isEmpty()) {
                continue;
            }
            List<String> fields = parseLine(lines.get(i));
            if (fields.size() == LEGACY_INCIDENT_HEADER.size()) {
                fields.remove(12);
                upgraded.add(join(fields));
            } else {
                upgraded.add(lines.get(i));
            }
        }
        writeLines(path, upgraded);
        LOG.info("Converted " + incidentsFile + " to the current format");
        return upgraded;
    }

    @Override
    public synchronized void saveIncident(RescueIncident incident) throws RescueException {
        Path path = Paths.get(incidentsFile);
        Map<String, String> rows = new LinkedHashMap<>();
        for (String line : readLines(path)) {
            if (line.trim().isEmpty() || line.startsWith(INCIDENT_HEADER.get(0) + ",")) {
                continue;
            }
            List<String> fields = parseLine(line);
            if (!fields.isEmpty()) {
                rows.put(fields.get(0), line);
            }
        }
        rows.put(incident.getIncidentId(), toCsvRow(incident));
        List<String> out = new ArrayList<>();
        out.add(join(INCIDENT_HEADER));
        out.addAll(rows.values());
        writeLines(path, out);
        LOG.info("Saved incident " + incident.getIncidentId());
    }

    @Override
    public synchronized void saveTeams(List<RescueTeam> teams) throws RescueException {
        List<String> out = new ArrayList<>();
        out.add(join(TEAM_HEADER));
        for (RescueTeam team : teams) {
            List<String> members = new ArrayList<>();
            for (TeamMember member : team.getMembers()) {
                members.add(member.getMemberId() + ":" + member.getName());
            }
            List<String> categories = new ArrayList<>();
            for (AnimalType type : team.getAnimalCategories()) {
                categories.add(type.name());
            }
            List<String> items = new ArrayList<>();
            for (Equipment item : team.getEquipment()) {
                items.add(item.getName());
            }
            out.add(join(Arrays.asList(team.getTeamId(), String.join(";", members), String.join(";", categories),
                    String.join(";", team.getRescueSkills()), String.join(";", items), team.getStatus().name(),
                    String.valueOf(team.getMaxSimultaneousIncidents()), String.valueOf(team.getActiveIncidents()))));
        }
        writeLines(Paths.get(teamsFile), out);
        LOG.info("Saved " + teams.size() + " team(s)");
    }

    @Override
    public synchronized void saveReport(String reportText) throws RescueException {
        writeLines(Paths.get(reportFile), Arrays.asList(reportText.split("\n")));
        LOG.info("Saved report to " + reportFile);
    }

    @Override
    public synchronized List<String> getWarnings() {
        return new ArrayList<>(warnings);
    }


    private RescueTeam parseTeam(List<String> f) throws RescueException {
        requireColumns(f, TEAM_HEADER.size());
        List<AnimalType> categories = new ArrayList<>();
        for (String category : splitList(f.get(2))) {
            categories.add(AnimalType.fromString(category));
        }
        RescueTeam team = new RescueTeam(f.get(0), categories, splitList(f.get(3)), Integer.parseInt(f.get(6).trim()));
        for (String item : splitList(f.get(1))) {                        // "M001:Nimal Perera"
            String[] parts = item.split(":", 2);
            String memberId = parts[0].trim();
            String name = (parts.length > 1) ? parts[1].trim() : memberId;
            team.addMember(name, "", "", memberId, new ArrayList<>());
        }
        int n = 1;
        for (String name : splitList(f.get(4))) {
            team.addEquipment(new Equipment("EQ-" + team.getTeamId() + "-" + n++, name, true));
        }
        team.validateProfile();
        team.restoreState(TeamStatus.valueOf(f.get(5).trim().toUpperCase()), Integer.parseInt(f.get(7).trim()));
        return team;
    }

    private RescueIncident parseIncident(List<String> f) throws RescueException {
        requireColumns(f, INCIDENT_HEADER.size());
        Reporter reporter = new Reporter(f.get(9), f.get(10), f.get(11));
        RescueIncident incident = new RescueIncident(f.get(0), AnimalType.fromString(f.get(1)), f.get(2),
                AnimalCondition.fromString(f.get(3)), f.get(6), Integer.parseInt(f.get(7).trim()),
                Integer.parseInt(f.get(4).trim()), parseBoolean(f.get(5)), splitList(f.get(8)), reporter,
                LocalDateTime.parse(f.get(12).trim()), Integer.parseInt(f.get(13).trim()),
                PriorityLevel.valueOf(f.get(14).trim().toUpperCase()),
                IncidentStatus.valueOf(f.get(15).trim().toUpperCase()));
        incident.validateDetails();
        String teamId = f.get(16).trim();
        if (!teamId.isEmpty()) {
            RescueTeam team = teamCache.get(teamId);
            if (team == null) {
                throw new RescueException("Unknown assigned team ID " + teamId, RescueException.INVALID_TEAM);
            }
            incident.assignTeam(team);
        }
        return incident;
    }

    private String toCsvRow(RescueIncident i) {
        Reporter r = i.getReporter();
        RescueTeam team = i.getAssignedTeam();
        return join(Arrays.asList(i.getIncidentId(), i.getAnimal().getAnimalType().name(), i.getAnimal().getSpecies(),
                i.getAnimal().getCondition().name(), String.valueOf(i.getNumberOfAnimals()),
                String.valueOf(i.isImmediateDanger()), i.getLocation(), String.valueOf(i.getEnvironmentalRisk()),
                String.join(";", i.getRequiredEquipment()), r.getName(), r.getContactNumber(), r.getEmail(),
                i.getReportedAt().toString(), String.valueOf(i.getPriorityScore()),
                i.getPriorityLevel().name(), i.getStatus().name(), team == null ? "" : team.getTeamId()));
    }

    private boolean parseBoolean(String text) {
        String t = text.trim().toLowerCase();
        if (t.equals("true") || t.equals("yes")) return true;
        if (t.equals("false") || t.equals("no")) return false;
        throw new IllegalArgumentException("Yes/no value expected but found '" + text + "'");
    }

    private List<String> splitList(String text) {
        List<String> out = new ArrayList<>();
        for (String part : text.split(";")) {
            if (!part.trim().isEmpty()) {
                out.add(part.trim());
            }
        }
        return out;
    }

    private void requireColumns(List<String> fields, int expected) throws RescueException {
        if (fields.size() != expected) {
            throw new RescueException("Expected " + expected + " columns but found " + fields.size() + ".",
                    RescueException.INVALID_CSV);
        }
    }

    private void checkHeader(String line, List<String> expected, String file) throws RescueException {
        if (!parseLine(line).equals(expected)) {
            throw new RescueException("Unexpected header in " + file + ". Expected: " + join(expected),
                    RescueException.INVALID_CSV);
        }
    }

    private void skip(String file, int lineNumber, Exception e) {
        String message = file + " line " + lineNumber + " skipped: " + e.getMessage();
        warnings.add(message);
        LOG.warning(message);
    }

    static List<String> parseLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else if (c == '"') {
                    inQuotes = false;
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields;
    }

    static String join(List<String> fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) sb.append(',');
            String field = (fields.get(i) == null) ? "" : fields.get(i);
            if (field.contains(",") || field.contains("\"") || field.contains("\n")) {
                field = "\"" + field.replace("\"", "\"\"") + "\"";
            }
            sb.append(field);
        }
        return sb.toString();
    }

    private List<String> readLines(Path path) throws RescueException {
        if (!Files.exists(path)) {
            return new ArrayList<>();
        }
        try {
            return Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RescueException("Cannot read file " + path + ": " + e.getMessage(), RescueException.FILE_ERROR, e);
        }
    }

    private void writeLines(Path path, List<String> lines) throws RescueException {
        try {
            Path parent = path.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path temp = Files.createTempFile(parent, "rescue", ".tmp");
            Files.write(temp, lines, StandardCharsets.UTF_8);
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new RescueException("Cannot write file " + path + ": " + e.getMessage(), RescueException.FILE_ERROR, e);
        }
    }
}