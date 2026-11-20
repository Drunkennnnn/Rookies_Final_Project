package stu.admin.login;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.UUID;
import java.util.function.LongSupplier;
import javax.imageio.ImageIO;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/** One-use, short-lived server-side image challenge, bound to the attempted login ID. */
final class AdminLoginCaptcha {
    static final String SESSION_KEY = "ADMIN_LOGIN_CAPTCHA";
    static final long TTL_MILLIS = 2 * 60 * 1000L;
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final SecureRandom random;
    private final LongSupplier clock;

    AdminLoginCaptcha() { this(new SecureRandom(), System::currentTimeMillis); }
    AdminLoginCaptcha(SecureRandom random, LongSupplier clock) {
        this.random = random; this.clock = clock;
    }

    String issue(HttpSession session, String loginId) {
        synchronized (session) {
            Challenge challenge = challenge(UUID.randomUUID().toString(), loginId);
            session.setAttribute(SESSION_KEY, challenge);
            return challenge.id;
        }
    }

    boolean verify(HttpSession session, String loginId, String id, String answer) {
        synchronized (session) {
            Challenge challenge = get(session);
            // A submission consumes the challenge even when wrong, expired or replayed.
            session.removeAttribute(SESSION_KEY);
            if (challenge == null || expired(challenge) || !challenge.id.equals(id)
                    || !challenge.loginId.equals(loginId) || answer == null || answer.length() > 20) {
                return false;
            }
            return MessageDigest.isEqual(challenge.answer.getBytes(StandardCharsets.US_ASCII),
                answer.trim().toUpperCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
        }
    }

    void clear(HttpSession session) {
        if (session != null) synchronized (session) { session.removeAttribute(SESSION_KEY); }
    }

    void writeImage(HttpSession session, String id, boolean refresh, HttpServletResponse response)
            throws IOException {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        Challenge current;
        if (session == null) { response.setStatus(404); return; }
        synchronized (session) {
            current = get(session);
            if (current == null || !current.id.equals(id) || expired(current)) {
                response.setStatus(404); return;
            }
            if (refresh) {
                Challenge replacement;
                do { replacement = challenge(current.id, current.loginId); }
                while (replacement.answer.equals(current.answer));
                current = replacement;
                session.setAttribute(SESSION_KEY, current);
            }
        }
        response.setContentType("image/png");
        ImageIO.write(render(current.answer), "png", response.getOutputStream());
    }

    private Challenge challenge(String id, String loginId) {
        StringBuilder answer = new StringBuilder(6);
        for (int i = 0; i < 6; i++) answer.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        return new Challenge(id, loginId, answer.toString(), clock.getAsLong());
    }

    private boolean expired(Challenge challenge) {
        long age = clock.getAsLong() - challenge.issuedAt;
        return age < 0 || age >= TTL_MILLIS;
    }

    private Challenge get(HttpSession session) {
        Object value = session.getAttribute(SESSION_KEY);
        return value instanceof Challenge ? (Challenge)value : null;
    }

    private BufferedImage render(String answer) {
        BufferedImage image = new BufferedImage(220, 64, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setColor(new Color(245, 247, 250)); graphics.fillRect(0, 0, 220, 64);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (int i = 0; i < 12; i++) {
                graphics.setColor(new Color(150 + random.nextInt(70), 150 + random.nextInt(70),
                    150 + random.nextInt(70)));
                graphics.drawLine(random.nextInt(220), random.nextInt(64),
                    random.nextInt(220), random.nextInt(64));
            }
            graphics.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 32));
            for (int i = 0; i < answer.length(); i++) {
                graphics.setColor(new Color(20 + random.nextInt(70), 20 + random.nextInt(70),
                    20 + random.nextInt(70)));
                double angle = (random.nextDouble() - 0.5) * 0.28;
                int x = 14 + i * 33, y = 42 + random.nextInt(7);
                graphics.rotate(angle, x, y);
                graphics.drawString(answer.substring(i, i + 1), x, y);
                graphics.rotate(-angle, x, y);
            }
        } finally { graphics.dispose(); }
        return image;
    }

    private static final class Challenge implements Serializable {
        private static final long serialVersionUID = 1L;
        final String id, loginId, answer;
        final long issuedAt;
        Challenge(String id, String loginId, String answer, long issuedAt) {
            this.id = id; this.loginId = loginId; this.answer = answer; this.issuedAt = issuedAt;
        }
    }
}
