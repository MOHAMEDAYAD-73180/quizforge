package pl.vistula.quizforge.common;

import java.time.Instant;
import java.util.List;

/** JSON body of every error response. */
public record ApiError(Instant timestamp, int status, String error, String message, List<String> details, String path) {
}
