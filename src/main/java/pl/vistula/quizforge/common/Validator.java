package pl.vistula.quizforge.common;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Small input validator. Collects all problems first, then throws one 400 error listing them,
 * so the user sees every invalid field at once.
 *
 * Usage: new Validator().required("title", title, 3, 150).throwIfInvalid();
 */
public class Validator {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final List<String> errors = new ArrayList<>();

    /** Text must be present and its trimmed length must be within [min, max]. */
    public Validator required(String field, String value, int min, int max) {
        if (value == null || value.isBlank()) {
            errors.add(field + " is required");
        } else {
            int len = value.trim().length();
            if (len < min || len > max) {
                errors.add(field + " must be between " + min + " and " + max + " characters");
            }
        }
        return this;
    }

    /** Text may be empty, but if present it must not be longer than max. */
    public Validator optional(String field, String value, int max) {
        if (value != null && value.trim().length() > max) {
            errors.add(field + " must be at most " + max + " characters");
        }
        return this;
    }

    public Validator email(String field, String value) {
        if (value == null || !EMAIL.matcher(value.trim()).matches()) {
            errors.add(field + " must be a valid e-mail address");
        }
        return this;
    }

    public Validator range(String field, Integer value, int min, int max) {
        if (value == null) {
            errors.add(field + " is required");
        } else if (value < min || value > max) {
            errors.add(field + " must be between " + min + " and " + max);
        }
        return this;
    }

    public Validator matches(String field, String value, String regex, String rule) {
        if (value == null || !value.trim().matches(regex)) {
            errors.add(field + " " + rule);
        }
        return this;
    }

    public Validator check(boolean condition, String message) {
        if (!condition) {
            errors.add(message);
        }
        return this;
    }

    public boolean isValid() { return errors.isEmpty(); }

    public List<String> errors() { return errors; }

    public void throwIfInvalid() {
        if (!errors.isEmpty()) {
            throw new ApiException(org.springframework.http.HttpStatus.BAD_REQUEST, "Validation failed", List.copyOf(errors));
        }
    }

    /** Trims a string, returning null for null/blank. */
    public static String clean(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
