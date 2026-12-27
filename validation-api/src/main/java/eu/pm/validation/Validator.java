package eu.pm.validation;

import java.util.List;

/**
 * One constraint's check on one value, e.g. "must not be null". Generated
 * validators call it once per annotated field.
 *
 * @author silviu ilie
 **/
public interface Validator {

    /**
     * @param object the field's value
     * @param name   the field's name, used in the error messages
     * @return the errors, empty if the value is valid
     */
    List<String> validate(Object object, String name);

}
