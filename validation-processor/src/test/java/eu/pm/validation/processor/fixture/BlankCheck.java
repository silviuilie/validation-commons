package eu.pm.validation.processor.fixture;

import java.util.List;

/** The check of the {@link Filled} test constraint. */
public class BlankCheck {
    public List<String> validate(Object value, String name, String message) {
        return value == null || value.toString().isBlank() ? List.of(name + " " + message) : List.of();
    }
}
