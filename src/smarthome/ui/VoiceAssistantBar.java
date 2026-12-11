package smarthome.ui;

import smarthome.model.VoiceCommandResult;
import smarthome.ui.components.GradientButton;
import smarthome.ui.components.RoundedPanel;
import smarthome.voice.VoiceControlService;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.geom.Arc2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Frosted Voice Assistant control bar (default name: Nova) supporting continuous Windows speech recognition,
 * runtime assistant renaming, wake-word filtering, typed commands, and spoken TTS replies.
 */
public class VoiceAssistantBar extends RoundedPanel {

    private final VoiceControlService voiceService;
    private final GradientButton micButton;
    private final JTextField commandField;
    private final JLabel statusLabel;
    private final JCheckBox wakeWordCheck;
    private final JCheckBox speakReplyCheck;

    public VoiceAssistantBar(final VoiceControlService voiceService) {
        super(16);
        this.voiceService = voiceService;
        setLayout(new BorderLayout(10, 0));
        setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        setShadowSize(4);
        setGradientColors(new Color(255, 255, 255, 246), new Color(240, 247, 255, 242));
        setPreferredSize(new Dimension(0, 44));
        setMinimumSize(new Dimension(420, 40));

        // Left: Assistant Mic Toggle Button
        micButton = new GradientButton(
                formatMicLabel(voiceService.getAssistantName(), voiceService.isListening()),
                voiceService.isListening() ? GradientButton.Style.SUBTLE_PILL : GradientButton.Style.PRIMARY_BLUE,
                new GradientButton.IconPainter() {
                    @Override
                    public void paint(Graphics2D g2, int x, int y, int size, Color color) {
                        drawMicIcon(g2, x, y, size, color);
                    }
                });
        micButton.setPreferredSize(new Dimension(114, 30));
        micButton.setToolTipText("Toggle microphone (e.g. \"Nova, turn on the light\", \"who are you\")");
        micButton.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                voiceService.toggleListening();
            }
        });

        // Center: Text command box + Run button + live status
        JPanel centerPanel = new JPanel(new BorderLayout(8, 0));
        centerPanel.setOpaque(false);

        commandField = new JTextField();
        commandField.setFont(Theme.regular(12.2f));
        commandField.setForeground(Theme.TEXT_PRIMARY);
        commandField.setBackground(Color.WHITE);
        commandField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.CARD_BORDER, 1, true),
                BorderFactory.createEmptyBorder(4, 10, 4, 10)));
        commandField.setToolTipText("Try: \"Nova turn on the light\", \"turn off the fan\", \"who are you\"");
        commandField.setPreferredSize(new Dimension(205, 30));
        commandField.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                submitTextCommand();
            }
        });

        GradientButton runBtn = new GradientButton("Run", GradientButton.Style.OUTLINE_WHITE);
        runBtn.setPreferredSize(new Dimension(54, 30));
        runBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                submitTextCommand();
            }
        });

        JPanel inputGroup = new JPanel(new BorderLayout(6, 0));
        inputGroup.setOpaque(false);
        inputGroup.add(commandField, BorderLayout.CENTER);
        inputGroup.add(runBtn, BorderLayout.EAST);

        statusLabel = new JLabel(voiceService.getLastStatus());
        statusLabel.setFont(Theme.regular(11.4f));
        statusLabel.setForeground(Theme.TEXT_SECONDARY);

        centerPanel.add(inputGroup, BorderLayout.WEST);
        centerPanel.add(statusLabel, BorderLayout.CENTER);

        // Right: Rename button + Wake-word requirement + Voice Reply toggles
        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 2));
        rightPanel.setOpaque(false);

        GradientButton renameBtn = new GradientButton("Rename", GradientButton.Style.OUTLINE_WHITE);
        renameBtn.setPreferredSize(new Dimension(68, 28));
        renameBtn.setToolTipText("Change assistant wake name (currently " + voiceService.getAssistantName() + ")");
        renameBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String input = (String) JOptionPane.showInputDialog(
                        VoiceAssistantBar.this,
                        "Enter your assistant's name (e.g. Nova, Friday, Aria, Orion):",
                        "Rename Voice Assistant",
                        JOptionPane.PLAIN_MESSAGE,
                        null,
                        null,
                        voiceService.getAssistantName());
                if (input != null && !input.trim().isEmpty()) {
                    voiceService.setAssistantName(input.trim());
                    refreshAssistantLabels();
                }
            }
        });

        wakeWordCheck = new JCheckBox("Only '" + voiceService.getAssistantName() + "'", voiceService.isRequireWakeWord());
        wakeWordCheck.setOpaque(false);
        wakeWordCheck.setFocusPainted(false);
        wakeWordCheck.setFont(Theme.regular(11.2f));
        wakeWordCheck.setForeground(Theme.TEXT_SECONDARY);
        wakeWordCheck.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        wakeWordCheck.setToolTipText("When checked, commands only run if prefixed with your assistant's name");
        wakeWordCheck.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                voiceService.setRequireWakeWord(wakeWordCheck.isSelected());
            }
        });

        speakReplyCheck = new JCheckBox("Voice Reply", voiceService.isVoiceReplyEnabled());
        speakReplyCheck.setOpaque(false);
        speakReplyCheck.setFocusPainted(false);
        speakReplyCheck.setFont(Theme.regular(11.2f));
        speakReplyCheck.setForeground(Theme.TEXT_SECONDARY);
        speakReplyCheck.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        speakReplyCheck.setToolTipText("Speak assistant confirmation aloud");
        speakReplyCheck.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                voiceService.setVoiceReplyEnabled(speakReplyCheck.isSelected());
            }
        });

        rightPanel.add(renameBtn);
        rightPanel.add(wakeWordCheck);
        rightPanel.add(speakReplyCheck);

        add(micButton, BorderLayout.WEST);
        add(centerPanel, BorderLayout.CENTER);
        add(rightPanel, BorderLayout.EAST);

        voiceService.addListener(new VoiceControlService.VoiceListener() {
            @Override
            public void onListeningChanged(boolean listening) {
                refreshAssistantLabels();
            }

            @Override
            public void onStatusUpdated(String statusText, boolean error) {
                statusLabel.setText(statusText);
                statusLabel.setForeground(error ? new Color(185, 28, 28) : Theme.GREEN_DARK);
                refreshAssistantLabels();
            }

            @Override
            public void onCommandProcessed(VoiceCommandResult result) {
                refreshAssistantLabels();
            }
        });
    }

    private void refreshAssistantLabels() {
        String name = voiceService.getAssistantName();
        boolean listening = voiceService.isListening();
        micButton.setText(formatMicLabel(name, listening));
        micButton.setButtonStyle(listening ? GradientButton.Style.SUBTLE_PILL : GradientButton.Style.PRIMARY_BLUE);
        micButton.repaint();
        wakeWordCheck.setText("Only '" + name + "'");
        wakeWordCheck.setSelected(voiceService.isRequireWakeWord());
        speakReplyCheck.setSelected(voiceService.isVoiceReplyEnabled());
    }

    private static String formatMicLabel(String name, boolean listening) {
        String clean = (name == null || name.trim().isEmpty()) ? "Nova" : name.trim();
        if (clean.length() > 8) {
            clean = clean.substring(0, 8);
        }
        return listening ? (clean + " On") : (clean + " Mic");
    }

    private void submitTextCommand() {
        String text = commandField.getText();
        if (text == null || text.trim().isEmpty()) {
            voiceService.executeCommand("who are you");
            return;
        }
        voiceService.executeCommand(text);
        commandField.setText("");
    }

    private static void drawMicIcon(Graphics2D g2, int x, int y, int size, Color color) {
        Graphics2D g = (Graphics2D) g2.create();
        Theme.applyQualityHints(g);
        g.setColor(color);
        double s = size;
        g.fill(new RoundRectangle2D.Double(x + s * 0.34, y + s * 0.10, s * 0.32, s * 0.48, s * 0.30, s * 0.30));
        g.setStroke(new BasicStroke((float) Math.max(1.3, s * 0.11), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Arc2D.Double(x + s * 0.22, y + s * 0.28, s * 0.56, s * 0.44, 180, 180, Arc2D.OPEN));
        g.draw(new Line2D.Double(x + s * 0.50, y + s * 0.72, x + s * 0.50, y + s * 0.88));
        g.draw(new Line2D.Double(x + s * 0.34, y + s * 0.88, x + s * 0.66, y + s * 0.88));
        g.dispose();
    }
}
