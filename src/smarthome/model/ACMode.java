package smarthome.model;

/**
 * Supported operating modes for a smart Air Conditioner appliance.
 */
public enum ACMode {
    COOL("COOL"),
    HEAT("HEAT"),
    FAN("FAN"),
    AUTO("AUTO");

    private final String label;

    ACMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
