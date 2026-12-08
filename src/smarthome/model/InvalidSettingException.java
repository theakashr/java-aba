package smarthome.model;

/**
 * Exception thrown when an appliance setting or configuration value is invalid
 * or falls outside permitted operating bounds.
 */
public class InvalidSettingException extends Exception {

    private static final long serialVersionUID = 1L;

    public InvalidSettingException(String message) {
        super(message);
    }
}
