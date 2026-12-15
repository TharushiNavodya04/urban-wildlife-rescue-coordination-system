package rescue;

// Interface (realization): anything that can score and classify the priority of an incident.
public interface IPriorityEvaluator {

    int calculateScore(RescueIncident incident) throws RescueException;

    PriorityLevel classify(int score) throws RescueException;
}
