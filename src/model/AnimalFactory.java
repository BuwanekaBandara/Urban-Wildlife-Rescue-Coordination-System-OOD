package model;

import exceptions.InvalidAnimalTypeException;
import exceptions.InvalidCsvDataException;
import exceptions.RescueSystemException;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class AnimalFactory {
    public static final List<String> SUPPORTED_TYPES = Collections.unmodifiableList(Arrays.asList("Bird", "Mammal", "Reptile"));

    public static String normaliseType(String type) throws InvalidAnimalTypeException {
        if (type != null) {
            for (String supported : SUPPORTED_TYPES) {
                if (supported.equalsIgnoreCase(type.trim())) {
                    return supported;
                }
            }
        }
        throw new InvalidAnimalTypeException("Invalid animal type.Must be one of " + SUPPORTED_TYPES + ".");
    }

    public static Animal create(String type, String species, AnimalCondition condition, int count,List<String> specialRequirements, String attributes)
            throws RescueSystemException {
        String[] parts = (attributes == null || attributes.trim().isEmpty()) ? new String[0] : attributes.split(";", -1);
        String normalisedType = normaliseType(type);
        if (normalisedType.equals("Bird")) {
            return new Bird(species, condition, count, specialRequirements,
                    parseBoolean(parts, 0), parseDouble(parts, 1));
        } else if (normalisedType.equals("Mammal")) {
            return new Mammal(species, condition, count, specialRequirements,
                    parseBoolean(parts, 0), parseDouble(parts, 1));
        } else {
            return new Reptile(species, condition, count, specialRequirements, parseBoolean(parts, 0));
        }
    }

    private static boolean parseBoolean(String[] parts, int index) throws InvalidCsvDataException {
        if (index >= parts.length || parts[index].trim().isEmpty()) {
            return false;
        }
        String value = parts[index].trim();
        if (value.equalsIgnoreCase("true")) {
            return true;
        }
        if (value.equalsIgnoreCase("false")) {
            return false;
        }
        throw new InvalidCsvDataException("Expected true/false but found '" + value + "'.");
    }

    private static double parseDouble(String[] parts, int index) throws InvalidCsvDataException {
        if (index >= parts.length || parts[index].trim().isEmpty()) {
            return 0.0;
        }
        try {
            return Double.parseDouble(parts[index].trim());
        } catch (NumberFormatException e) {
            throw new InvalidCsvDataException("Expected a number but found '" + parts[index] + "'.");
        }
    }
}
