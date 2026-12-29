package eu.pm.validation;

import java.util.List;

/**
 * Validates instances of one type. Validator libraries generate one per
 * annotated type and constraint (e.g. {@code PersonNotNullValidator}) and hand
 * them to the registry through their {@link ValidatorProvider}.
 *
 * @param <T> the validated type
 * @author silviu ilie
 **/
public interface ValidatorService<T> {

    /**
     * @return the errors found in {@code object}, empty if it is valid; a
     * read-only list (adding to it throws {@link UnsupportedOperationException}).
     * Implementations must not return a modifiable one
     */
    List<String> validate(T object);

    /**
     * @return the type this service validates; the registry matches it exactly
     */
    Class<T> type();

}
