package cems.services;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import lombok.Getter;

/**
 * A business rule said no. Controllers show the message beside the named form field. One violation can name several
 * fields, so a form shows every problem at once; field and message are then the first of them.
 */
@Getter
public class RuleViolation extends RuntimeException {
    private final String field;
    /** Every field with its message, in form order. */
    private final Map<String, String> problems;

    public RuleViolation(String field, String message) {
        this(Map.of(field, message));
    }

    public RuleViolation(Map<String, String> problems) {
        super(problems.values().iterator().next());
        this.problems = Collections.unmodifiableMap(new LinkedHashMap<>(problems));
        this.field = problems.keySet().iterator().next();
    }
}
