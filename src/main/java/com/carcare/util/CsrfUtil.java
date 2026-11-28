package com.carcare.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * CsrfUtil: Tiện ích tạo và kiểm tra token chống tấn công Cross-Site Request Forgery (CSRF).
 */
public final class CsrfUtil {
    public static final String CSRF_SESSION_ATTR = "CSRF_TOKEN";
    public static final String CSRF_PARAM_NAME = "csrfToken";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private CsrfUtil() {}

    /**
     * Lấy token CSRF hiện tại trong phiên hoặc tạo mới nếu chưa có
     */
    public static String getToken(HttpSession session) {
        if (session == null) return null;
        String token = (String) session.getAttribute(CSRF_SESSION_ATTR);
        if (token == null || token.isBlank()) {
            byte[] bytes = new byte[32];
            SECURE_RANDOM.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            session.setAttribute(CSRF_SESSION_ATTR, token);
        }
        return token;
    }

    /**
     * Xác thực token CSRF gửi kèm trong form hoặc header request
     */
    public static boolean validateToken(HttpServletRequest request) {
        if (request == null) return false;
        HttpSession session = request.getSession(false);
        if (session == null) return false;

        String sessionToken = (String) session.getAttribute(CSRF_SESSION_ATTR);
        if (sessionToken == null || sessionToken.isBlank()) return false;

        String requestToken = request.getParameter(CSRF_PARAM_NAME);
        if (requestToken == null || requestToken.isBlank()) {
            requestToken = request.getHeader("X-CSRF-Token");
        }

        return sessionToken.equals(requestToken);
    }
}
