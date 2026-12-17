package cems.services;

import lombok.Getter;

/** A business rule said no. Controllers show the message beside the named form field. */
@Getter
public class RuleViolation extends RuntimeException {
    private final String field;

    public RuleViolation(String field, String message) {
        super(message);
        this.field = field;
    }
}
