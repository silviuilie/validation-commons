package eu.pm.validation.processor.fixture;

import eu.pm.validation.processor.ConstraintProcessor;

import javax.lang.model.element.VariableElement;

/** Processor of the {@link Checked} test constraint; warns on primitives, as notNull does. */
public class CheckedProcessor extends ConstraintProcessor {

    public CheckedProcessor() {
        super(Checked.class.getName(), "Checked", CheckedValidatorService.class.getName(), NullCheck.class.getName());
    }

    @Override
    protected Problem check(VariableElement parameter) {
        if (parameter.asType().getKind().isPrimitive()) {
            return Problem.warning("@Checked on " + parameter.asType() + " has no effect: a primitive is never null");
        }
        return null;
    }
}
