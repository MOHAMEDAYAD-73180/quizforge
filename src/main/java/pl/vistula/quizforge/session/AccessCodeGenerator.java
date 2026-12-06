package pl.vistula.quizforge.session;

import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/** Random 6-character codes without look-alike characters (no 0/O, 1/I/L). */
@Component
public class AccessCodeGenerator {

    static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    static final int LENGTH = 6;

    private final SecureRandom random = new SecureRandom();

    public String next() {
        StringBuilder sb = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
