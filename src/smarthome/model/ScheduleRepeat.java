package smarthome.model;

/**
 * Supported recurrence patterns for automated appliance schedules.
 */
public enum ScheduleRepeat {
    ONCE("Once"),
    DAILY("Every Day"),
    WEEKDAYS("Weekdays");

    private final String label;

    ScheduleRepeat(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
