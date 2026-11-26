package rescue;

import java.util.EnumSet;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        Equipment net = new Equipment("EQ1", "Rescue net");
        Equipment carrier = new Equipment("EQ2", "Animal carrier");

        RescueTeam team = new RescueTeam(
                "T1",
                List.of("Bird handling", "Climbing"),
                EnumSet.of(AnimalType.BIRD, AnimalType.MAMMAL),
                List.of(net, carrier),
                2);

        RescueIncident incident = new RescueIncident("INC-001", "Galle Road, Colombo", 1, true, List.of(net));
        incident.setPriority(8, PriorityLevel.CRITICAL);

        System.out.println(incident);
        System.out.println(team);

        incident.assignTeam(team);
        System.out.println(incident);
        System.out.println(team);

        incident.updateStatus(IncidentStatus.IN_PROGRESS);
        incident.updateStatus(IncidentStatus.COMPLETED);
        System.out.println(incident);
        System.out.println(team);
    }
}
