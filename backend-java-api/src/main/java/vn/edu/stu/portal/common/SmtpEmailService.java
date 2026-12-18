package vn.edu.stu.portal.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import vn.edu.stu.portal.config.AppConfig;
import vn.edu.stu.portal.config.TimeUtil;

import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Properties;

/**
 * SMTP TLS/STARTTLS Email Service for UC-02 OTP delivery (BR-01, SRS Table 4.1):
 * - Retries up to 2 times with Exponential Backoff starting at 3s (3s, 6s) -> 503 ERR-SYS-001 on failure.
 * - Supports mail.devMode=true to log OTP directly to server console during local testing.
 */
public class SmtpEmailService {

    private static final Logger LOG = LoggerFactory.getLogger(SmtpEmailService.class);
    private static volatile SmtpEmailService instance;

    private SmtpEmailService() {
    }

    public static SmtpEmailService getInstance() {
        if (instance == null) {
            synchronized (SmtpEmailService.class) {
                if (instance == null) {
                    instance = new SmtpEmailService();
                }
            }
        }
        return instance;
    }

    public void sendOtpEmail(String maTaiKhoan, String recipientEmail, String otpCode, LocalDateTime expiresAt) {
        AppConfig cfg = AppConfig.getInstance();
        String subject = "[University Portal] Mã xác thực OTP khôi phục mật khẩu";
        String expiresStr = TimeUtil.formatIso(expiresAt);

        if (cfg.isMailDevMode()) {
            LOG.info("======================================================================");
            LOG.info("[MAIL DEV MODE] OTP khôi phục mật khẩu cho tài khoản {} ({})", maTaiKhoan, recipientEmail);
            LOG.info("[MAIL DEV MODE] Mã OTP 6 chữ số : {}", otpCode);
            LOG.info("[MAIL DEV MODE] Hiệu lực đến    : {}", expiresStr);
            LOG.info("======================================================================");
            return;
        }

        String htmlBody = "<div style='font-family:Arial,sans-serif;max-width:560px;margin:auto;padding:24px;border:1px solid #e2e8f0;border-radius:8px;'>"
                + "<h2 style='color:#1E3A8A;margin-top:0;'>Cổng thông tin Đào tạo Đại học – University Portal</h2>"
                + "<p>Xin chào tài khoản <strong>" + escapeHtml(maTaiKhoan) + "</strong>,</p>"
                + "<p>Bạn vừa yêu cầu khôi phục mật khẩu. Vui lòng sử dụng mã xác thực OTP bên dưới:</p>"
                + "<div style='font-size:28px;font-weight:bold;letter-spacing:6px;color:#0F172A;background:#F1F5F9;padding:14px;text-align:center;border-radius:6px;'>"
                + escapeHtml(otpCode) + "</div>"
                + "<p style='margin-top:16px;'>Mã OTP có hiệu lực trong <strong>10 phút</strong> (đến <strong>"
                + escapeHtml(expiresStr) + "</strong>) và tối đa 5 lần nhập sai.</p>"
                + "<p style='color:#64748B;font-size:12px;'>Nếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email và liên hệ Trung tâm CNTT – University Portal.</p>"
                + "</div>";

        int maxRetries = Math.max(0, cfg.getMailRetryCount());
        long baseBackoffMs = Math.max(500L, cfg.getMailRetryBackoffMs());
        Exception lastError = null;

        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                sendHtmlViaSmtp(cfg, recipientEmail, subject, htmlBody);
                LOG.info("Sent OTP email to {} (account {}) on attempt {}", recipientEmail, maTaiKhoan, attempt + 1);
                return;
            } catch (Exception ex) {
                lastError = ex;
                LOG.warn("SMTP send attempt {}/{} failed for {}: {}",
                        attempt + 1, maxRetries + 1, recipientEmail, ex.getMessage());
                if (attempt < maxRetries) {
                    long delayMs = baseBackoffMs * (1L << attempt); // 3s, then 6s
                    try {
                        Thread.sleep(delayMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }

        LOG.error("SMTP delivery exhausted after {} retries for {}", maxRetries, recipientEmail, lastError);
        throw AppException.of(ErrorCodes.ERR_SYS_001);
    }

    private void sendHtmlViaSmtp(AppConfig cfg, String recipientEmail, String subject, String htmlBody) throws Exception {
        Properties props = new Properties();
        props.put("mail.smtp.host", cfg.getSmtpHost());
        props.put("mail.smtp.port", String.valueOf(cfg.getSmtpPort()));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.connectiontimeout", "8000");
        props.put("mail.smtp.timeout", "8000");
        props.put("mail.smtp.writetimeout", "8000");

        if (cfg.isSmtpStartTls()) {
            props.put("mail.smtp.starttls.enable", "true");
            props.put("mail.smtp.starttls.required", "true");
            props.put("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3");
        }
        if (cfg.isSmtpSsl()) {
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.ssl.protocols", "TLSv1.2 TLSv1.3");
        }

        Session session = Session.getInstance(props, new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(cfg.getSmtpUsername(), cfg.getSmtpPassword());
            }
        });

        MimeMessage message = new MimeMessage(session);
        message.setFrom(new InternetAddress(cfg.getSmtpFrom(), "University Portal – Cổng thông tin Đào tạo Đại học", StandardCharsets.UTF_8.name()));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipientEmail, false));
        message.setSubject(subject, StandardCharsets.UTF_8.name());
        message.setContent(htmlBody, "text/html; charset=UTF-8");
        Transport.send(message);
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
