package rescue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Test class for the Urban Wildlife Rescue Coordination System.
 * No libraries needed: right-click this file in IntelliJ and choose "Run 'RescueTests.main()'".
 * Keep it in the package "rescue" (same folder as the other classes) so it can reach package-private classes.
 * Every test prints PASS or FAIL with the actual result; a summary per use case is printed at the end.
 * All data files are written to a temporary folder, so your real CSV files are never touched.
 */
public class RescueTests {
    interface Action { void run() throws Exception; }

    private static Path dir;
    private static int counter = 0;
    private static String section = "";
    private static final Map<String, int[]> summary = new LinkedHashMap<>();   // section -> {passed, failed}
    private static final List<String> failures = new ArrayList<>();
    private static final List<String[]> keyRows = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Logger.getLogger("").setLevel(Level.OFF);                // keep the console clean
        dir = Files.createTempDirectory("rescue-tests");

        uc01ReportIncident();
        uc02AssessIncidentPriority();
        uc03RegisterRescueTeam();
        uc04ViewIncident();
        uc05SearchAvailableTeams();
        uc06AssignRescueTeam();
        uc07UpdateIncidentStatus();
        uc08GenerateRescueReport();
        uc09SaveGeneratedReport();
        fileIntegrity();
        objectOrientedBehaviour();
        concurrency();
        scenarioEndToEnd();

        printSummary();
    }

    // =====================================================================================================
    // UC-01  Report Incident
    // =====================================================================================================
    static void uc01ReportIncident() throws Exception {
        begin("UC-01 Report Incident");
        IncidentManager m = newManager();
        Reporter rep = new Reporter("Nimal Perera", "0771234567", "nimal@mail.com");

        RescueIncident first = null;
        try {
            first = rep.reportIncident(m, details("BIRD", "INJURED", "Galle Road, Colombo", "3", "1", "yes", "ladder"));
            check("UC01-01", "Valid report is accepted: ID, status REPORTED, priority assessed",
                    first.getIncidentId().equals("INC-0001") && first.getStatus() == IncidentStatus.REPORTED && first.getPriorityScore() > 0,
                    first.getIncidentId() + ", " + first.getStatus() + ", score " + first.getPriorityScore());
        } catch (Exception e) { check("UC01-01", "Valid report is accepted", false, e.toString()); }

        RescueIncident second = rep.reportIncident(m, details("MAMMAL", "TRAPPED", "Kandy", "1", "2", "no", ""));
        check("UC01-02", "Second report gets the next unique ID", second.getIncidentId().equals("INC-0002"), second.getIncidentId());

        RescueIncident multi = rep.reportIncident(m, details("BIRD", "INJURED", "Matara", "1", "2", "no", "ladder; rescue net"));
        check("UC01-03", "Special requirements separated by ; become separate items", multi.getRequiredEquipment().size() == 2,
                multi.getRequiredEquipment().toString());

        expectError("UC01-04", "Missing location is rejected", () -> m.reportIncident(withReporter(details("BIRD", "INJURED", "", "3", "1", "yes", ""))), RescueException.MISSING_LOCATION);
        expectError("UC01-05", "Invalid animal type is rejected", () -> m.reportIncident(withReporter(details("DRAGON", "INJURED", "Kandy", "1", "1", "no", ""))), RescueException.INVALID_ANIMAL_TYPE);
        expectError("UC01-06", "Invalid animal condition is rejected", () -> m.reportIncident(withReporter(details("BIRD", "HURT", "Kandy", "1", "1", "no", ""))), RescueException.INVALID_CONDITION);
        expectError("UC01-07", "Non-numeric number of animals is rejected", () -> m.reportIncident(withReporter(details("BIRD", "INJURED", "Kandy", "abc", "1", "no", ""))), RescueException.INVALID_INPUT);
        expectError("UC01-08", "Zero animals is rejected", () -> m.reportIncident(withReporter(details("BIRD", "INJURED", "Kandy", "0", "1", "no", ""))), RescueException.INVALID_INPUT);
        expectError("UC01-09", "Environmental risk 9 (allowed 1 to 5) is rejected", () -> m.reportIncident(withReporter(details("BIRD", "INJURED", "Kandy", "1", "9", "no", ""))), RescueException.INVALID_INPUT);
        expectError("UC01-10", "Immediate danger other than Yes/No is rejected", () -> m.reportIncident(withReporter(details("BIRD", "INJURED", "Kandy", "1", "1", "maybe", ""))), RescueException.INVALID_INPUT);

        Map<String, String> noContact = details("BIRD", "INJURED", "Kandy", "1", "1", "no", "");
        noContact.put("reporterName", "Kamal");
        expectError("UC01-11", "Missing reporter contact number is rejected", () -> m.reportIncident(noContact), RescueException.MISSING_CONTACT);

        Map<String, String> dup = withReporter(details("BIRD", "INJURED", "Kandy", "1", "1", "no", ""));
        dup.put("incidentId", "INC-0001");
        expectError("UC01-12", "Duplicate incident ID is rejected", () -> m.reportIncident(dup), RescueException.DUPLICATE_ID);

        IncidentManager reloaded = reload();
        check("UC01-13", "A reported incident is saved to the CSV file and can be loaded again",
                reloaded.getAllIncidents().size() == 3 && viewsOk(reloaded, "INC-0001"), reloaded.getAllIncidents().size() + " incidents loaded");

        int before = m.getAllIncidents().size();
        try { m.reportIncident(withReporter(details("BIRD", "INJURED", "", "1", "1", "no", ""))); } catch (RescueException ignored) { }
        check("UC01-14", "A rejected report is not stored", m.getAllIncidents().size() == before, "still " + m.getAllIncidents().size() + " incidents");
    }

    // =====================================================================================================
    // UC-02  Assess Incident Priority
    // =====================================================================================================
    static void uc02AssessIncidentPriority() throws Exception {
        begin("UC-02 Assess Incident Priority");
        PriorityCalculator pc = new PriorityCalculator();
        Reporter r = new Reporter("A", "1", "");

        RescueIncident high = new RescueIncident("X1", AnimalType.BIRD, "owl", AnimalCondition.INJURED, "Colombo", 5, 5, true, List.of(), r);
        int s = pc.calculateScore(high);
        check("UC02-01", "Score = injured 30 + danger 30 + 5 animals x 2 + risk 5 x 4 = 90", s == 90, "score " + s);

        RescueIncident many = new RescueIncident("X2", AnimalType.BIRD, "owl", AnimalCondition.DISPLACED, "Colombo", 1, 20, false, List.of(), r);
        int s2 = pc.calculateScore(many);
        check("UC02-02", "Only 10 animals are counted: 10 + 20 + 4 = 34", s2 == 34, "score " + s2);

        boolean order = score(pc, AnimalCondition.INJURED) > score(pc, AnimalCondition.TRAPPED)
                && score(pc, AnimalCondition.TRAPPED) > score(pc, AnimalCondition.ABANDONED)
                && score(pc, AnimalCondition.ABANDONED) > score(pc, AnimalCondition.DISPLACED);
        check("UC02-03", "Condition weights: injured > trapped > abandoned > displaced", order, "weights ordered=" + order);

        boolean ok = pc.classify(80) == PriorityLevel.CRITICAL && pc.classify(79) == PriorityLevel.HIGH
                && pc.classify(55) == PriorityLevel.HIGH && pc.classify(54) == PriorityLevel.MEDIUM
                && pc.classify(30) == PriorityLevel.MEDIUM && pc.classify(29) == PriorityLevel.LOW;
        check("UC02-04", "Boundary scores 80/79/55/54/30/29 give CRITICAL/HIGH/HIGH/MEDIUM/MEDIUM/LOW", ok, ok ? "all correct" : "wrong level");

        expectError("UC02-05", "Negative score is rejected", () -> pc.classify(-1), RescueException.INVALID_PRIORITY);
        expectError("UC02-06", "Null incident is rejected", () -> pc.calculateScore(null), RescueException.INVALID_PRIORITY);

        IncidentManager m = newManager();
        RescueIncident inc = new Reporter("B", "2", "").reportIncident(m, details("BIRD", "INJURED", "Colombo", "5", "5", "yes", ""));
        check("UC02-07", "assessPriority stores score and level in the incident (injured + danger + 5 animals + risk 5 = CRITICAL)",
                inc.getPriorityLevel() == PriorityLevel.CRITICAL && inc.getPriorityScore() == 90, inc.getPriorityLevel() + " " + inc.getPriorityScore());
    }

    // =====================================================================================================
    // UC-03  Register Rescue Team
    // =====================================================================================================
    static void uc03RegisterRescueTeam() throws Exception {
        begin("UC-03 Register Rescue Team");
        IncidentManager m = newManager();
        try {
            m.registerTeam(team("T1", 2, true));
            check("UC03-01", "Valid team is registered", m.getTeams().size() == 1, m.getTeams().size() + " team(s)");
        } catch (Exception e) { check("UC03-01", "Valid team is registered", false, e.toString()); }

        expectError("UC03-02", "Duplicate team ID is rejected (case-insensitive)", () -> m.registerTeam(team("t1", 2, true)), RescueException.INVALID_TEAM);
        RescueTeam noMembers = new RescueTeam("T2", List.of(AnimalType.BIRD), List.of("bird handling"), 2);
        expectError("UC03-03", "Team with no members is rejected", () -> m.registerTeam(noMembers), RescueException.INVALID_TEAM);
        RescueTeam noCategory = new RescueTeam("T3", List.of(), List.of("x"), 2);
        noCategory.addMember("M", "1", "", "M1", List.of());
        expectError("UC03-04", "Team with no animal category is rejected", () -> m.registerTeam(noCategory), RescueException.INVALID_TEAM);
        expectError("UC03-05", "Maximum simultaneous incidents of 0 is rejected", () -> m.registerTeam(team("T4", 0, true)), RescueException.INVALID_TEAM);
        expectError("UC03-06", "Null team is rejected", () -> m.registerTeam(null), RescueException.INVALID_TEAM);
        RescueTeam noId = new RescueTeam(" ", List.of(AnimalType.BIRD), List.of("x"), 1);
        noId.addMember("M", "1", "", "M1", List.of());
        expectError("UC03-07", "Empty team ID is rejected", () -> m.registerTeam(noId), RescueException.INVALID_TEAM);

        IncidentManager reloaded = reload();
        check("UC03-08", "A registered team is saved to the CSV file and loaded again with its data",
                reloaded.getTeams().size() == 1 && reloaded.getTeams().get(0).getTeamId().equals("T1")
                        && reloaded.getTeams().get(0).getMaxSimultaneousIncidents() == 2
                        && reloaded.getTeams().get(0).hasEquipment(List.of("ladder")), reloaded.getTeams().size() + " team(s), equipment kept");
        check("UC03-09", "Rejected teams are not stored", m.getTeams().size() == 1, m.getTeams().size() + " team(s)");
    }

    // =====================================================================================================
    // UC-04  View Incident
    // =====================================================================================================
    static void uc04ViewIncident() throws Exception {
        begin("UC-04 View Incident");
        IncidentManager m = newManager();
        check("UC04-01", "List is empty when there are no incidents", m.getAllIncidents().isEmpty(), "0 incidents");
        Reporter rep = new Reporter("Nimal", "077", "n@x.com");
        RescueIncident low = rep.reportIncident(m, details("BIRD", "DISPLACED", "Low Place", "1", "1", "no", ""));
        RescueIncident crit = rep.reportIncident(m, details("BIRD", "INJURED", "Critical Place", "5", "5", "yes", ""));
        RescueIncident mid = rep.reportIncident(m, details("MAMMAL", "TRAPPED", "Mid Place", "2", "3", "no", ""));

        List<RescueIncident> all = m.getAllIncidents();
        check("UC04-02", "Incident list is ordered Critical first",
                all.get(0) == crit && all.get(all.size() - 1) == low, all.get(0).getPriorityLevel() + " ... " + all.get(all.size() - 1).getPriorityLevel());
        check("UC04-03", "View by ID returns the incident", viewsOk(m, crit.getIncidentId()), crit.getIncidentId());
        check("UC04-04", "ID typed in lower case still finds the incident", viewsOk(m, crit.getIncidentId().toLowerCase()), crit.getIncidentId().toLowerCase());
        expectError("UC04-05", "Unknown incident ID is rejected", () -> m.viewIncident("NOPE"), RescueException.INCIDENT_NOT_FOUND);
        expectError("UC04-06", "Null incident ID is rejected", () -> m.viewIncident(null), RescueException.INCIDENT_NOT_FOUND);
        String text = crit.toDetailedString();
        check("UC04-07", "Details show location, reporter, priority, status and assigned team",
                text.contains("Critical Place") && text.contains("077") && text.contains("CRITICAL")
                        && text.contains("REPORTED") && text.contains("Assigned team       : None"), "all fields present");
        check("UC04-08", "A new incident is REPORTED and has no team", mid.getStatus() == IncidentStatus.REPORTED && mid.getAssignedTeam() == null,
                mid.getStatus() + ", team none");
    }

    // =====================================================================================================
    // UC-05  Search Available Teams
    // =====================================================================================================
    static void uc05SearchAvailableTeams() throws Exception {
        begin("UC-05 Search Available Teams");
        IncidentManager m = newManager();
        Reporter rep = new Reporter("Nimal", "077", "");
        RescueTeam good = team("T1", 2, true);
        RescueTeam noLadder = team("T2", 2, false);
        m.registerTeam(good);
        m.registerTeam(noLadder);

        RescueIncident inc = rep.reportIncident(m, details("BIRD", "INJURED", "Colombo", "2", "3", "no", "ladder"));
        List<RescueTeam> found = m.searchAvailableTeams(inc);
        check("UC05-01", "Only the team that has the required equipment is returned", found.size() == 1 && found.get(0) == good,
                found.size() + " found" + (found.isEmpty() ? "" : ": " + found.get(0).getTeamId()));

        RescueIncident rare = rep.reportIncident(m, details("REPTILE", "TRAPPED", "Matara", "1", "2", "no", ""));
        List<RescueTeam> none = m.searchAvailableTeams(rare);
        check("UC05-02", "No team handles reptiles: empty list", none.isEmpty(), none.size() + " teams");
        check("UC05-03", "...and the incident becomes PENDING_ASSIGNMENT", rare.getStatus() == IncidentStatus.PENDING_ASSIGNMENT, rare.getStatus().toString());

        IncidentManager m2 = newManager();
        RescueTeam noFirstAid = new RescueTeam("T5", List.of(AnimalType.BIRD), List.of("bird handling"), 2);
        noFirstAid.addMember("M", "1", "", "M1", List.of());
        m2.registerTeam(noFirstAid);
        RescueIncident injured = rep.reportIncident(m2, details("BIRD", "INJURED", "Colombo", "1", "1", "no", ""));
        check("UC05-04", "A team missing a required skill (first aid) is not returned", m2.searchAvailableTeams(injured).isEmpty(), "0 teams");

        IncidentManager m3 = newManager();
        RescueTeam small = team("T1", 1, true);
        m3.registerTeam(small);
        RescueIncident a = rep.reportIncident(m3, details("BIRD", "INJURED", "A", "1", "1", "no", "ladder"));
        m3.assignTeam(a, small);
        RescueIncident b = rep.reportIncident(m3, details("BIRD", "INJURED", "B", "1", "1", "no", "ladder"));
        check("UC05-05", "A team that is full (1/1) is not returned", m3.searchAvailableTeams(b).isEmpty(), "0 teams");

        IncidentManager m4 = newManager();
        RescueTeam busyTeam = team("T1", 2, true);
        RescueTeam roomyTeam = team("T2", 4, true);
        m4.registerTeam(busyTeam);
        m4.registerTeam(roomyTeam);
        RescueIncident c = rep.reportIncident(m4, details("BIRD", "INJURED", "C", "1", "1", "no", "ladder"));
        List<RescueTeam> ranked = m4.searchAvailableTeams(c);
        check("UC05-06", "Best match first: the team with more spare capacity ranks first", ranked.size() == 2 && ranked.get(0) == roomyTeam,
                ranked.size() == 2 ? ranked.get(0).getTeamId() + " then " + ranked.get(1).getTeamId() : ranked.size() + " found");

        m4.assignTeam(c, roomyTeam);
        expectError("UC05-07", "Searching for an incident that is already assigned is rejected", () -> m4.searchAvailableTeams(c), RescueException.INVALID_STATUS_CHANGE);
    }

    // =====================================================================================================
    // UC-06  Assign Rescue Team
    // =====================================================================================================
    static void uc06AssignRescueTeam() throws Exception {
        begin("UC-06 Assign Rescue Team");
        IncidentManager m = newManager();
        Reporter rep = new Reporter("Nimal", "077", "");
        RescueTeam good = team("T1", 2, true);
        RescueTeam noLadder = team("T2", 2, false);
        m.registerTeam(good);
        m.registerTeam(noLadder);

        RescueIncident inc = rep.reportIncident(m, details("BIRD", "INJURED", "Colombo", "2", "3", "no", "ladder"));
        m.assignTeam(inc, good);
        check("UC06-01", "Assigning a suitable team: ASSIGNED, team linked, workload 1",
                inc.getStatus() == IncidentStatus.ASSIGNED && inc.getAssignedTeam() == good && good.getActiveIncidents() == 1,
                inc.getStatus() + ", team " + inc.getAssignedTeam().getTeamId() + ", workload " + good.getActiveIncidents());
        check("UC06-02", "The team becomes ASSIGNED", good.getStatus() == TeamStatus.ASSIGNED, good.getStatus().toString());
        expectError("UC06-03", "An incident that is already assigned cannot be assigned again", () -> m.assignTeam(inc, good), RescueException.INVALID_STATUS_CHANGE);

        RescueIncident i2 = rep.reportIncident(m, details("BIRD", "INJURED", "Galle", "1", "1", "no", "ladder"));
        expectError("UC06-04", "Team without the required equipment is rejected", () -> m.assignTeam(i2, noLadder), RescueException.MISSING_EQUIPMENT);

        RescueTeam mammalOnly = new RescueTeam("T3", List.of(AnimalType.MAMMAL), List.of("mammal handling"), 2);
        mammalOnly.addMember("M", "1", "", "M3", List.of());
        m.registerTeam(mammalOnly);
        expectError("UC06-05", "Team that cannot handle the animal type is rejected", () -> m.assignTeam(i2, mammalOnly), RescueException.INVALID_TEAM);

        RescueTeam busy = team("T4", 1, true);
        m.registerTeam(busy);
        RescueIncident i3 = rep.reportIncident(m, details("BIRD", "INJURED", "Galle", "1", "1", "no", "ladder"));
        m.assignTeam(i3, busy);
        RescueIncident i4 = rep.reportIncident(m, details("BIRD", "INJURED", "Galle", "1", "1", "no", "ladder"));
        expectError("UC06-06", "Team at its limit (1 of 1) is rejected as unavailable", () -> m.assignTeam(i4, busy), RescueException.TEAM_UNAVAILABLE);
        check("UC06-07", "A rejected assignment leaves the incident unchanged", i4.getStatus() == IncidentStatus.REPORTED && i4.getAssignedTeam() == null,
                i4.getStatus() + ", no team");

        IncidentManager reloaded = reload();
        RescueIncident back = reloaded.viewIncident(inc.getIncidentId());
        check("UC06-08", "The assignment is saved: reloaded incident is ASSIGNED to T1 and T1 workload is restored",
                back.getStatus() == IncidentStatus.ASSIGNED && back.getAssignedTeam() != null && back.getAssignedTeam().getTeamId().equals("T1")
                        && back.getAssignedTeam().getActiveIncidents() == 1, back.getStatus() + ", team " + (back.getAssignedTeam() == null ? "none" : back.getAssignedTeam().getTeamId()));
    }

    // =====================================================================================================
    // UC-07  Update Incident Status
    // =====================================================================================================
    static void uc07UpdateIncidentStatus() throws Exception {
        begin("UC-07 Update Incident Status");
        IncidentManager m = newManager();
        Reporter rep = new Reporter("Nimal", "077", "");
        RescueTeam t = team("T1", 2, true);
        m.registerTeam(t);
        RescueIncident inc = rep.reportIncident(m, details("BIRD", "INJURED", "Colombo", "1", "1", "no", "ladder"));

        expectError("UC07-01", "REPORTED -> COMPLETED is not allowed", () -> m.updateStatus(inc.getIncidentId(), IncidentStatus.COMPLETED), RescueException.INVALID_STATUS_CHANGE);
        expectError("UC07-02", "REPORTED -> IN_PROGRESS is not allowed (needs a team first)", () -> m.updateStatus(inc.getIncidentId(), IncidentStatus.IN_PROGRESS), RescueException.INVALID_STATUS_CHANGE);

        m.assignTeam(inc, t);
        m.updateStatus(inc.getIncidentId(), IncidentStatus.IN_PROGRESS);
        check("UC07-03", "ASSIGNED -> IN_PROGRESS is accepted; the team keeps its workload",
                inc.getStatus() == IncidentStatus.IN_PROGRESS && t.getActiveIncidents() == 1, inc.getStatus() + ", workload " + t.getActiveIncidents());
        m.updateStatus(inc.getIncidentId(), IncidentStatus.COMPLETED);
        check("UC07-04", "IN_PROGRESS -> COMPLETED is accepted and releases the team (workload 0, AVAILABLE)",
                inc.getStatus() == IncidentStatus.COMPLETED && t.getActiveIncidents() == 0 && t.getStatus() == TeamStatus.AVAILABLE,
                inc.getStatus() + ", workload " + t.getActiveIncidents() + ", team " + t.getStatus());
        expectError("UC07-05", "A COMPLETED incident cannot change again", () -> m.updateStatus(inc.getIncidentId(), IncidentStatus.IN_PROGRESS), RescueException.INVALID_STATUS_CHANGE);
        expectError("UC07-06", "Unknown incident ID is rejected", () -> m.updateStatus("INC-9999", IncidentStatus.COMPLETED), RescueException.INCIDENT_NOT_FOUND);

        RescueIncident direct = rep.reportIncident(m, details("BIRD", "INJURED", "Galle", "1", "1", "no", "ladder"));
        m.assignTeam(direct, t);
        m.updateStatus(direct.getIncidentId(), IncidentStatus.COMPLETED);
        check("UC07-07", "ASSIGNED -> COMPLETED directly is allowed and releases the team", direct.getStatus() == IncidentStatus.COMPLETED && t.getActiveIncidents() == 0,
                direct.getStatus() + ", workload " + t.getActiveIncidents());

        IncidentManager reloaded = reload();
        check("UC07-08", "The new status is saved to the file", reloaded.viewIncident(inc.getIncidentId()).getStatus() == IncidentStatus.COMPLETED, "COMPLETED after reload");
        check("UC07-09", "Selectable statuses are IN_PROGRESS and COMPLETED only",
                IncidentManager.selectableStatuses().equals(List.of(IncidentStatus.IN_PROGRESS, IncidentStatus.COMPLETED)), IncidentManager.selectableStatuses().toString());
    }

    // =====================================================================================================
    // UC-08  Generate Rescue Report
    // =====================================================================================================
    static void uc08GenerateRescueReport() throws Exception {
        begin("UC-08 Generate Rescue Report");
        IncidentManager empty = newManager();
        expectError("UC08-01", "Report with no incidents is rejected", empty::generateReport, RescueException.NO_INCIDENTS);

        IncidentManager m = newManager();
        Reporter rep = new Reporter("Nimal", "077", "");
        RescueTeam t = team("T1", 2, true);
        m.registerTeam(t);
        RescueIncident done = rep.reportIncident(m, details("BIRD", "INJURED", "Done Place", "1", "1", "no", "ladder"));
        rep.reportIncident(m, details("MAMMAL", "TRAPPED", "AAA Place", "5", "5", "yes", ""));
        rep.reportIncident(m, details("MAMMAL", "DISPLACED", "ZZZ Place", "1", "1", "no", ""));
        m.assignTeam(done, t);
        m.updateStatus(done.getIncidentId(), IncidentStatus.COMPLETED);

        String report = m.generateReport();
        check("UC08-02", "Report shows the totals: 3 incidents, 1 completed, 2 pending", report.contains("Total incidents: 3 (completed: 1, pending: 2)"), firstLine(report, 3));
        check("UC08-03", "Completed incident appears under COMPLETED INCIDENTS with its team",
                report.indexOf("Done Place") > report.indexOf("COMPLETED INCIDENTS") && report.indexOf("Done Place") < report.indexOf("PENDING INCIDENTS")
                        && report.contains("team: T1"), "found in the completed section");
        check("UC08-04", "Pending incidents are listed most urgent first",
                report.indexOf("AAA Place") > report.indexOf("PENDING INCIDENTS") && report.indexOf("AAA Place") < report.indexOf("ZZZ Place"), "critical before low");
        check("UC08-05", "Generating the report does not save a file (saving is a separate use case)",
                !Files.exists(dir.resolve("report-" + counter + ".txt")), "no report file created");
        StringBuilder expected = new StringBuilder("Incidents by priority:");
        for (PriorityLevel level : PriorityLevel.values()) {
            int n = 0;
            for (RescueIncident i : m.getAllIncidents()) {
                if (i.getPriorityLevel() == level) n++;
            }
            expected.append(" ").append(level).append(": ").append(n);
        }
        check("UC08-06", "Report shows the number of incidents in each priority category", report.contains(expected.toString()), expected.toString());
    }

    // =====================================================================================================
    // UC-09  Save Generated Report
    // =====================================================================================================
    static void uc09SaveGeneratedReport() throws Exception {
        begin("UC-09 Save Generated Report");
        IncidentManager m = newManager();
        Path reportPath = dir.resolve("report-" + counter + ".txt");
        m.saveReport("LINE ONE\nLINE TWO\nLINE THREE");
        String content = Files.readString(reportPath);
        check("UC09-01", "The report is written to the report file", content.contains("LINE ONE") && content.contains("LINE THREE"), "file has " + content.split("\n").length + " lines");

        m.saveReport("SECOND REPORT");
        String content2 = Files.readString(reportPath);
        check("UC09-02", "Saving again overwrites the old report with the latest one", content2.contains("SECOND REPORT") && !content2.contains("LINE ONE"), "old content replaced");

        Path blocker = dir.resolve("blocker-file.txt");
        Files.writeString(blocker, "I am a file, not a folder");
        IncidentManager broken = new IncidentManager(new PriorityCalculator(), new TeamMatcher(),
                new FileManager(dir.resolve("b-i.csv").toString(), dir.resolve("b-t.csv").toString(), blocker.resolve("report.txt").toString()));
        expectError("UC09-03", "A path that cannot be written gives FILE_ERROR (no crash)", () -> broken.saveReport("text"), RescueException.FILE_ERROR);

        expectError("UC09-04", "Saving a null report is rejected with a RescueException (not a NullPointerException)", () -> m.saveReport(null), RescueException.INVALID_INPUT);

        check("UC09-05", "A failed save leaves no half-written temporary files in the folder", noTempFiles(), "no .tmp files");
    }

    // =====================================================================================================
    // File integrity
    // =====================================================================================================
    static void fileIntegrity() throws Exception {
        begin("File integrity");
        String tag = "fi" + (++counter);
        IncidentManager m = managerFor(tag);
        Reporter rep = new Reporter("Nimal \"N\" Perera", "077", "n@x.com");
        RescueTeam t = team("T1", 2, true);
        m.registerTeam(t);
        RescueIncident a = rep.reportIncident(m, details("BIRD", "INJURED", "Galle Road, Colombo 3", "2", "4", "yes", "ladder"));
        m.assignTeam(a, t);

        IncidentManager m2 = managerFor(tag);
        m2.loadData();
        RescueIncident back = m2.viewIncident(a.getIncidentId());
        check("FI-01", "Save then load gives back the same incident (commas and quotes in fields survive)",
                back.getLocation().equals("Galle Road, Colombo 3") && back.getStatus() == IncidentStatus.ASSIGNED
                        && back.getPriorityScore() == a.getPriorityScore() && back.getAssignedTeam() != null
                        && back.getReporter().getName().equals("Nimal \"N\" Perera"), back.getLocation() + ", " + back.getStatus());
        check("FI-02", "Team workload and status survive save/load", m2.getTeams().get(0).getActiveIncidents() == 1 && m2.getTeams().get(0).getStatus() == TeamStatus.ASSIGNED,
                "workload " + m2.getTeams().get(0).getActiveIncidents());
        check("FI-03", "ID numbering continues after loading (next ID is INC-0002)", m2.generateUniqueIncidentId().equals("INC-0002"), "INC-0002");

        Path corrupt = dir.resolve(tag + "-corrupt.csv");
        List<String> lines = new ArrayList<>(Files.readAllLines(dir.resolve(tag + "-incidents.csv")));
        lines.add("garbage line,with,too,few,columns");
        lines.add("");
        Files.write(corrupt, lines);
        IncidentManager m3 = new IncidentManager(new PriorityCalculator(), new TeamMatcher(),
                new FileManager(corrupt.toString(), dir.resolve(tag + "-teams.csv").toString(), dir.resolve(tag + "-r.txt").toString()));
        m3.loadData();
        check("FI-04", "A corrupt line is skipped with a warning; good lines still load", m3.getAllIncidents().size() == 1 && m3.getWarnings().size() >= 1,
                m3.getAllIncidents().size() + " loaded, " + m3.getWarnings().size() + " warning(s)");

        Path badHeader = dir.resolve(tag + "-badheader.csv");
        Files.write(badHeader, List.of("wrong,header", "x,y"));
        IncidentManager m4 = new IncidentManager(new PriorityCalculator(), new TeamMatcher(),
                new FileManager(badHeader.toString(), dir.resolve(tag + "-t2.csv").toString(), dir.resolve(tag + "-r2.txt").toString()));
        expectError("FI-05", "A file with a wrong header is rejected (INVALID_CSV)", m4::loadData, RescueException.INVALID_CSV);

        IncidentManager m5 = newManager();
        m5.loadData();
        check("FI-06", "Missing data files mean 'no data yet' (no crash)", m5.getAllIncidents().isEmpty() && m5.getTeams().isEmpty(), "0 incidents, 0 teams");

        check("FI-07", "CSV helper keeps commas and quotes inside a field",
                FileManager.parseLine(FileManager.join(List.of("a,b", "say \"hi\"", "c"))).equals(List.of("a,b", "say \"hi\"", "c")), "round trip ok");

        Path legacy = dir.resolve(tag + "-legacy.csv");
        String legacyHeader = "incidentId,animalType,species,condition,numberOfAnimals,immediateDanger,location,environmentalRisk,requiredEquipment,reporterName,reporterContact,reporterEmail,reporterType,reportedAt,priorityScore,priorityLevel,status,assignedTeamId";
        Files.write(legacy, List.of(legacyHeader, "INC-0020,BIRD,crow,INJURED,1,true,Kandy,2,ladder,Ann,077,,Public,2026-12-01T09:40:55,70,HIGH,PENDING_ASSIGNMENT,"));
        IncidentManager m6 = new IncidentManager(new PriorityCalculator(), new TeamMatcher(),
                new FileManager(legacy.toString(), dir.resolve(tag + "-t3.csv").toString(), dir.resolve(tag + "-r5.txt").toString()));
        m6.loadData();
        check("FI-08", "An older incidents file (with a reporterType column) loads, is converted, and numbering continues from its highest ID",
                m6.getAllIncidents().size() == 1 && !Files.readAllLines(legacy).get(0).contains("reporterType")
                        && m6.generateUniqueIncidentId().equals("INC-0021"), m6.getAllIncidents().size() + " loaded, next ID INC-0021");
    }

    // =====================================================================================================
    // Object-oriented behaviour
    // =====================================================================================================
    static void objectOrientedBehaviour() throws Exception {
        begin("Object-oriented behaviour");
        IncidentManager m = newManager();
        List<Person> people = new ArrayList<>();
        people.add(new Reporter("A", "1", ""));
        people.add(new RescueCoordinator("B", "2", "", "C1", m));
        RescueTeam t = team("T1", 1, true);
        people.add(t.getMembers().get(0));
        check("OOP-01", "Each Person subclass answers getRole() in its own way (polymorphism)",
                people.get(0).getRole().startsWith("Reporter") && people.get(1).getRole().equals("Rescue Coordinator")
                        && people.get(2).getRole().equals("Rescue team member"), people.get(0).getRole() + " | " + people.get(1).getRole() + " | " + people.get(2).getRole());
        check("OOP-02", "Empty name is rejected by the Person constructor (inherited validation)", throwsIllegal(() -> new Reporter(" ", "1", "")), "IllegalArgumentException");

        IPriorityEvaluator evaluator = new PriorityCalculator();
        ITeamMatcher matcher = new TeamMatcher();
        IDataStorage storage = new FileManager(dir.resolve("oop-i.csv").toString(), dir.resolve("oop-t.csv").toString(), dir.resolve("oop-r.txt").toString());
        check("OOP-03", "IncidentManager works through the interfaces (IPriorityEvaluator, ITeamMatcher, IDataStorage)", new IncidentManager(evaluator, matcher, storage) != null, "constructed with interface types");

        RescueIncident inc = new RescueIncident("X1", AnimalType.BIRD, "owl", AnimalCondition.INJURED, "Colombo", 1, 1, false, List.of(), new Reporter("A", "1", ""));
        List<String> skills = inc.getRequiredSkills();
        boolean immutable = false;
        try { skills.add("hack"); } catch (UnsupportedOperationException e) { immutable = true; }
        check("OOP-04", "Encapsulation: the list returned by getRequiredSkills() cannot be changed from outside", immutable, "UnsupportedOperationException");
        check("OOP-05", "Composition: the incident creates its own Animal with the right type", inc.getAnimal().getAnimalType() == AnimalType.BIRD, "Animal created inside incident");
        check("OOP-06", "AnimalType.fromString accepts any letter case and rejects unknown text",
                AnimalType.fromString(" bird ") == AnimalType.BIRD && throwsIllegal(() -> AnimalType.fromString("fish")), "bird ok, fish rejected");
    }

    // =====================================================================================================
    // Concurrency
    // =====================================================================================================
    static void concurrency() throws Exception {
        begin("Concurrency");
        String tag = "cc" + (++counter);
        IncidentManager m = managerFor(tag);
        m.registerTeam(team("T1", 100, true));
        IncidentProcessor proc = new IncidentProcessor(m, 4);
        for (int i = 0; i < 50; i++) {
            proc.submitReport(withReporter(details("BIRD", "INJURED", "Place " + i, "1", "2", "no", "")));
        }
        proc.shutdown();
        Set<String> ids = new HashSet<>();
        for (RescueIncident i : m.getAllIncidents()) ids.add(i.getIncidentId());
        check("CC-01", "50 reports processed by 4 worker threads: 50 incidents, 50 unique IDs, none lost", m.getAllIncidents().size() == 50 && ids.size() == 50,
                m.getAllIncidents().size() + " incidents, " + ids.size() + " unique IDs");

        IncidentManager reloaded = managerFor(tag);
        reloaded.loadData();
        check("CC-02", "The file written by those threads has all 50 rows and no corrupted rows", reloaded.getAllIncidents().size() == 50 && reloaded.getWarnings().isEmpty(),
                reloaded.getAllIncidents().size() + " reloaded, " + reloaded.getWarnings().size() + " warnings");

        IncidentManager m2 = newManager();
        RescueTeam one = team("T1", 1, true);
        m2.registerTeam(one);
        Reporter rep = new Reporter("A", "1", "");
        List<RescueIncident> incs = new ArrayList<>();
        for (int i = 0; i < 20; i++) incs.add(rep.reportIncident(m2, details("BIRD", "INJURED", "Place " + i, "1", "2", "no", "")));
        ExecutorService ex = Executors.newFixedThreadPool(8);
        AtomicInteger wins = new AtomicInteger();
        List<Future<?>> fs = new ArrayList<>();
        for (RescueIncident i : incs) {
            fs.add(ex.submit(() -> {
                try { m2.assignTeam(i, one); wins.incrementAndGet(); } catch (RescueException ignored) { }
            }));
        }
        for (Future<?> f : fs) f.get();
        ex.shutdown();
        check("CC-03", "20 threads race for a team with capacity 1: exactly one assignment succeeds, workload is 1", wins.get() == 1 && one.getActiveIncidents() == 1,
                wins.get() + " succeeded, workload " + one.getActiveIncidents());
    }

    // =====================================================================================================
    // helpers
    // =====================================================================================================
    // A fresh manager with its own files. The files are named after the counter, so tests never share data.
    private static IncidentManager newManager() {
        counter++;
        return managerFor("t" + counter);
    }

    static void scenarioEndToEnd() throws Exception {
        begin("SC End-to-end scenario");
        String tag = "sc" + (++counter);
        IncidentManager m = managerFor(tag);

        RescueTeam t1 = scTeam("T001", List.of(AnimalType.BIRD), List.of("bird handling", "first aid", "trapped rescue"), 2, "ladder", "animal carrier");
        RescueTeam t2 = scTeam("T002", List.of(AnimalType.MAMMAL), List.of("mammal handling", "first aid", "trapped rescue"), 2, "rescue net", "animal carrier");
        RescueTeam t3 = scTeam("T003", List.of(AnimalType.REPTILE), List.of("reptile handling", "first aid"), 1, "snake tongs");
        RescueTeam t4 = scTeam("T004", List.of(AnimalType.BIRD, AnimalType.MAMMAL, AnimalType.REPTILE),
                List.of("bird handling", "mammal handling", "reptile handling", "first aid", "trapped rescue"), 3, "ladder", "rescue net", "animal carrier");
        for (RescueTeam t : List.of(t1, t2, t3, t4)) m.registerTeam(t);
        IncidentManager check1 = managerFor(tag);
        check1.loadData();
        key("SC-01", "Register four rescue teams", "4 teams registered and saved to the teams file",
                m.getTeams().size() == 4 && check1.getTeams().size() == 4, m.getTeams().size() + " registered, " + check1.getTeams().size() + " read back from file");

        RescueIncident a = m.reportIncident(withReporter(details("BIRD", "INJURED", "Nugegoda Junction", "1", "3", "yes", "ladder")));
        RescueIncident b = m.reportIncident(withReporter(details("MAMMAL", "TRAPPED", "Borella Flyover", "2", "4", "yes", "rescue net")));
        RescueIncident c = m.reportIncident(withReporter(details("REPTILE", "DISPLACED", "Kottawa Road", "1", "2", "no", "")));
        RescueIncident d = m.reportIncident(withReporter(details("BIRD", "ABANDONED", "Maharagama Park", "3", "1", "no", "")));
        RescueIncident e = m.reportIncident(withReporter(details("MAMMAL", "INJURED", "Highway Median", "1", "5", "yes", "helicopter")));
        key("SC-02", "Report five valid incidents", "IDs INC-0001 to INC-0005, status REPORTED, priorities HIGH, HIGH, LOW, LOW, CRITICAL",
                a.getIncidentId().equals("INC-0001") && e.getIncidentId().equals("INC-0005")
                        && a.getPriorityLevel() == PriorityLevel.HIGH && b.getPriorityLevel() == PriorityLevel.HIGH
                        && c.getPriorityLevel() == PriorityLevel.LOW && d.getPriorityLevel() == PriorityLevel.LOW
                        && e.getPriorityLevel() == PriorityLevel.CRITICAL && a.getStatus() == IncidentStatus.REPORTED,
                a.getIncidentId() + " " + a.getPriorityLevel() + ", " + b.getIncidentId() + " " + b.getPriorityLevel() + ", "
                        + c.getIncidentId() + " " + c.getPriorityLevel() + ", " + d.getIncidentId() + " " + d.getPriorityLevel() + ", "
                        + e.getIncidentId() + " " + e.getPriorityLevel());

        keyError("SC-03", "Report with no location", "Rejected with MISSING_LOCATION",
                () -> m.reportIncident(withReporter(details("BIRD", "INJURED", "", "1", "1", "no", ""))), RescueException.MISSING_LOCATION);
        keyError("SC-04", "Report with an invalid animal type (fish)", "Rejected with INVALID_ANIMAL_TYPE",
                () -> m.reportIncident(withReporter(details("FISH", "INJURED", "Pettah", "1", "1", "no", ""))), RescueException.INVALID_ANIMAL_TYPE);
        Map<String, String> noContact = details("BIRD", "INJURED", "Pettah", "1", "1", "no", "");
        keyError("SC-05", "Report with no reporter contact number", "Rejected with MISSING_CONTACT",
                () -> m.reportIncident(noContact), RescueException.MISSING_CONTACT);
        key("SC-06", "Rejected reports are not stored", "Still exactly 5 incidents", m.getAllIncidents().size() == 5, m.getAllIncidents().size() + " incidents");

        List<RescueTeam> found = m.searchAvailableTeams(a);
        key("SC-07", "Search teams for INC-0001 (injured bird, needs ladder)", "T001 first, then T004 (T002 and T003 do not handle birds)",
                ids(found).equals(List.of("T001", "T004")), ids(found).toString());

        List<RescueTeam> none = m.searchAvailableTeams(e);
        key("SC-08", "Search teams for INC-0005 (needs a helicopter nobody has)", "No team found; incident becomes PENDING_ASSIGNMENT",
                none.isEmpty() && e.getStatus() == IncidentStatus.PENDING_ASSIGNMENT, none.size() + " teams, status " + e.getStatus());

        m.assignTeam(a, t1);
        key("SC-09", "Assign T001 to INC-0001", "Status ASSIGNED, team T001, T001 workload 1/2",
                a.getStatus() == IncidentStatus.ASSIGNED && a.getAssignedTeam() == t1 && t1.getActiveIncidents() == 1,
                a.getStatus() + ", " + a.getAssignedTeam().getTeamId() + ", workload " + t1.getActiveIncidents() + "/" + t1.getMaxSimultaneousIncidents());

        keyError("SC-10", "Assign the reptile team T003 to a mammal incident", "Rejected with INVALID_TEAM; incident stays REPORTED",
                () -> m.assignTeam(b, t3), RescueException.INVALID_TEAM);
        m.assignTeam(b, t2);
        m.assignTeam(c, t4);
        m.assignTeam(d, t1);
        RescueIncident f = m.reportIncident(withReporter(details("BIRD", "INJURED", "Galle Face Green", "1", "2", "no", "ladder")));
        List<RescueTeam> offered = m.searchAvailableTeams(f);
        key("SC-11", "Search after T001 is full (2/2)", "T001 is not offered; only T004 is suggested",
                ids(offered).equals(List.of("T004")), "T001 workload " + t1.getActiveIncidents() + "/" + t1.getMaxSimultaneousIncidents() + ", offered " + ids(offered));

        RescueTeam t5 = scTeam("T005", List.of(AnimalType.MAMMAL), List.of("mammal handling", "first aid"), 1, "helicopter");
        m.registerTeam(t5);
        List<RescueTeam> now = m.searchAvailableTeams(e);
        boolean offeredT5 = ids(now).equals(List.of("T005"));
        m.assignTeam(e, t5);
        key("SC-12", "Register T005 (helicopter) for the pending incident INC-0005", "T005 is found and assigned; PENDING_ASSIGNMENT becomes ASSIGNED",
                offeredT5 && e.getStatus() == IncidentStatus.ASSIGNED && e.getAssignedTeam() == t5, "offered " + ids(now) + ", status " + e.getStatus());

        t1.updateIncidentStatus(m, a.getIncidentId(), IncidentStatus.IN_PROGRESS);
        boolean keptWorkload = t1.getActiveIncidents() == 2;
        t1.updateIncidentStatus(m, a.getIncidentId(), IncidentStatus.COMPLETED);
        key("SC-13", "T001 updates INC-0001: IN_PROGRESS, then COMPLETED", "Workload stays 2 while in progress; COMPLETED releases the team (workload 1)",
                a.getStatus() == IncidentStatus.COMPLETED && keptWorkload && t1.getActiveIncidents() == 1,
                a.getStatus() + ", T001 workload now " + t1.getActiveIncidents());

        keyError("SC-14", "Change a COMPLETED incident back to IN_PROGRESS", "Rejected with INVALID_STATUS_CHANGE",
                () -> m.updateStatus(a.getIncidentId(), IncidentStatus.IN_PROGRESS), RescueException.INVALID_STATUS_CHANGE);
        keyError("SC-15", "Team T002 tries to update INC-0004 (assigned to T001)", "Rejected with INVALID_TEAM; status unchanged",
                () -> t2.updateIncidentStatus(m, d.getIncidentId(), IncidentStatus.IN_PROGRESS), RescueException.INVALID_TEAM);

        List<String> mine = new ArrayList<>();
        for (RescueIncident i : m.getIncidentsForTeam("T001")) mine.add(i.getIncidentId());
        key("SC-16", "Team T001 views its own incidents", "Only INC-0001 and INC-0004 are listed",
                mine.equals(List.of("INC-0001", "INC-0004")) || (mine.size() == 2 && mine.containsAll(List.of("INC-0001", "INC-0004"))), mine.toString());

        String report = m.generateReport();
        m.saveReport(report);
        key("SC-17", "Generate and save the rescue report", "6 incidents: 1 completed, 5 pending; report file written",
                report.contains("Total incidents: 6 (completed: 1, pending: 5)") && Files.exists(dir.resolve(tag + "-report.txt")),
                firstLine(report, 3));

        Path blocked = dir.resolve(tag + "-blocked");
        Files.createDirectories(blocked);
        IncidentManager broken = new IncidentManager(new PriorityCalculator(), new TeamMatcher(),
                new FileManager(blocked.toString(), dir.resolve(tag + "b-teams.csv").toString(), dir.resolve(tag + "b-report.txt").toString()));
        keyError("SC-18", "Report an incident when the data file cannot be written", "Rejected with FILE_ERROR",
                () -> broken.reportIncident(withReporter(details("BIRD", "INJURED", "Kandy", "1", "1", "no", ""))), RescueException.FILE_ERROR);
        key("SC-19", "The failed report is not kept in memory", "0 incidents in the broken manager", broken.getAllIncidents().isEmpty(), broken.getAllIncidents().size() + " incidents");

        IncidentManager fresh = managerFor(tag);
        fresh.loadData();
        key("SC-20", "Restart the system and load the files again", "6 incidents, 5 teams; INC-0001 COMPLETED, INC-0005 ASSIGNED to T005, T001 workload 1",
                fresh.getAllIncidents().size() == 6 && fresh.getTeams().size() == 5
                        && fresh.viewIncident("INC-0001").getStatus() == IncidentStatus.COMPLETED
                        && fresh.viewIncident("INC-0005").getAssignedTeam().getTeamId().equals("T005")
                        && fresh.findTeam("T001").getActiveIncidents() == 1,
                fresh.getAllIncidents().size() + " incidents, " + fresh.getTeams().size() + " teams, INC-0005 team "
                        + fresh.viewIncident("INC-0005").getAssignedTeam().getTeamId());
    }

    private static RescueTeam scTeam(String id, List<AnimalType> categories, List<String> skills, int max, String... gear) {
        RescueTeam t = new RescueTeam(id, categories, skills, max);
        t.addMember("Member " + id, "0771", "", "M-" + id, List.of("first aid"));
        int n = 1;
        for (String g : gear) t.addEquipment(new Equipment("EQ-" + id + "-" + n++, g, true));
        return t;
    }

    private static List<String> ids(List<RescueTeam> teams) {
        List<String> out = new ArrayList<>();
        for (RescueTeam t : teams) out.add(t.getTeamId());
        return out;
    }

    private static void key(String id, String test, String expected, boolean ok, String actual) {
        check(id, test, ok, actual);
        keyRows.add(new String[]{id, test, expected, actual, ok ? "PASS" : "FAIL"});
    }

    private static void keyError(String id, String test, String expected, Action a, String errorType) {
        try {
            a.run();
            key(id, test, expected, false, "no exception was thrown");
        } catch (RescueException e) {
            key(id, test, expected, errorType.equals(e.getErrorType()), e.getErrorType() + ": " + e.getMessage());
        } catch (Exception e) {
            key(id, test, expected, false, "unexpected " + e);
        }
    }

    private static IncidentManager managerFor(String tag) {
        String report = tag.startsWith("t") ? "report-" + tag.substring(1) + ".txt" : tag + "-report.txt";
        return new IncidentManager(new PriorityCalculator(), new TeamMatcher(),
                new FileManager(dir.resolve(tag + "-incidents.csv").toString(), dir.resolve(tag + "-teams.csv").toString(),
                        dir.resolve(report).toString()));
    }

    // A second manager that reads the files of the latest manager (simulates restarting the program)
    private static IncidentManager reload() throws RescueException {
        IncidentManager fresh = managerFor("t" + counter);
        fresh.loadData();
        return fresh;
    }

    private static Map<String, String> details(String type, String cond, String loc, String count, String risk, String danger, String reqs) {
        Map<String, String> d = new HashMap<>();
        d.put("animalType", type); d.put("species", "Owl"); d.put("condition", cond); d.put("location", loc);
        d.put("numberOfAnimals", count); d.put("environmentalRisk", risk); d.put("immediateDanger", danger);
        d.put("specialRequirements", reqs);
        return d;
    }

    private static Map<String, String> withReporter(Map<String, String> d) {
        d.put("reporterName", "Kamal"); d.put("reporterContact", "0771112222"); d.put("reporterEmail", "k@x.com");
        return d;
    }

    // A team that handles birds and mammals and has first aid, so it fits most test incidents
    private static RescueTeam team(String id, int max, boolean withLadder) {
        RescueTeam t = new RescueTeam(id, List.of(AnimalType.BIRD, AnimalType.MAMMAL),
                List.of("bird handling", "first aid", "mammal handling", "trapped rescue"), max);
        t.addMember("Member " + id, "0771", "", "M-" + id, List.of("first aid"));
        if (withLadder) t.addEquipment(new Equipment("EQ-" + id, "ladder", true));
        return t;
    }

    private static int score(PriorityCalculator pc, AnimalCondition c) throws RescueException {
        return pc.calculateScore(new RescueIncident("S", AnimalType.BIRD, "x", c, "Somewhere", 1, 1, false, List.of(), new Reporter("A", "1", "")));
    }

    private static boolean viewsOk(IncidentManager m, String id) {
        try { return m.viewIncident(id) != null; } catch (RescueException e) { return false; }
    }

    private static boolean throwsIllegal(Runnable r) {
        try { r.run(); return false; } catch (IllegalArgumentException e) { return true; }
    }

    private static boolean noTempFiles() throws Exception {
        try (var stream = Files.list(dir)) {
            return stream.noneMatch(p -> p.getFileName().toString().endsWith(".tmp"));
        }
    }

    private static String firstLine(String text, int n) {
        String[] lines = text.split("\n");
        return String.join(" / ", Arrays.copyOfRange(lines, 0, Math.min(n, lines.length)));
    }

    private static void begin(String name) {
        section = name;
        summary.put(name, new int[]{0, 0});
        System.out.println();
        System.out.println("=== " + name + " ===");
    }

    private static void expectError(String id, String desc, Action a, String errorType) {
        try {
            a.run();
            check(id, desc, false, "no exception was thrown");
        } catch (RescueException e) {
            check(id, desc, errorType.equals(e.getErrorType()), e.getErrorType() + ": " + e.getMessage());
        } catch (Exception e) {
            check(id, desc, false, "unexpected " + e);
        }
    }

    private static void check(String id, String desc, boolean ok, String actual) {
        summary.get(section)[ok ? 0 : 1]++;
        String line = id + " | " + (ok ? "PASS" : "FAIL") + " | " + desc + "  ->  " + actual;
        System.out.println(line);
        if (!ok) failures.add(line);
    }

    private static void printSummary() {
        int p = 0, f = 0;
        System.out.println();
        System.out.println("================ SUMMARY ================");
        for (Map.Entry<String, int[]> e : summary.entrySet()) {
            System.out.printf("%-34s passed %2d   failed %d%n", e.getKey(), e.getValue()[0], e.getValue()[1]);
            p += e.getValue()[0];
            f += e.getValue()[1];
        }
        System.out.println("-----------------------------------------");
        System.out.printf("TOTAL %d tests: %d passed, %d failed%n", p + f, p, f);
        if (!failures.isEmpty()) {
            System.out.println();
            System.out.println("FAILED TESTS:");
            failures.forEach(x -> System.out.println("  " + x));
        }
        System.out.println();
        System.out.println("============ KEY TEST TABLE (end-to-end scenario) ============");
        System.out.println("| ID | Test case | Expected result | Actual result | Result |");
        System.out.println("|----|-----------|-----------------|---------------|--------|");
        for (String[] r : keyRows) {
            System.out.println("| " + String.join(" | ", r) + " |");
        }
    }
}