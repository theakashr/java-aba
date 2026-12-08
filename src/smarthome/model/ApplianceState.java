package smarthome.model;

/**
 * Represents the binary operating state of a switchable smart home appliance.
 */
public enum ApplianceState {
    ON("ON"),
    OFF("OFF");

    private final String label;

    ApplianceState(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isOn() {
        return this == ON;
    }
}
