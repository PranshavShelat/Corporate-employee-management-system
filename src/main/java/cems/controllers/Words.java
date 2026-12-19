package cems.controllers;

import org.springframework.stereotype.Component;

/** Wording helpers for the templates, used as ${@words...}. */
@Component("words")
public class Words {
    /** "day" or "days" to follow this number. */
    public String dayWord(int n) {
        return n == 1 ? "day" : "days";
    }

    /** "1 day", "3 days". */
    public String days(int n) {
        return n + " " + dayWord(n);
    }
}
