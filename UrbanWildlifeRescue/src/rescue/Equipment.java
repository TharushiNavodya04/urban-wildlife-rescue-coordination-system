package rescue;

// Aggregation: a piece of rescue equipment that a RescueTeam owns.
// It is created outside the team and passed in with RescueTeam.addEquipment(...), so it can exist on its own.
public class Equipment {
    private final String equipmentId;
    private final String name;
    private boolean inGoodCondition;

    public Equipment(String equipmentId, String name, boolean inGoodCondition) {
        this.equipmentId = equipmentId;
        this.name = (name == null) ? "" : name.trim();
        this.inGoodCondition = inGoodCondition;
    }

    // True if this item is usable and is what the requirement asks for (for example "ladder")
    public boolean matches(String requirement) {
        return inGoodCondition && requirement != null && name.equalsIgnoreCase(requirement.trim());
    }

    public String getEquipmentId() { return equipmentId; }
    public String getName() { return name; }
    public boolean isInGoodCondition() { return inGoodCondition; }
    public void setInGoodCondition(boolean inGoodCondition) { this.inGoodCondition = inGoodCondition; }
}
