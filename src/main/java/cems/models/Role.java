package cems.models;

public enum Role {
    EMPLOYEE("Employee"),
    MANAGER("Manager"),
    ADMIN("Administrator");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
