package eu.pm.validation.processor.fixture;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** The check of the {@link Limited} test constraint: always an error, listing the values it was created with. */
public class LimitCheck {

    private final String values;

    public LimitCheck(int min, int max, String regexp, TimeUnit unit, Class<?> type, String[] names, TimeUnit[] units,
                      Class<? extends Number>[] types, byte b, short s, long l, float f, double d, char c, boolean z) {
        values = Arrays.deepToString(new Object[]{min, max, regexp, unit, type.getName(), names, units,
                Arrays.stream(types).map(Class::getName).toArray(), b, s, l, f, d, c, z});
    }

    public List<String> validate(Object value, String name, String message) {
        return List.of(name + " " + message + " " + values);
    }
}
