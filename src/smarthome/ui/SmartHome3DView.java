package smarthome.ui;

import smarthome.model.AirConditioner;
import smarthome.model.Fan;
import smarthome.model.SmartHomeState;
import smarthome.model.VoiceCommandResult;
import smarthome.ui.SmartHome3DPanel.CameraPreset;
import smarthome.ui.SmartHome3DPanel.LightingMode;
import smarthome.ui.components.GradientButton;
import smarthome.ui.components.RoundedPanel;
import smarthome.voice.VoiceControlService;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

/**
 * Full 3D Smart Home interactive screen combining the architectural 3D viewport,
 * smooth camera presets, 360-degree Tour, Day/Night lighting toggle, device controls,
 * and the Jarvis Voice Assistant bar.
 */
public class SmartHome3DView extends JPanel {

    private final SmartHome3DPanel canvas3D;

    public SmartHome3DView(final SmartHomeState state, final VoiceControlService voiceService) {
        setOpaque(false);
        setLayout(new BorderLayout(0, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 14, 10, 14));

        // Top Header + Camera + Atmosphere Controls
        RoundedPanel headerCard = new RoundedPanel(18);
        headerCard.setLayout(new BorderLayout(12, 0));
        headerCard.setBorder(BorderFactory.createEmptyBorder(9, 14, 9, 14));
        headerCard.setShadowSize(5);

        JPanel titleBox = new JPanel(new BorderLayout(0, 2));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("3D Architectural Smart Home");
        title.setFont(Theme.bold(16.5f));
        title.setForeground(Theme.TEXT_PRIMARY);
        JLabel subtitle = new JLabel("Left-drag: Orbit • Right-drag: Pan • Scroll: Zoom • Click 3D device or say \"Nova...\"");
        subtitle.setFont(Theme.regular(11.3f));
        subtitle.setForeground(Theme.TEXT_SECONDARY);
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(subtitle, BorderLayout.SOUTH);

        JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 2));
        rightControls.setOpaque(false);

        final JLabel telemetryPill = new JLabel();
        telemetryPill.setFont(Theme.bold(11.8f));
        telemetryPill.setForeground(Theme.PRIMARY_BLUE_DARK);
        telemetryPill.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 6));
        rightControls.add(telemetryPill);

        canvas3D = new SmartHome3DPanel(state);

        // Lighting cycle button (Auto -> Night -> Day)
        final GradientButton lightModeBtn = new GradientButton("Light: Auto", GradientButton.Style.OUTLINE_WHITE);
        lightModeBtn.setPreferredSize(new Dimension(96, 30));
        lightModeBtn.setToolTipText("Switch 3D room lighting between Auto, Night, and Day");
        lightModeBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                LightingMode cur = canvas3D.getLightingMode();
                LightingMode next = cur == LightingMode.AUTO ? LightingMode.NIGHT
                        : (cur == LightingMode.NIGHT ? LightingMode.DAY : LightingMode.AUTO);
                canvas3D.setLightingMode(next);
                lightModeBtn.setText("Light: " + next.getLabel());
            }
        });
        rightControls.add(lightModeBtn);

        // 360 Tour toggle button
        final GradientButton tourBtn = new GradientButton("360° Tour", GradientButton.Style.OUTLINE_WHITE);
        tourBtn.setPreferredSize(new Dimension(88, 30));
        tourBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                boolean next = !canvas3D.isAutoTourEnabled();
                canvas3D.setAutoTourEnabled(next);
                tourBtn.setButtonStyle(next ? GradientButton.Style.PRIMARY_BLUE : GradientButton.Style.OUTLINE_WHITE);
            }
        });
        rightControls.add(tourBtn);

        for (final CameraPreset preset : CameraPreset.values()) {
            GradientButton camBtn = new GradientButton(preset.getLabel(), GradientButton.Style.OUTLINE_WHITE);
            camBtn.setPreferredSize(new Dimension(88, 30));
            camBtn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    canvas3D.setCameraPreset(preset);
                }
            });
            rightControls.add(camBtn);
        }

        headerCard.add(titleBox, BorderLayout.WEST);
        headerCard.add(rightControls, BorderLayout.EAST);

        // Center 3D Viewport + Interactive Quick Control Dock
        RoundedPanel viewportCard = new RoundedPanel(20);
        viewportCard.setLayout(new BorderLayout(0, 8));
        viewportCard.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        viewportCard.setShadowSize(6);

        viewportCard.add(canvas3D, BorderLayout.CENTER);

        JPanel quickToggleBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 2));
        quickToggleBar.setOpaque(false);

        final GradientButton light1Btn = new GradientButton("Light 1", GradientButton.Style.OUTLINE_WHITE);
        light1Btn.setPreferredSize(new Dimension(112, 30));
        light1Btn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.setLight1On(!state.isLight1On());
            }
        });

        final GradientButton light2Btn = new GradientButton("Light 2", GradientButton.Style.OUTLINE_WHITE);
        light2Btn.setPreferredSize(new Dimension(112, 30));
        light2Btn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.setLight2On(!state.isLight2On());
            }
        });

        final GradientButton fanDownBtn = new GradientButton("Fan -", GradientButton.Style.OUTLINE_WHITE);
        fanDownBtn.setPreferredSize(new Dimension(56, 30));
        fanDownBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.trySetFanSpeed(SmartHome3DView.this, Math.max(Fan.MIN_SPEED, state.getFanSpeed() - 1));
            }
        });

        final GradientButton fanBtn = new GradientButton("Fan", GradientButton.Style.OUTLINE_WHITE);
        fanBtn.setPreferredSize(new Dimension(116, 30));
        fanBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.setFanOn(!state.isFanOn());
            }
        });

        final GradientButton fanUpBtn = new GradientButton("Fan +", GradientButton.Style.OUTLINE_WHITE);
        fanUpBtn.setPreferredSize(new Dimension(56, 30));
        fanUpBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.trySetFanSpeed(SmartHome3DView.this, Math.min(Fan.MAX_SPEED, state.getFanSpeed() + 1));
            }
        });

        final GradientButton acDownBtn = new GradientButton("AC -", GradientButton.Style.OUTLINE_WHITE);
        acDownBtn.setPreferredSize(new Dimension(54, 30));
        acDownBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.trySetAcTemperature(SmartHome3DView.this, Math.max(AirConditioner.MIN_TEMPERATURE_C, state.getAcTemperature() - 1));
            }
        });

        final GradientButton acBtn = new GradientButton("AC", GradientButton.Style.OUTLINE_WHITE);
        acBtn.setPreferredSize(new Dimension(118, 30));
        acBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.setAcOn(!state.isAcOn());
            }
        });

        final GradientButton acUpBtn = new GradientButton("AC +", GradientButton.Style.OUTLINE_WHITE);
        acUpBtn.setPreferredSize(new Dimension(54, 30));
        acUpBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                state.trySetAcTemperature(SmartHome3DView.this, Math.min(AirConditioner.MAX_TEMPERATURE_C, state.getAcTemperature() + 1));
            }
        });

        quickToggleBar.add(light1Btn);
        quickToggleBar.add(light2Btn);
        quickToggleBar.add(fanDownBtn);
        quickToggleBar.add(fanBtn);
        quickToggleBar.add(fanUpBtn);
        quickToggleBar.add(acDownBtn);
        quickToggleBar.add(acBtn);
        quickToggleBar.add(acUpBtn);
        viewportCard.add(quickToggleBar, BorderLayout.SOUTH);

        // Bottom Jarvis Voice Assistant Bar
        VoiceAssistantBar voiceBar = new VoiceAssistantBar(voiceService);

        voiceService.addListener(new VoiceControlService.VoiceListener() {
            @Override
            public void onListeningChanged(boolean listening) {
            }

            @Override
            public void onStatusUpdated(String statusText, boolean error) {
                canvas3D.setHudBannerText(statusText);
            }

            @Override
            public void onCommandProcessed(VoiceCommandResult result) {
                canvas3D.setHudBannerText(voiceService.getAssistantName() + ": " + result.getFeedback());
            }
        });

        add(headerCard, BorderLayout.NORTH);
        add(viewportCard, BorderLayout.CENTER);
        add(voiceBar, BorderLayout.SOUTH);

        final Runnable refreshControls = new Runnable() {
            @Override
            public void run() {
                telemetryPill.setText(String.format("%d W • %d/%d ON",
                        state.getTotalCurrentWatts(),
                        state.getActiveAppliancesCount(),
                        state.getTotalAppliancesCount()));
                light1Btn.setText("Light 1: " + (state.isLight1On() ? "ON" : "OFF"));
                light1Btn.setButtonStyle(state.isLight1On() ? GradientButton.Style.PRIMARY_BLUE : GradientButton.Style.OUTLINE_WHITE);

                light2Btn.setText("Light 2: " + (state.isLight2On() ? "ON" : "OFF"));
                light2Btn.setButtonStyle(state.isLight2On() ? GradientButton.Style.PRIMARY_BLUE : GradientButton.Style.OUTLINE_WHITE);

                fanBtn.setText("Fan: " + (state.isFanOn() ? "Spd " + state.getFanSpeed() : "OFF"));
                fanBtn.setButtonStyle(state.isFanOn() ? GradientButton.Style.PRIMARY_BLUE : GradientButton.Style.OUTLINE_WHITE);

                acBtn.setText("AC: " + (state.isAcOn() ? state.getAcTemperature() + "°C" : "OFF"));
                acBtn.setButtonStyle(state.isAcOn() ? GradientButton.Style.PRIMARY_BLUE : GradientButton.Style.OUTLINE_WHITE);
            }
        };
        refreshControls.run();

        state.addListener(new SmartHomeState.StateListener() {
            @Override
            public void onStateChanged() {
                refreshControls.run();
            }
        });
    }

    public SmartHome3DPanel getCanvas3D() {
        return canvas3D;
    }
}
