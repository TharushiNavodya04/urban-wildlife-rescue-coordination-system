package rescue;

// Enumeration: the fixed list of conditions an animal can be found in.
public enum AnimalCondition {
    INJURED,
    TRAPPED,
    DISPLACED,
    ABANDONED;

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
