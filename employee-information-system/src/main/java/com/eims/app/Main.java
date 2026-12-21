package com.eims.app;

import com.eims.ui.LoginFrame;
import com.eims.ui.UiTheme;
import java.awt.EventQueue;

/**
 * Application entry point for the Employee Information System.
 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        UiTheme.apply();
        EventQueue.invokeLater(() -> new LoginFrame().setVisible(true));
    }
}
