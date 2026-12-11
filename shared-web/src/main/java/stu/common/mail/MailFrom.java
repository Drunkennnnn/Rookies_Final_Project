package stu.common.mail;

import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;

/**
 * [PR 조치 보완] 보내는 사람 주소를 서버 메일 설정(action-servlet.xml 의 javaMailSender username)에서 가져옴
 *  - 네이버 등 일부 메일 서버는 로그인 계정과 보내는 사람 주소가 다르면 발송을 거부하므로,
 *    발신 계정을 바꿀 때 코드 수정 없이 서버 설정만 바꾸면 되도록 함
 */
public final class MailFrom {

    private MailFrom() { }

    public static final String DEFAULT = "jmcollection.noreply@gmail.com";

    public static String of(JavaMailSender sender) {
        if (sender instanceof JavaMailSenderImpl) {
            String user = ((JavaMailSenderImpl) sender).getUsername();
            if (user != null && user.indexOf('@') > 0) return user.trim();
        }
        return DEFAULT;
    }
}
