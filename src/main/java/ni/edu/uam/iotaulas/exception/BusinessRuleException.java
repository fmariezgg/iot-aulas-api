package ni.edu.uam.iotaulas.exception;

/**
 * A domain rule that cannot be expressed in the database was violated (wrong role, inactive user, bad status
 * transition...). Mapped to HTTP 400. The stable {@code code} lets clients show a translated message.
 */
public class BusinessRuleException extends RuntimeException {

    private final String code;

    public BusinessRuleException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
