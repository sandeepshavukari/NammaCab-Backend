package com.cts.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Async
    public void sendPasswordResetEmail(String toEmail, String resetLink) {
        log.info("Sending password reset email to: {}", toEmail);
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setTo(toEmail);
        helper.setFrom("noreply@carbooking.com");
            helper.setSubject("🔐 Password Reset Request - Car Booking System");
            helper.setText(buildEmailBody(resetLink), true);

            mailSender.send(message);
            log.info("Password reset email sent successfully to: {}", toEmail);

        } catch (MessagingException e) {
            log.error("Failed to send email to: {} - Error: {}", toEmail, e.getMessage());
            e.printStackTrace();
        }
    }

    private String buildEmailBody(String resetLink) {
        return """
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="UTF-8">
                    <style>
                        body { font-family: Arial, sans-serif; background-color: #f4f4f4; margin: 0; padding: 0; }
                        .container { max-width: 600px; margin: 40px auto; background-color: #ffffff; border-radius: 8px; overflow: hidden; box-shadow: 0 2px 8px rgba(0,0,0,0.1); }
                        .header { background-color: #1a73e8; padding: 30px; text-align: center; }
                        .header h1 { color: #ffffff; margin: 0; font-size: 24px; }
                        .body { padding: 30px; color: #333333; }
                        .body p { font-size: 15px; line-height: 1.6; }
                        .btn { display: inline-block; margin: 20px 0; padding: 14px 28px; background-color: #1a73e8; color: #ffffff !important; text-decoration: none; border-radius: 5px; font-size: 16px; font-weight: bold; }
                        .warning { background-color: #fff8e1; border-left: 4px solid #f9a825; padding: 12px 16px; margin: 20px 0; font-size: 14px; color: #555; }
                        .footer { background-color: #f4f4f4; padding: 20px; text-align: center; font-size: 12px; color: #999999; }
                    </style>
                </head>
                <body>
                    <div class="container">
                        <div class="header"><h1>🚗 Car Booking System</h1></div>
                        <div class="body">
                            <p>Hi,</p>
                            <p>We received a request to reset your password. Click the button below to reset it:</p>
                            <a href="%s" class="btn">Reset My Password</a>
                            <div class="warning">⚠️ This link will expire in <strong>15 minutes</strong>. If you did not request a password reset, please ignore this email.</div>
                            <p>If the button doesn't work, copy and paste the link below:</p>
                            <p style="word-break: break-all; color: #1a73e8;">%s</p>
                        </div>
                        <div class="footer">
                            <p>© 2026 Car Booking System. All rights reserved.</p>
                            <p>This is an automated email, please do not reply.</p>
                        </div>
                    </div>
                </body>
                </html>
                """.formatted(resetLink, resetLink);
    }
}