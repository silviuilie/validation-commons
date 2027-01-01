package eu.pm.validation.processor.fixture;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.concurrent.TimeUnit;

/** Test constraint with elements of every kind, like size (min, max) or pattern (regexp, flags). */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.SOURCE)
public @interface Limited {

    int min() default 0;

    /** between two others on purpose: it is not one of the values */
    String message() default "is limited";

    int max();

    String regexp() default ".*";

    TimeUnit unit() default TimeUnit.DAYS;

    Class<?> type() default Object.class;

    String[] names() default {};

    TimeUnit[] units() default {};

    Class<? extends Number>[] types() default {};

    byte b() default 1;

    short s() default 2;

    long l() default 3;

    float f() default 4;

    double d() default 5;

    char c() default 'c';

    boolean z() default true;
}
