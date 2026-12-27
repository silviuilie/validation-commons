package eu.pm.validation.processor.fixture;

import eu.pm.validation.processor.ConstraintProcessor;

import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;

/** Processor of the {@link Filled} test constraint; only CharSequence, as notBlank. */
public class FilledProcessor extends ConstraintProcessor {

    public FilledProcessor() {
        super(Filled.class.getName(), "Filled", FilledValidatorService.class.getName(), BlankCheck.class.getName());
    }

    @Override
    protected Problem check(VariableElement parameter) {
        TypeMirror charSequence = processingEnv.getElementUtils().getTypeElement("java.lang.CharSequence").asType();
        if (!processingEnv.getTypeUtils().isAssignable(parameter.asType(), charSequence)) {
            return Problem.error("@Filled supports only CharSequence (e.g. String), not " + parameter.asType());
        }
        return null;
    }
}
