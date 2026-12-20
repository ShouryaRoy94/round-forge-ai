package com.prepguard.interview.agent;

import jakarta.validation.Validator;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class StructuredOutputValidator {
    private final Validator validator;

    public StructuredOutputValidator(Validator validator) {
        this.validator = validator;
    }

    public <T> T requireValid(T output) {
        if (output == null) {
            throw new IllegalStateException("The model returned an empty structured response");
        }
        var violations = validator.validate(output);
        if (!violations.isEmpty()) {
            String details = violations.stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .collect(Collectors.joining("; "));
            throw new IllegalStateException("The model returned an invalid structured response: " + details);
        }
        return output;
    }
}
