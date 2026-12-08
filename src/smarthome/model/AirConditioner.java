package smarthome.model;

/**
 * Simulated smart Air Conditioner appliance supporting temperatures 16°C–30°C
 * and COOL, HEAT, FAN, and AUTO operating modes.
 */
public class AirConditioner extends Appliance {

    public static final int MIN_TEMPERATURE_C = 16;
    public static final int MAX_TEMPERATURE_C = 30;

    private int temperatureC = 24;
    private ACMode mode = ACMode.COOL;

    public AirConditioner(String id, String name) throws InvalidSettingException {
        super(id, name, 1200.0);
    }

    public synchronized int getTemperatureC() {
        return temperatureC;
    }

    public synchronized void setTemperatureC(int temperatureC) throws InvalidSettingException {
        if (temperatureC < MIN_TEMPERATURE_C || temperatureC > MAX_TEMPERATURE_C) {
            throw new InvalidSettingException(
                    "AC temperature must be between " + MIN_TEMPERATURE_C + "°C and "
                            + MAX_TEMPERATURE_C + "°C (requested " + temperatureC
                            + "°C). Previous temperature (" + this.temperatureC + "°C) retained.");
        }
        this.temperatureC = temperatureC;
        updateRatedPower();
    }

    public synchronized ACMode getMode() {
        return mode;
    }

    public synchronized void setMode(ACMode mode) throws InvalidSettingException {
        if (mode == null) {
            throw new InvalidSettingException("AC mode cannot be null.");
        }
        this.mode = mode;
        updateRatedPower();
    }

    private void updateRatedPower() {
        double simulatedWatts = computeSimulatedWatts(mode, temperatureC);
        try {
            setPowerRatingWatts(simulatedWatts);
        } catch (InvalidSettingException ignored) {
            // Internal simulation values are guaranteed within valid bounds
        }
    }

    public static double computeSimulatedWatts(ACMode mode, int temperatureC) {
        if (mode == ACMode.FAN) {
            return 140.0;
        }
        if (mode == ACMode.COOL) {
            int delta = Math.max(0, 26 - temperatureC);
            return 1100.0 + delta * 50.0; // 24°C -> 1200 W
        }
        if (mode == ACMode.HEAT) {
            int delta = Math.max(0, temperatureC - 22);
            return 1250.0 + delta * 40.0;
        }
        // AUTO mode
        return 950.0 + Math.abs(24 - temperatureC) * 25.0;
    }

    @Override
    public synchronized double getCurrentPowerWatts() {
        return isOn() ? getPowerRatingWatts() : 0.0;
    }

    @Override
    public String getApplianceType() {
        return "Air Conditioner";
    }

    @Override
    public synchronized String getStatusSummary() {
        return String.format("%s • %d °C • %s • %.0f W",
                getState().getLabel(), temperatureC, mode.getLabel(), getCurrentPowerWatts());
    }
}
