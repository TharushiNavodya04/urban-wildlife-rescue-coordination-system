package rescue;

import java.util.ArrayList;
import java.util.List;

// Composition: an Animal is part of exactly one RescueIncident and has no meaning without it.

public class Animal {
    private final AnimalType animalType;
    private final String species;
    private final AnimalCondition condition;

    Animal(AnimalType animalType, String species, AnimalCondition condition) {
        if (animalType == null) {
            throw new IllegalArgumentException("Animal type must not be null");
        }
        if (condition == null) {
            throw new IllegalArgumentException("Animal condition must not be null");
        }
        this.animalType = animalType;
        this.species = (species == null || species.trim().isEmpty()) ? "Unknown" : species.trim();
        this.condition = condition;
    }


    public List<String> getRequiredSkills() {
        List<String> skills = new ArrayList<>();
        skills.add(animalType.name().toLowerCase() + " handling");
        if (condition == AnimalCondition.INJURED) {
            skills.add("first aid");
        } else if (condition == AnimalCondition.TRAPPED) {
            skills.add("trapped rescue");
        }
        return skills;
    }

    public AnimalType getAnimalType() { return animalType; }
    public String getSpecies() { return species; }
    public AnimalCondition getCondition() { return condition; }
}
