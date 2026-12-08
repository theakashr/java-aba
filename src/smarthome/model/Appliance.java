package smarthome.model;

/**
 * Abstract base class for all simulated smart home appliances.
 * Encapsulates identity, power rating, ON/OFF state, accumulated operating
 * duration, and simulated energy consumption.
 */
public abstract class Appliance implements Switchable {

    private final String id;
    private String name;
    private double powerRatingWatts;
    private ApplianceState state;
    private double operatingDurationSeconds;
    private double energyConsumptionKwh;
    private long lastTurnOnSimSeconds = -1L;
    private long lastTurnOffSimSeconds = -1L;

    protected Appliance(String id, String name, double powerRatingWatts) throws InvalidSettingException {
        if (id == null || id.trim().isEmpty()) {
            throw new InvalidSettingException("Appliance ID cannot be empty.");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidSettingException("Appliance name cannot be empty.");
        }
        if (powerRatingWatts <= 0.0) {
            throw new InvalidSettingException("Power rating must be greater than 0 watts.");
        }
        this.id = id.trim();
        this.name = name.trim();
        this.powerRatingWatts = powerRatingWatts;
        this.state = ApplianceState.OFF;
        this.operatingDurationSeconds = 0.0;
        this.energyConsumptionKwh = 0.0;
    }

    public String getId() {
        return id;
    }

    public synchronized String getName() {
        return name;
    }

    public synchronized void setName(String name) throws InvalidSettingException {
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidSettingException("Appliance name cannot be empty.");
        }
        this.name = name.trim();
    }

    public synchronized double getPowerRatingWatts() {
        return powerRatingWatts;
    }

    public synchronized void setPowerRatingWatts(double powerRatingWatts) throws InvalidSettingException {
        if (powerRatingWatts <= 0.0 || powerRatingWatts > 10000.0) {
            throw new InvalidSettingException("Power rating must be between 1 W and 10000 W.");
        }
        this.powerRatingWatts = powerRatingWatts;
    }

    public synchronized ApplianceState getState() {
        return state;
    }

    @Override
    public synchronized boolean isOn() {
        return state == ApplianceState.ON;
    }

    @Override
    public synchronized void turnOn() {
        turnOn(lastTurnOffSimSeconds >= 0 ? lastTurnOffSimSeconds : 0L);
    }

    public synchronized void turnOn(long simulationTimestampSeconds) {
        if (this.state != ApplianceState.ON) {
            this.state = ApplianceState.ON;
            this.lastTurnOnSimSeconds = simulationTimestampSeconds;
        }
    }

    @Override
    public synchronized void turnOff() {
        turnOff(lastTurnOnSimSeconds >= 0 ? lastTurnOnSimSeconds : 0L);
    }

    public synchronized void turnOff(long simulationTimestampSeconds) {
        if (this.state != ApplianceState.OFF) {
            this.state = ApplianceState.OFF;
            this.lastTurnOffSimSeconds = simulationTimestampSeconds;
        }
    }

    public synchronized long getLastTurnOnSimSeconds() {
        return lastTurnOnSimSeconds;
    }

    public synchronized long getLastTurnOffSimSeconds() {
        return lastTurnOffSimSeconds;
    }

    public synchronized double getOperatingDurationSeconds() {
        return operatingDurationSeconds;
    }

    public synchronized double getOperatingDurationHours() {
        return operatingDurationSeconds / 3600.0;
    }

    public synchronized double getEnergyConsumptionKwh() {
        return energyConsumptionKwh;
    }

    /**
     * Advances simulated operating time and accumulates simulated energy
     * using Energy (kWh) = Power (W) * Operating Time (hours) / 1000.
     * Does nothing if the appliance is OFF or deltaSeconds <= 0.
     */
    public synchronized void accumulateSimulationTime(double deltaSeconds) {
        if (state != ApplianceState.ON || deltaSeconds <= 0.0) {
            return;
        }
        double deltaHours = deltaSeconds / 3600.0;
        double activeWatts = getCurrentPowerWatts();
        this.operatingDurationSeconds += deltaSeconds;
        this.energyConsumptionKwh += EnergyMonitor.calculateEnergyKwh(activeWatts, deltaHours);
    }

    /**
     * Seeds initial simulated operating history for startup baseline without
     * altering future accumulation behavior.
     */
    public synchronized void seedSimulatedHistory(double durationSeconds, double wattsAtHistory) {
        if (durationSeconds > 0.0 && wattsAtHistory >= 0.0) {
            this.operatingDurationSeconds += durationSeconds;
            this.energyConsumptionKwh += EnergyMonitor.calculateEnergyKwh(wattsAtHistory, durationSeconds / 3600.0);
        }
    }

    /**
     * Restores previously persisted operating duration, energy total, and timestamps
     * without applying additional runtime accumulation.
     */
    public synchronized void restoreSimulatedUsage(double durationSeconds, double energyKwh,
                                                   long lastTurnOnSimSec, long lastTurnOffSimSec) {
        this.operatingDurationSeconds = Math.max(0.0, durationSeconds);
        this.energyConsumptionKwh = Math.max(0.0, energyKwh);
        this.lastTurnOnSimSeconds = lastTurnOnSimSec;
        this.lastTurnOffSimSeconds = lastTurnOffSimSec;
    }

    /**
     * Formats operating duration concisely (e.g. "1h 12m" or "24m 15s").
     */
    public synchronized String getFormattedOperatingDuration() {
        long totalSec = Math.round(operatingDurationSeconds);
        long hours = totalSec / 3600;
        long mins = (totalSec % 3600) / 60;
        long secs = totalSec % 60;
        if (hours > 0) {
            return String.format("%dh %02dm", hours, mins);
        }
        if (mins > 0) {
            return String.format("%dm %02ds", mins, secs);
        }
        return String.format("%ds", secs);
    }

    /**
     * Returns current active power consumption in watts (0 when OFF).
     */
    public abstract double getCurrentPowerWatts();

    /**
     * Returns human-readable appliance category name.
     */
    public abstract String getApplianceType();

    /**
     * Returns concise current status summary for dashboards and lists.
     */
    public abstract String getStatusSummary();
}
