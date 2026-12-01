package rescue;

// Interface (realization): anything that can score and classify the priority of an incident.
// IncidentManager only knows this type, so the scoring rule can be changed without touching it.
public interface IPriorityEvaluator {

    // Calculates a priority score (a higher score means more urgent)
    int calculateScore(RescueIncident incident) throws RescueException;

    // Turns a score into CRITICAL, HIGH, MEDIUM or LOW
    PriorityLevel classify(int score) throws RescueException;
}
