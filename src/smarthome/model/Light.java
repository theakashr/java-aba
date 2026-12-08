package smarthome.model;

/**
 * Simulated smart LED Light appliance with configurable power rating.
 */
public class Light extends Appliance {

    public static final double DEFAULT_WATTS = 10.0;

    public Light(String id, String name) throws InvalidSettingException {
        this(id, name, DEFAULT_WATTS);
    }

    public Light(String id, String name, double powerRatingWatts) throws InvalidSettingException {
        super(id, name, powerRatingWatts);
    }

    @Override
    public synchronized double getCurrentPowerWatts() {
        return isOn() ? getPowerRatingWatts() : 0.0;
    }

    @Override
    public String getApplianceType() {
        return "Light";
    }

    @Override
    public synchronized String getStatusSummary() {
        return String.format("%s • %.0f W", getState().getLabel(), getCurrentPowerWatts());
    }
}
