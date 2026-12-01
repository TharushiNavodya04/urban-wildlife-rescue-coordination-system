package rescue;

public enum AnimalType {
    BIRD,
    REPTILE,
    MAMMAL;

    public static AnimalType fromString(String text) {
        if (text != null) {
            String t = text.trim();
            for (AnimalType type : values()) {
                if (type.name().equalsIgnoreCase(t)) {
                    return type;
                }
            }
        }
        throw new IllegalArgumentException("Invalid animal type '" + text + "'. Allowed types: bird, reptile, mammal.");
    }
}
