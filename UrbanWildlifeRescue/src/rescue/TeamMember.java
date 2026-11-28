package rescue;

import java.util.ArrayList;
import java.util.List;

// Generalization: a TeamMember is a kind of Person.
// Composition: a TeamMember belongs to exactly one RescueTeam. The constructor is
// package-private, so only classes in the rescue package (in practice RescueTeam) create one.
public class TeamMember extends Person {
    private final String memberId;
    private final List<String> skills;

    TeamMember(String name, String contactNumber, String email, String memberId, List<String> skills) {
        super(name, contactNumber, email);          // set the inherited attributes first
        if (memberId == null || memberId.trim().isEmpty()) {
            throw new IllegalArgumentException("Member ID must not be empty");
        }
        this.memberId = memberId.trim();
        this.skills = (skills == null) ? new ArrayList<>() : new ArrayList<>(skills);
    }

    public String getMemberId() { return memberId; }

    // Returns a copy, so no other class can change this member's skill list directly
    public List<String> getSkills() { return new ArrayList<>(skills); }

    // Polymorphism: overrides the abstract method of Person
    @Override
    public String getRole() {
        return "Rescue team member";
    }
}
