package rescue;

import java.util.HashMap;
import java.util.Map;

// Realization: PriorityCalculator implements IPriorityEvaluator.
// The priority score uses the four factors named in the scenario:
//   animal condition + immediate danger + number of animals + location/environmental risk
public class PriorityCalculator implements IPriorityEvaluator {
    // The weights are kept in one place so the scoring rule is easy to read and to change
    private final Map<String, Integer> weights = new HashMap<>();

    public PriorityCalculator() {
        weights.put("INJURED", 30);
        weights.put("TRAPPED", 25);
        weights.put("ABANDONED", 15);
        weights.put("DISPLACED", 10);
        weights.put("DANGER", 30);               // added when there is immediate danger
        weights.put("PER_ANIMAL", 2);            // for each animal ...
        weights.put("MAX_COUNTED_ANIMALS", 10);  // ... but at most 10 animals are counted
        weights.put("RISK", 4);                  // multiplied by the environmental risk (1 to 5)
    }

    // Polymorphism: this is the version of calculateScore that IncidentManager runs
    @Override
    public int calculateScore(RescueIncident incident) throws RescueException {
        if (incident == null) {
            throw new RescueException("Cannot calculate the priority of a missing incident.",
                    RescueException.INVALID_PRIORITY);
        }
        int score = weights.get(incident.getAnimal().getCondition().name());
        if (incident.isImmediateDanger()) {
            score += weights.get("DANGER");
        }
        int counted = Math.min(incident.getNumberOfAnimals(), weights.get("MAX_COUNTED_ANIMALS"));
        score += counted * weights.get("PER_ANIMAL");
        score += incident.getEnvironmentalRisk() * weights.get("RISK");
        return score;
    }

    // 80 or more = CRITICAL, 55 to 79 = HIGH, 30 to 54 = MEDIUM, below 30 = LOW
    @Override
    public PriorityLevel classify(int score) throws RescueException {
        if (score < 0) {
            throw new RescueException("A priority score cannot be negative: " + score, RescueException.INVALID_PRIORITY);
        }
        if (score >= 80) {
            return PriorityLevel.CRITICAL;
        } else if (score >= 55) {
            return PriorityLevel.HIGH;
        } else if (score >= 30) {
            return PriorityLevel.MEDIUM;
        }
        return PriorityLevel.LOW;
    }
}
