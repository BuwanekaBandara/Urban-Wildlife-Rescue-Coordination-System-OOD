package model;

import exceptions.InvalidIncidentDataException;

public class Reporter {
    private final String name;
    private final String contactDetails;

    public Reporter(String name, String contactDetails) throws InvalidIncidentDataException {
        if (contactDetails == null || contactDetails.trim().isEmpty()) {
            throw new InvalidIncidentDataException("Reporter contact details are required.");
        }
        this.name = (name == null || name.trim().isEmpty()) ? "Anonymous" : name.trim();
        this.contactDetails = contactDetails.trim();
    }

    public String getName() {
        return name;
    }

    public String getContactDetails() {
        return contactDetails;
    }

    @Override
    public String toString() {
        return name + " (" + contactDetails + ")";
    }
}
