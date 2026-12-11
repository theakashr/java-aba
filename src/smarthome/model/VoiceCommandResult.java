package smarthome.model;

import smarthome.model.SmartHomeState.NavSection;

/**
 * Immutable result describing how a voice or text command was interpreted and executed.
 */
public class VoiceCommandResult {

    private final boolean recognized;
    private final String inputText;
    private final String feedback;
    private final String targetApplianceId;
    private final NavSection navigatedSection;

    public VoiceCommandResult(boolean recognized,
                              String inputText,
                              String feedback,
                              String targetApplianceId,
                              NavSection navigatedSection) {
        this.recognized = recognized;
        this.inputText = inputText != null ? inputText : "";
        this.feedback = feedback != null ? feedback : "";
        this.targetApplianceId = targetApplianceId;
        this.navigatedSection = navigatedSection;
    }

    public static VoiceCommandResult applianceAction(String inputText, String feedback, String applianceId) {
        return new VoiceCommandResult(true, inputText, feedback, applianceId, null);
    }

    public static VoiceCommandResult navigationAction(String inputText, String feedback, NavSection section) {
        return new VoiceCommandResult(true, inputText, feedback, null, section);
    }

    public static VoiceCommandResult globalAction(String inputText, String feedback) {
        return new VoiceCommandResult(true, inputText, feedback, null, null);
    }

    public static VoiceCommandResult unrecognized(String inputText, String feedback) {
        return new VoiceCommandResult(false, inputText, feedback, null, null);
    }

    public boolean isRecognized() {
        return recognized;
    }

    public String getInputText() {
        return inputText;
    }

    public String getFeedback() {
        return feedback;
    }

    public String getTargetApplianceId() {
        return targetApplianceId;
    }

    public NavSection getNavigatedSection() {
        return navigatedSection;
    }
}
