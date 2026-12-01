package rescue;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.function.Function;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

// Console user interface. It contains no business rules: every rule lives in the other classes,
// and every RescueException is caught here and shown to the user as a message.
public class Main {
    private static final Scanner INPUT = new Scanner(System.in);
    private static IncidentManager manager;
    private static RescueCoordinator coordinator;

    public static void main(String[] args) {
        setupLogging();
        FileManager files = new FileManager("data/incidents.csv", "data/teams.csv", "data/rescue_report.txt");
        manager = new IncidentManager(new PriorityCalculator(), new TeamMatcher(), files);
        coordinator = new RescueCoordinator("Duty Coordinator", "0112345678", "coordinator@wildlife.org", "C001", manager);

        System.out.println("=== Urban Wildlife Rescue Coordination System ===");
        System.out.println("Data folder: " + Paths.get("data").toAbsolutePath());
        try {
            manager.loadData();
            System.out.println("Loaded " + manager.getAllIncidents().size() + " incident(s) and "
                    + manager.getTeams().size() + " team(s).");
            for (String warning : manager.getWarnings()) {
                System.out.println("  WARNING: " + warning);
            }
        } catch (RescueException e) {
            System.out.println("Could not load saved data [" + e.getErrorType() + "]: " + e.getMessage());
        }

        try {
            boolean running = true;
            while (running) {
                printMenu();
                String choice = ask("Choose an option: ");
                try {
                    switch (choice) {
                        case "1" -> reportIncident();
                        case "2" -> viewIncident();
                        case "3" -> assessPriority();
                        case "4" -> registerTeam();
                        case "5" -> searchTeams();
                        case "6" -> assignTeam();
                        case "7" -> updateStatus();
                        case "8" -> generateReport();
                        case "9" -> concurrencyDemo();
                        case "0" -> running = false;
                        default -> System.out.println("Please enter a number from the menu.");
                    }
                } catch (RescueException e) {
                    System.out.println("ERROR [" + e.getErrorType() + "]: " + e.getMessage());
                }
            }
        } catch (NoSuchElementException e) {
            System.out.println("\nInput closed.");
        }
        System.out.println("Goodbye.");
    }

    private static void printMenu() {
        System.out.println("\n----------------- MENU -----------------");
        System.out.println(" 1. Report incident");
        System.out.println(" 2. View incident(s)");
        System.out.println(" 3. Assess incident priority");
        System.out.println(" 4. Register rescue team");
        System.out.println(" 5. Search available teams");
        System.out.println(" 6. Assign rescue team");
        System.out.println(" 7. Update incident status");
        System.out.println(" 8. Generate rescue report");
        System.out.println(" 9. Concurrency demo (process several reports at once)");
        System.out.println(" 0. Exit");
    }

    // ------------------------------------------------------------------ menu actions

    private static void reportIncident() throws RescueException {
        System.out.println("\n-- Report incident --");
        Map<String, String> details = new HashMap<>();
        details.put("animalType", askValid("Animal type (bird/reptile/mammal): ", s -> AnimalType.fromString(s).name()));
        details.put("species", ask("Species (for example crow, cobra, dog): "));
        details.put("condition", askValid("Condition (injured/trapped/displaced/abandoned): ",
                s -> AnimalCondition.fromString(s).name()));
        details.put("location", askNonEmpty("Approximate location: "));
        details.put("numberOfAnimals", String.valueOf(askInt("Number of animals: ", 1, 1000)));
        details.put("immediateDanger", askYesNo("Immediate danger? (yes/no): ") ? "yes" : "no");
        details.put("environmentalRisk", String.valueOf(askInt("Location risk (1 = low, 5 = high): ", 1, 5)));
        details.put("specialRequirements", ask("Special requirements, separated by ; (blank for none, e.g. ladder;animal carrier): "));
        String name = askNonEmpty("Your name: ");
        String contact = askNonEmpty("Your contact number: ");
        String email = ask("Your email (optional): ");
        String type = askYesNo("Are you an organisation staff member? (yes/no): ") ? "Staff" : "Public";

        Reporter reporter = new Reporter(name, contact, email, type);
        RescueIncident incident = reporter.reportIncident(manager, details);
        System.out.println("\nIncident reported. Your incident ID is " + incident.getIncidentId());
        System.out.println("Priority: " + incident.getPriorityLevel() + " (score " + incident.getPriorityScore() + ")");
    }

    private static void viewIncident() throws RescueException {
        System.out.println("\n1. View one incident by ID   2. List all incidents (most urgent first)");
        String choice = ask("Choose: ");
        if (choice.equals("1")) {
            System.out.println("\n" + manager.viewIncident(ask("Incident ID: ")).toDetailedString());
        } else if (choice.equals("2")) {
            List<RescueIncident> all = manager.getAllIncidents();
            if (all.isEmpty()) {
                System.out.println("No incidents recorded.");
                return;
            }
            System.out.println("\nID        | Priority | Animal  Condition | Status             | Location");
            for (RescueIncident incident : all) {
                System.out.println(incident);
            }
        } else {
            System.out.println("Invalid choice.");
        }
    }

    private static void assessPriority() throws RescueException {
        RescueIncident incident = manager.viewIncident(ask("\nIncident ID: "));
        manager.assessPriority(incident);
        System.out.println(incident.getIncidentId() + " priority: " + incident.getPriorityLevel()
                + " (score " + incident.getPriorityScore() + ")");
    }

    private static void registerTeam() throws RescueException {
        System.out.println("\n-- Register rescue team --");
        String id = askNonEmpty("Team ID (for example T005): ");
        List<AnimalType> categories = new ArrayList<>();
        for (String category : askNonEmpty("Animal categories, separated by ; (bird;reptile;mammal): ").split(";")) {
            try {
                categories.add(AnimalType.fromString(category));
            } catch (IllegalArgumentException e) {
                throw new RescueException(e.getMessage(), RescueException.INVALID_ANIMAL_TYPE, e);
            }
        }
        RescueTeam team = new RescueTeam(id, categories, splitList(ask("Rescue skills, separated by ; (for example bird handling;first aid): ")),
                askInt("Maximum simultaneous incidents: ", 1, 50));
        int n = 1;
        for (String memberName : splitList(ask("Member names, separated by ; : "))) {
            team.addMember(memberName, "", "", id + "-M" + n++, new ArrayList<>());
        }
        n = 1;
        for (String item : splitList(ask("Equipment, separated by ; (for example ladder;animal carrier): "))) {
            team.addEquipment(new Equipment("EQ-" + id + "-" + n++, item, true));
        }
        manager.registerTeam(team);                     // validates the profile and saves the team
        System.out.println("Team " + team.getTeamId() + " registered.");
    }

    private static void searchTeams() throws RescueException {
        RescueIncident incident = manager.viewIncident(ask("\nIncident ID: "));
        List<RescueTeam> teams = manager.searchAvailableTeams(incident);
        if (teams.isEmpty()) {
            System.out.println("No suitable team is available. Incident status: " + incident.getStatus());
            return;
        }
        System.out.println("Suitable teams (best match first):");
        for (int i = 0; i < teams.size(); i++) {
            System.out.println("  " + (i + 1) + ". " + teams.get(i));
        }
    }

    private static void assignTeam() throws RescueException {
        RescueIncident incident = manager.viewIncident(ask("\nIncident ID: "));
        List<RescueTeam> teams = manager.searchAvailableTeams(incident);
        if (teams.isEmpty()) {
            System.out.println("No suitable team is available. The incident stays " + incident.getStatus() + ".");
            return;
        }
        System.out.println("Suitable teams (best match first):");
        for (int i = 0; i < teams.size(); i++) {
            System.out.println("  " + (i + 1) + ". " + teams.get(i));
        }
        int pick = askInt("Choose a team number (0 to cancel): ", 0, teams.size());
        if (pick == 0) {
            return;
        }
        coordinator.assignTeam(incident, teams.get(pick - 1));
        System.out.println("Team " + teams.get(pick - 1).getTeamId() + " assigned to " + incident.getIncidentId() + ".");
    }

    private static void updateStatus() throws RescueException {
        RescueIncident incident = manager.viewIncident(ask("\nIncident ID: "));
        System.out.println("Current status: " + incident.getStatus());
        List<IncidentStatus> options = IncidentManager.selectableStatuses();
        for (int i = 0; i < options.size(); i++) {
            System.out.println("  " + (i + 1) + ". " + options.get(i));
        }
        int pick = askInt("New status (0 to cancel): ", 0, options.size());
        if (pick == 0) {
            return;
        }
        coordinator.updateStatus(incident.getIncidentId(), options.get(pick - 1));
        System.out.println("Status updated to " + incident.getStatus() + ".");
    }

    // Use case Generate Rescue Report, with the optional extension Save Generated Report
    private static void generateReport() throws RescueException {
        String report = manager.generateReport();
        System.out.println("\n" + report);
        if (askYesNo("Save this report to a file? (yes/no): ")) {
            manager.saveReport(report);
            System.out.println("Report saved to data/rescue_report.txt");
        }
    }

    private static void concurrencyDemo() {
        System.out.println("\nSubmitting 7 reports to 3 worker threads (two are invalid on purpose)...");
        String[][] reports = {
                {"bird", "Owl", "injured", "Nugegoda Junction", "1", "yes", "3", "ladder"},
                {"mammal", "Monkey", "trapped", "Borella Flyover", "2", "yes", "4", "animal carrier"},
                {"reptile", "Python", "displaced", "Kottawa Road", "1", "no", "2", ""},
                {"fish", "Goldfish", "injured", "Pettah Market", "1", "no", "1", ""},
                {"bird", "Crow chick", "abandoned", "Maharagama Park", "3", "no", "1", ""},
                {"mammal", "Deer", "injured", "Highway Median", "1", "yes", "5", "rescue net"},
                {"bird", "Heron", "trapped", "", "1", "no", "2", ""}};
        IncidentProcessor processor = new IncidentProcessor(manager, 3);
        for (String[] r : reports) {
            Map<String, String> details = new HashMap<>();
            details.put("animalType", r[0]);
            details.put("species", r[1]);
            details.put("condition", r[2]);
            details.put("location", r[3]);
            details.put("numberOfAnimals", r[4]);
            details.put("immediateDanger", r[5]);
            details.put("environmentalRisk", r[6]);
            details.put("specialRequirements", r[7]);
            details.put("reporterName", "Demo Reporter");
            details.put("reporterContact", "0700000000");
            processor.submitReport(details);
        }
        processor.shutdown();                           // waits until every report has been processed
        System.out.println("All reports processed. Total incidents now: " + manager.getAllIncidents().size());
    }

    // ------------------------------------------------------------------ input helpers

    private static String ask(String prompt) {
        System.out.print(prompt);
        return INPUT.nextLine().trim();
    }

    private static String askNonEmpty(String prompt) {
        while (true) {
            String text = ask(prompt);
            if (!text.isEmpty()) {
                return text;
            }
            System.out.println("  This value is required.");
        }
    }

    // Keeps asking until the converter accepts the text; the converter throws IllegalArgumentException if it does not
    private static String askValid(String prompt, Function<String, String> converter) {
        while (true) {
            try {
                return converter.apply(ask(prompt));
            } catch (IllegalArgumentException e) {
                System.out.println("  " + e.getMessage());
            }
        }
    }

    private static int askInt(String prompt, int min, int max) {
        while (true) {
            try {
                int value = Integer.parseInt(ask(prompt));
                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // falls through to the message below
            }
            System.out.println("  Please enter a whole number from " + min + " to " + max + ".");
        }
    }

    private static boolean askYesNo(String prompt) {
        while (true) {
            String text = ask(prompt).toLowerCase();
            if (text.equals("yes") || text.equals("y")) return true;
            if (text.equals("no") || text.equals("n")) return false;
            System.out.println("  Please answer yes or no.");
        }
    }

    private static List<String> splitList(String text) {
        List<String> out = new ArrayList<>();
        for (String part : text.split(";")) {
            if (!part.trim().isEmpty()) {
                out.add(part.trim());
            }
        }
        return out;
    }

    // Sends log messages to data/rescue.log instead of the console
    private static void setupLogging() {
        Logger root = Logger.getLogger("");
        for (Handler handler : root.getHandlers()) {
            root.removeHandler(handler);
        }
        try {
            Files.createDirectories(Paths.get("data"));
            FileHandler fileHandler = new FileHandler("data/rescue.log", true);
            fileHandler.setFormatter(new SimpleFormatter());
            root.addHandler(fileHandler);
            root.setLevel(Level.INFO);
        } catch (Exception e) {
            root.setLevel(Level.OFF);
        }
    }
}
