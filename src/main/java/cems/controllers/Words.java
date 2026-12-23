package cems.controllers;

import org.springframework.stereotype.Component;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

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

    private static final DateTimeFormatter ZONE = DateTimeFormatter.ofPattern("zzz", Locale.ENGLISH);

    /** The short name of the server's time zone, in which every clock time is stored and shown, such as "IST". */
    public String zone() {
        return ZONE.format(ZonedDateTime.now());
    }
}
