package smarthome.model;

/**
 * Action to execute on a target smart home appliance when a schedule triggers.
 */
public enum ScheduleAction {
    ON("Turn ON"),
    OFF("Turn OFF");

    private final String label;

    ScheduleAction(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
