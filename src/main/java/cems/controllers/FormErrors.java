package cems.controllers;

import cems.services.RuleViolation;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.validation.BindingResult;

/**
 * The shared form flow: validate, try the change, and on any problem show the same page again with the message
 * beside its field and everything typed still there (except passwords).
 */
final class FormErrors {
    private FormErrors() {
    }

    /** Runs the change if the form is valid. Returns true if the page must be shown again. */
    static boolean failed(BindingResult result, HttpServletResponse response, Runnable change) {
        if (!result.hasErrors()) {
            try {
                change.run();
                return false;
            } catch (RuleViolation e) {
                result.rejectValue(e.getField(), "rule", e.getMessage());
            }
        }
        response.setStatus(422);
        return true;
    }
}
