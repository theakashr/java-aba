package smarthome.model;

/**
 * Contract for smart home appliances that can be switched ON and OFF.
 */
public interface Switchable {

    void turnOn();

    void turnOff();

    boolean isOn();
}
