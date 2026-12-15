# Urban Wildlife Rescue Coordination System

A console-based Java application that helps a wildlife rescue organisation record animal incidents, rank them by urgency, match them with suitable rescue teams and report on the results.

Built as coursework for the Object-Oriented Design module.

---

## Features

| Role | What they can do |
|------|------------------|
| **Reporter** (no login) | Report an incident (animal type, condition, location, number of animals, danger, contact details). The system assigns an ID and calculates a priority automatically. |
| **Rescue Team** (login with team ID) | View their own incidents, view all incidents, update the status of an incident assigned to their team. |
| **Rescue Coordinator** | View incidents, register new rescue teams, assign a team to an incident, update incident status, generate a rescue report and save it to a file, process a batch of reports concurrently. |

Key behaviour:

- **Priority assessment** (included in Report Incident): a score is calculated from the animal condition, immediate danger, number of animals and environmental risk, then classified as Critical, High, Medium or Low.
- **Team search** (included in Assign Rescue Team): teams are filtered by animal type, rescue skills, equipment, availability and workload, then ranked best match first. If no team is suitable the incident is set to *Pending Assignment*.
- **Status flow:** Reported → (Pending Assignment) → Assigned → In Progress → Completed.
- **Rescue report** (with the optional *Save Generated Report* extension): completed incidents, pending incidents and a count per priority level.
- **Concurrency:** a thread pool (`IncidentProcessor`) processes several reports at the same time; file access is synchronised.
- **Error handling:** a custom `RescueException` carries an error type and a user-friendly message; errors are shown to the user and written to a log file.

---

## Requirements

- Java **17 or later** (JDK)
- No external libraries

---

## Project structure

```
.
├── UrbanWildlifeRescue/
│   └── src/rescue/          Java source files (package "rescue")
├── data/
│   ├── incidents.csv        Sample incident data
│   └── teams.csv            Sample rescue team data
├── README.md
└── .gitignore
```

Main classes:

| Class | Purpose |
|-------|---------|
| `Main` | Console menus and user input |
| `RescueCoordinator`, `Reporter`, `TeamMember` (extend `Person`) | People in the system |
| `RescueIncident`, `RescueTeam`, `Animal` | Core domain classes |
| `IncidentManager` | Business logic for reporting, assigning, updating and reporting |
| `PriorityCalculator` (implements `IPriorityEvaluator`) | Priority score and level |
| `TeamMatcher` (implements `ITeamMatcher`) | Finds and ranks suitable teams |
| `FileManager` (implements `IDataStorage`) | Reads and writes the CSV, log and report files |
| `IncidentProcessor` | Concurrent processing of multiple reports |
| `RescueException` | Custom checked exception |
| `RescueTests` | Test program (prints PASS / FAIL for each test) |

---

### IntelliJ IDEA

1. Open the project root folder.
2. Mark `UrbanWildlifeRescue/src` as the **Sources Root** if it is not already.
3. Right-click `Main.java` and choose **Run 'Main.main()'**.
4. Make sure the run configuration's working directory is the project root so the `data` folder is found.

---

## Using the system

Main menu:

```
1. Report an incident
2. Rescue team login
3. Rescue coordinator login
0. Exit
```

Example flow:

1. Choose **1** and report an incident. Note the incident ID and priority shown.
2. Choose **3** (coordinator) then **Assign rescue team**. Enter the incident ID, pick a team from the ranked list.
3. Choose **2** (team login), enter the team ID (for example `T001`) and update the incident status.
4. Choose **3** then **Generate rescue report**, and answer *yes* to save it.

---

## Design notes

- **Use cases:** Report Incident, Assess Incident Priority (included), View Incident, Register Rescue Team, Assign Rescue Team, Search Available Teams (included), Update Incident Status, Generate Rescue Report, Save Generated Report (extension).
- **OOP principles used:** inheritance (`Person` and its subclasses), interfaces (`IPriorityEvaluator`, `ITeamMatcher`, `IDataStorage`), encapsulation, polymorphism and custom exception handling.
- Design diagrams (use case, activity, class and sequence diagrams) are in the coursework report.

---

## Author

Tharushi Navodya