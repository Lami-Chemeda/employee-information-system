package com.eims.api.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailNotificationService {
    private final JavaMailSender mailSender;
    private final String mailHost;
    private final String fromAddress;

    public EmailNotificationService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${spring.mail.username:noreply@eis.local}") String fromAddress) {
        this.mailSender = mailSenderProvider.getIfAvailable();
        this.mailHost = mailHost == null ? "" : mailHost.trim();
        this.fromAddress = (fromAddress == null || fromAddress.isBlank()) ? "noreply@eis.local" : fromAddress.trim();
    }

    public boolean isEmailConfigured() {
        return mailSender != null && !mailHost.isBlank();
    }

    public boolean sendResetCode(String recipientEmail, String username, String code, int validityMinutes) {
        if (!isEmailConfigured() || recipientEmail == null || !recipientEmail.contains("@")) {
            return false;
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(fromAddress);
            msg.setTo(recipientEmail.trim());
            msg.setSubject("EIS Password Reset Verification Code");
            msg.setText("Hello " + username + ",\n\n"
                    + "Your 8-letter password reset verification code is: " + code + "\n"
                    + "This code expires in " + validityMinutes + (validityMinutes == 1 ? " minute.\n\n" : " minutes.\n\n")
                    + "If you did not request this reset, contact your HR Administrator immediately.");
            mailSender.send(msg);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }
}
