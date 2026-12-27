package eu.pm.validation.processor.fixture;

import java.util.List;

/** The check of the {@link Checked} test constraint. */
public class NullCheck {
    public List<String> validate(Object value, String name, String message) {
        return value == null ? List.of(name + " " + message) : List.of();
    }
}
