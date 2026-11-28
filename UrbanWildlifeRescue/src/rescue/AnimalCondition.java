package rescue;

// Enumeration: the fixed list of conditions an animal can be found in.
// Using an enum means a wrong value such as "hurt" can never be stored by mistake.
public enum AnimalCondition {
    INJURED,
    TRAPPED,
    DISPLACED,
    ABANDONED;

    // Converts text typed by a user (or read from a CSV file) into an AnimalCondition.
    // Accepts "injured", "Injured", " INJURED " ...
    // Throws an unchecked IllegalArgumentException for an unknown value;
    // IncidentManager catches it and reports an INVALID_CONDITION error to the user.
    public static AnimalCondition fromString(String text) {
        if (text != null) {
            String key = text.trim().toUpperCase().replace(' ', '_').replace('-', '_');
            for (AnimalCondition condition : values()) {
                if (condition.name().equals(key)) {
                    return condition;
                }
            }
        }
        throw new IllegalArgumentException("Invalid animal condition: '" + text
                + "'. Valid values are INJURED, TRAPPED, DISPLACED, ABANDONED.");
    }
}
