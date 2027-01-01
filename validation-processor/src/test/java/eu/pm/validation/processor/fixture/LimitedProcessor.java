package eu.pm.validation.processor.fixture;

import eu.pm.validation.processor.ConstraintProcessor;

import javax.lang.model.element.VariableElement;

/** Processor of the {@link Limited} test constraint; rejects values that make no sense, as size or pattern would. */
public class LimitedProcessor extends ConstraintProcessor {

    public LimitedProcessor() {
        super(Limited.class.getName(), "Limited", LimitedValidatorService.class.getName(), LimitCheck.class.getName());
    }

    @Override
    protected Problem check(VariableElement parameter) {
        Limited limited = parameter.getAnnotation(Limited.class);
        return limited.min() > limited.max()
                ? Problem.error("@Limited min " + limited.min() + " is greater than max " + limited.max())
                : null;
    }
}
