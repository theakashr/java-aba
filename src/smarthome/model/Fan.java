package smarthome.model;

/**
 * Simulated electric Fan appliance supporting speeds 1 through 5
 * and configurable power rating. Consumes zero simulated energy when OFF.
 */
public class Fan extends Appliance {

    public static final int MIN_SPEED = 1;
    public static final int MAX_SPEED = 5;

    private int speed = 3;

    public Fan(String id, String name) throws InvalidSettingException {
        this(id, name, getWattsForSpeed(3));
    }

    public Fan(String id, String name, double powerRatingWatts) throws InvalidSettingException {
        super(id, name, powerRatingWatts);
    }

    public synchronized int getSpeed() {
        return speed;
    }

    public synchronized void setSpeed(int speed) throws InvalidSettingException {
        if (speed < MIN_SPEED || speed > MAX_SPEED) {
            throw new InvalidSettingException(
                    "Fan speed must be between " + MIN_SPEED + " and " + MAX_SPEED
                            + " (received " + speed + "). Previous speed (" + this.speed + ") retained.");
        }
        this.speed = speed;
        setPowerRatingWatts(getWattsForSpeed(speed));
    }

    public static int getWattsForSpeed(int speed) {
        switch (speed) {
            case 1: return 20;
            case 2: return 35;
            case 3: return 50;
            case 4: return 65;
            case 5: return 80;
            default: return 50;
        }
    }

    @Override
    public synchronized double getCurrentPowerWatts() {
        return isOn() ? getPowerRatingWatts() : 0.0;
    }

    @Override
    public String getApplianceType() {
        return "Fan";
    }

    @Override
    public synchronized String getStatusSummary() {
        return String.format("%s • Speed %d • %.0f W", getState().getLabel(), speed, getCurrentPowerWatts());
    }
}
