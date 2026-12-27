package eu.pm.validation.processor.fixture;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Second test constraint, like notBlank's: the value must contain non-whitespace. */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.SOURCE)
public @interface Filled {
    String message() default "must not be blank";
}
