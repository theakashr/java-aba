package smarthome.model;

import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Structured schedule definition for automating a Smart Home appliance.
 * Encapsulates validation, repeat patterns (Once, Daily, Weekdays),
 * completion state, and duplicate-execution tracking.
 */
public class Schedule {

    private final String id;
    private String name;
    private String applianceId;
    private ScheduleAction action;
    private int hour24;
    private int minute;
    private boolean enabled;
    private ScheduleRepeat repeat;
    private final EnumSet<DayOfWeek> weekdays;
    private String optionalNote;

    private boolean completed;
    private String lastExecutedDateKey;
    private final long createdAtMillis;
    private long updatedAtMillis;

    public Schedule(String id, String name, String applianceId, ScheduleAction action,
                    int hour24, int minute, ScheduleRepeat repeat,
                    Set<DayOfWeek> weekdays, boolean enabled) throws InvalidSettingException {
        this(id, name, applianceId, action, hour24, minute, repeat, weekdays, enabled, null);
    }

    public Schedule(String id, String name, String applianceId, ScheduleAction action,
                    int hour24, int minute, ScheduleRepeat repeat,
                    Set<DayOfWeek> weekdays, boolean enabled, String optionalNote) throws InvalidSettingException {
        if (id == null || id.trim().isEmpty()) {
            throw new InvalidSettingException("Schedule ID cannot be empty.");
        }
        this.id = id.trim();
        this.weekdays = EnumSet.noneOf(DayOfWeek.class);
        this.createdAtMillis = System.currentTimeMillis();
        applyValidatedSettings(name, applianceId, action, hour24, minute, repeat, weekdays, enabled, optionalNote);
    }

    public synchronized void update(String name, String applianceId, ScheduleAction action,
                                    int hour24, int minute, ScheduleRepeat repeat,
                                    Set<DayOfWeek> weekdays, boolean enabled, String optionalNote)
            throws InvalidSettingException {
        applyValidatedSettings(name, applianceId, action, hour24, minute, repeat, weekdays, enabled, optionalNote);
        // Reset completion/occurrence markers when schedule definition is edited
        this.completed = false;
        this.lastExecutedDateKey = null;
    }

    private void applyValidatedSettings(String name, String applianceId, ScheduleAction action,
                                        int hour24, int minute, ScheduleRepeat repeat,
                                        Set<DayOfWeek> weekdays, boolean enabled, String optionalNote)
            throws InvalidSettingException {
        if (name == null || name.trim().isEmpty()) {
            throw new InvalidSettingException("Schedule name cannot be empty.");
        }
        if (applianceId == null || applianceId.trim().isEmpty()) {
            throw new InvalidSettingException("Please select a valid target appliance.");
        }
        if (action == null) {
            throw new InvalidSettingException("Please select an action (Turn ON or Turn OFF).");
        }
        if (hour24 < 0 || hour24 > 23) {
            throw new InvalidSettingException("Scheduled hour must be between 0 and 23 (received: " + hour24 + ").");
        }
        if (minute < 0 || minute > 59) {
            throw new InvalidSettingException("Scheduled minute must be between 0 and 59 (received: " + minute + ").");
        }
        if (repeat == null) {
            throw new InvalidSettingException("Please select a valid repeat pattern.");
        }
        if (repeat == ScheduleRepeat.WEEKDAYS && (weekdays == null || weekdays.isEmpty())) {
            throw new InvalidSettingException("Please select at least one weekday for a Weekday schedule.");
        }

        this.name = name.trim();
        this.applianceId = applianceId.trim();
        this.action = action;
        this.hour24 = hour24;
        this.minute = minute;
        this.repeat = repeat;
        this.weekdays.clear();
        if (repeat == ScheduleRepeat.WEEKDAYS && weekdays != null) {
            this.weekdays.addAll(weekdays);
        }
        this.enabled = enabled;
        this.optionalNote = (optionalNote == null || optionalNote.trim().isEmpty()) ? null : optionalNote.trim();
        this.updatedAtMillis = System.currentTimeMillis();
    }

    /**
     * Checks whether this schedule should trigger on the given simulated calendar moment.
     */
    public synchronized boolean shouldTriggerAt(String dateKey, DayOfWeek dayOfWeek, int simHour24, int simMinute) {
        return diagnoseSkipReason(dateKey, dayOfWeek, simHour24, simMinute) == null;
    }

    /**
     * Returns null when the schedule matches and is eligible to execute at the specified
     * moment, or a human-readable skip reason explaining why it did not match.
     */
    public synchronized String diagnoseSkipReason(String dateKey, DayOfWeek dayOfWeek, int simHour24, int simMinute) {
        if (!enabled) {
            return "Schedule is disabled";
        }
        if (repeat == ScheduleRepeat.ONCE && completed) {
            return "ONCE schedule already completed";
        }
        if (this.hour24 != simHour24 || this.minute != simMinute) {
            return String.format("Time mismatch (scheduled %02d:%02d, clock %02d:%02d)",
                    this.hour24, this.minute, simHour24, simMinute);
        }
        if (dateKey != null && dateKey.equals(lastExecutedDateKey)) {
            return "Already executed on " + lastExecutedDateKey;
        }
        if (repeat == ScheduleRepeat.WEEKDAYS && !weekdays.contains(dayOfWeek)) {
            return "Weekday mismatch (current " + dayOfWeek + ", configured " + getRepeatSummary() + ")";
        }
        return null;
    }

    /**
     * Records execution for the given simulation date key.
     */
    public synchronized void markExecuted(String dateKey) {
        this.lastExecutedDateKey = dateKey;
        if (repeat == ScheduleRepeat.ONCE) {
            this.completed = true;
        }
        this.updatedAtMillis = System.currentTimeMillis();
    }

    public synchronized void resetCompletion() {
        this.completed = false;
        this.lastExecutedDateKey = null;
        this.updatedAtMillis = System.currentTimeMillis();
    }

    public synchronized void restoreExecutionMetadata(boolean completed, String lastExecutedDateKey) {
        this.completed = completed;
        this.lastExecutedDateKey = (lastExecutedDateKey == null || lastExecutedDateKey.trim().isEmpty())
                ? null : lastExecutedDateKey.trim();
    }

    public String getId() {
        return id;
    }

    public synchronized String getName() {
        return name;
    }

    public synchronized String getApplianceId() {
        return applianceId;
    }

    public synchronized ScheduleAction getAction() {
        return action;
    }

    public synchronized int getHour24() {
        return hour24;
    }

    public synchronized int getMinute() {
        return minute;
    }

    public synchronized boolean isEnabled() {
        return enabled;
    }

    public synchronized void setEnabled(boolean enabled) {
        this.enabled = enabled;
        this.updatedAtMillis = System.currentTimeMillis();
    }

    public synchronized ScheduleRepeat getRepeat() {
        return repeat;
    }

    public synchronized Set<DayOfWeek> getWeekdays() {
        return Collections.unmodifiableSet(EnumSet.copyOf(weekdays));
    }

    public synchronized boolean isCompleted() {
        return completed;
    }

    public synchronized String getLastExecutedDateKey() {
        return lastExecutedDateKey;
    }

    public synchronized String getOptionalNote() {
        return optionalNote;
    }

    public long getCreatedAtMillis() {
        return createdAtMillis;
    }

    public synchronized long getUpdatedAtMillis() {
        return updatedAtMillis;
    }

    public synchronized String getFormattedTime() {
        String amPm = hour24 >= 12 ? "PM" : "AM";
        int h12 = hour24 % 12;
        if (h12 == 0) {
            h12 = 12;
        }
        return String.format("%d:%02d %s", h12, minute, amPm);
    }

    public synchronized String getRepeatSummary() {
        if (repeat != ScheduleRepeat.WEEKDAYS) {
            return repeat.getLabel();
        }
        StringBuilder sb = new StringBuilder();
        for (DayOfWeek dow : DayOfWeek.values()) {
            if (weekdays.contains(dow)) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(dow.getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
            }
        }
        return sb.toString();
    }

    public synchronized String getStatusLabel() {
        if (repeat == ScheduleRepeat.ONCE && completed) {
            return "Completed";
        }
        return enabled ? "Active" : "Disabled";
    }

    public synchronized String getDashboardSubtitle() {
        String timePart = getFormattedTime();
        String base = (optionalNote != null)
                ? (optionalNote + " (" + timePart + ")")
                : (timePart + " • " + getRepeatSummary());
        if (repeat == ScheduleRepeat.ONCE && completed) {
            return base + " • Done";
        }
        return base;
    }
}
