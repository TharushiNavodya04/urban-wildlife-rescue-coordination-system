package rescue;

import java.util.ArrayList;
import java.util.List;

// Generalization: a TeamMember is a kind of Person.
// Composition: a TeamMember belongs to exactly one RescueTeam. The constructor is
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

    public List<String> getSkills() { return new ArrayList<>(skills); }

    @Override
    public String getRole() {
        return "Rescue team member";
    }
}
