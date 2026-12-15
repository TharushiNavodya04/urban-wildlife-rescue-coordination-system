package rescue;

// Abstraction + generalization: Person holds what every person in the system has in common.
public abstract class Person {
    private final String name;
    private final String contactNumber;
    private final String email;

    protected Person(String name, String contactNumber, String email) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Name must not be empty");   // unchecked: programming mistake
        }
        this.name = name.trim();
        this.contactNumber = (contactNumber == null) ? "" : contactNumber.trim();
        this.email = (email == null) ? "" : email.trim();
    }

    // Polymorphism: each subclass gives its own role description
    public abstract String getRole();

    public String getContactDetails() {
        String mail = email.isEmpty() ? "Email is not entered" : email;
        return name + " (" + contactNumber + ", " + mail + ")";
    }

    public String getName() { return name; }
    public String getContactNumber() { return contactNumber; }
    public String getEmail() { return email; }
}
