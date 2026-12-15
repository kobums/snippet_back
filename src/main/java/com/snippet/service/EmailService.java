package com.snippet.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;

@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    /**
     * 보내는 사람 주소(MAIL_FROM). 비우면 SMTP 로그인 계정(MAIL_USERNAME)으로 나간다.
     * Gmail SMTP 는 그 계정에 '보내기 주소'로 등록된 주소만 받아 준다.
     */
    @Value("${app.mail.from:}")
    private String from;

    public void sendVerificationCode(String toEmail, String code) {
        send(toEmail, "[Snippet] 이메일 인증 코드", buildEmailBody(code));
    }

    /**
     * 이미 가입된 이메일로 인증코드 요청이 들어왔을 때 보내는 안내 메일.
     * API 응답은 신규 가입과 똑같이 200이라(가입 여부 노출 방지), 실제 메일 주인은 이 메일로 상황을 알게 된다.
     */
    public void sendAlreadyRegisteredNotice(String toEmail) {
        send(toEmail, "[Snippet] 이미 가입된 이메일입니다", buildAlreadyRegisteredBody());
    }

    /** UTF-8 HTML 메일 한 통 */
    private void send(String toEmail, String subject, String html) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");

            if (from != null && !from.isBlank()) {
                helper.setFrom(from);
            }
            helper.setTo(toEmail);
            helper.setSubject(subject);
            helper.setText(html, true);

            mailSender.send(message);
        } catch (Exception e) {
            throw new RuntimeException("이메일 발송에 실패했습니다: " + e.getMessage());
        }
    }

    private String buildAlreadyRegisteredBody() {
        return """
                <div style="font-family: 'Apple SD Gothic Neo', Arial, sans-serif; max-width: 480px; margin: 0 auto; padding: 40px 24px; background: #ffffff;">
                    <h2 style="font-size: 24px; font-weight: 300; color: #1a1a1a; margin-bottom: 8px;">Snippet</h2>
                    <p style="font-size: 13px; color: #666; margin-bottom: 32px;">블라인드 북 큐레이션</p>
                    <p style="font-size: 15px; color: #1a1a1a; margin-bottom: 24px;">이 이메일로 이미 가입된 계정이 있어 인증 코드를 보내지 않았습니다.</p>
                    <p style="font-size: 15px; color: #1a1a1a; margin-bottom: 24px;">기존 계정으로 로그인해 주세요.</p>
                    <p style="font-size: 13px; color: #999;">본인이 요청하지 않은 경우 이 이메일을 무시하세요.</p>
                </div>
                """;
    }

    private String buildEmailBody(String code) {
        return """
                <div style="font-family: 'Apple SD Gothic Neo', Arial, sans-serif; max-width: 480px; margin: 0 auto; padding: 40px 24px; background: #ffffff;">
                    <h2 style="font-size: 24px; font-weight: 300; color: #1a1a1a; margin-bottom: 8px;">Snippet</h2>
                    <p style="font-size: 13px; color: #666; margin-bottom: 32px;">블라인드 북 큐레이션</p>
                    <p style="font-size: 15px; color: #1a1a1a; margin-bottom: 24px;">아래 인증 코드를 입력해 주세요.</p>
                    <div style="background: #f5f5f5; border-radius: 12px; padding: 24px; text-align: center; margin-bottom: 24px;">
                        <span style="font-size: 36px; font-weight: 600; letter-spacing: 8px; color: #1a1a1a;">%s</span>
                    </div>
                    <p style="font-size: 13px; color: #999;">인증 코드는 10분간 유효합니다.</p>
                    <p style="font-size: 13px; color: #999;">본인이 요청하지 않은 경우 이 이메일을 무시하세요.</p>
                </div>
                """.formatted(code);
    }
}
