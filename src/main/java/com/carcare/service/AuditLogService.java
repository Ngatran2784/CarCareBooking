package com.carcare.service;

import com.carcare.dal.AuditLogDAO;
import com.carcare.model.AuditLog;
import com.carcare.model.Role;
import com.carcare.model.User;
import jakarta.servlet.http.HttpServletRequest;

import java.io.IOException;
import java.io.Writer;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Service tập trung cho Nhật ký hoạt động (Audit Log):
 * - Chuẩn hóa payload JSON và loại bỏ dữ liệu nhạy cảm (password, token, OTP, session)
 * - Ghi nhận tập trung cho cả thao tác giao dịch (dùng Connection chung) và thao tác độc lập/thất bại
 * - Truy vấn, phân trang và xuất CSV an toàn cho quản trị
 */
public class AuditLogService {

    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "passwordhash", "currentpassword", "newpassword", "confirmpassword",
            "pass", "pwd", "token", "tokenhash", "resettoken", "otp", "csrftoken", "csrf_token",
            "jsessionid", "sessionid", "secret", "secretkey", "authorization", "cookie"
    );

    private static final Pattern SENSITIVE_TEXT_PATTERN = Pattern.compile(
            "(?i)(password|token|otp|secret|jsessionid)\\s*[:=]\\s*[^\\s,;]+"
    );

    private final AuditLogDAO auditLogDAO;

    public AuditLogService() {
        this.auditLogDAO = new AuditLogDAO();
    }

    public AuditLogService(AuditLogDAO auditLogDAO) {
        this.auditLogDAO = auditLogDAO != null ? auditLogDAO : new AuditLogDAO();
    }

    /**
     * Tạo nhanh Map giữ thứ tự chèn để biểu diễn dữ liệu cũ/mới.
     */
    public static Map<String, Object> mapOf(Object... kvPairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (kvPairs == null) {
            return map;
        }
        for (int i = 0; i + 1 < kvPairs.length; i += 2) {
            Object k = kvPairs[i];
            if (k != null) {
                map.put(String.valueOf(k), kvPairs[i + 1]);
            }
        }
        return map;
    }

    /**
     * Tạo nhanh đối tượng User tối thiểu phục vụ ghi nhận AuditLog khi chỉ có ID/tên đăng nhập/vai trò.
     */
    public static User actorOf(int userId, String username, String roleName) {
        User u = new User();
        u.setUserId(userId);
        u.setUsername(username);
        if (nonBlank(roleName)) {
            Role role = new Role();
            role.setRoleName(roleName.trim().toUpperCase(Locale.ROOT));
            u.setRole(role);
        }
        return u;
    }

    public void recordSuccess(HttpServletRequest req, User actor,
                              String moduleName, String actionName,
                              String entityType, Object entityId, String targetSummary,
                              Map<String, ?> oldMap, Map<String, ?> newMap) {
        record(req, actor, null, moduleName, actionName, entityType, entityId,
                targetSummary, oldMap, newMap, true, null);
    }

    public void recordSuccess(Connection conn, HttpServletRequest req, User actor,
                              String moduleName, String actionName,
                              String entityType, Object entityId, String targetSummary,
                              Map<String, ?> oldMap, Map<String, ?> newMap) throws SQLException {
        AuditLog log = buildLog(req, actor, null, moduleName, actionName, entityType, entityId,
                targetSummary, oldMap, newMap, true, null);
        auditLogDAO.insert(conn, log);
    }

    public void recordFailure(HttpServletRequest req, User actor, String actorUsernameFallback,
                              String moduleName, String actionName,
                              String entityType, Object entityId, String targetSummary,
                              String errorMessage) {
        record(req, actor, actorUsernameFallback, moduleName, actionName, entityType, entityId,
                targetSummary, null, null, false, errorMessage);
    }

    public void record(HttpServletRequest req, User actor, String actorUsernameFallback,
                       String moduleName, String actionName,
                       String entityType, Object entityId, String targetSummary,
                       Map<String, ?> oldMap, Map<String, ?> newMap,
                       boolean success, String errorMessage) {
        AuditLog log = buildLog(req, actor, actorUsernameFallback, moduleName, actionName,
                entityType, entityId, targetSummary, oldMap, newMap, success, errorMessage);
        auditLogDAO.insert(log);
    }

    public AuditLog buildLog(HttpServletRequest req, User actor, String actorUsernameFallback,
                             String moduleName, String actionName,
                             String entityType, Object entityId, String targetSummary,
                             Map<String, ?> oldMap, Map<String, ?> newMap,
                             boolean success, String errorMessage) {
        AuditLog log = new AuditLog();
        if (actor != null) {
            if (actor.getUserId() > 0) {
                log.setActorUserId(actor.getUserId());
            }
            log.setActorUsername(nonBlank(actor.getUsername()) ? actor.getUsername() : actorUsernameFallback);
            String role = actor.getPrimaryRoleName();
            log.setActorRole(nonBlank(role) ? role.toUpperCase(Locale.ROOT) : "ANONYMOUS");
        } else {
            log.setActorUsername(nonBlank(actorUsernameFallback) ? actorUsernameFallback.trim() : null);
            log.setActorRole("ANONYMOUS");
        }
        log.setModuleName(nonBlank(moduleName) ? moduleName.trim().toUpperCase(Locale.ROOT) : "SYSTEM");
        log.setActionName(nonBlank(actionName) ? actionName.trim().toUpperCase(Locale.ROOT) : "UNKNOWN");
        log.setEntityType(nonBlank(entityType) ? entityType.trim().toUpperCase(Locale.ROOT) : null);
        log.setEntityId(entityId != null ? String.valueOf(entityId) : null);
        log.setTargetSummary(targetSummary);
        log.setOldValue(toSanitizedJson(oldMap));
        log.setNewValue(toSanitizedJson(newMap));
        log.setStatus(success ? "SUCCESS" : "FAILED");
        log.setErrorMessage(sanitizeErrorMessage(errorMessage));
        if (req != null) {
            log.setIpAddress(extractClientIp(req));
            log.setUserAgent(extractUserAgent(req));
        }
        return log;
    }

    public AuditLog.Summary getSummary(AuditLog.Filter filter) {
        return auditLogDAO.getSummary(filter);
    }

    public int countFiltered(AuditLog.Filter filter) {
        return auditLogDAO.countFiltered(filter);
    }

    public List<AuditLog> search(AuditLog.Filter filter, int page, int pageSize) {
        return auditLogDAO.findFiltered(filter, page, pageSize);
    }

    public AuditLog getById(long auditId) {
        return auditLogDAO.findById(auditId);
    }

    public List<String> getDistinctActions(boolean excludeSecurityModules) {
        return auditLogDAO.findDistinctActions(excludeSecurityModules);
    }

    public List<String> getDistinctModules(boolean excludeSecurityModules) {
        return auditLogDAO.findDistinctModules(excludeSecurityModules);
    }

    public List<AuditLog> getRecent(int limit) {
        return auditLogDAO.findRecent(limit);
    }

    /**
     * Xuất nhật ký hoạt động ra CSV có UTF-8 BOM và bảo vệ CSV Formula Injection.
     */
    public void exportCsv(AuditLog.Filter filter, Writer writer) throws IOException {
        List<AuditLog> logs = auditLogDAO.findAllForExport(filter, 5000);
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        writer.write('\uFEFF');
        writer.write("ID,Thời gian,Tài khoản,Vai trò,Phân hệ,Hành động,Đối tượng,Mã bản ghi,Tóm tắt,Trạng thái,Giá trị cũ,Giá trị mới,Thông báo lỗi,IP\r\n");
        for (AuditLog log : logs) {
            String timeStr = log.getCreatedAt() != null ? fmt.format(log.getCreatedAt()) : "";
            writer.write(csvCell(String.valueOf(log.getAuditId())));
            writer.write(',');
            writer.write(csvCell(timeStr));
            writer.write(',');
            writer.write(csvCell(log.getActorUsername()));
            writer.write(',');
            writer.write(csvCell(log.getActorRole()));
            writer.write(',');
            writer.write(csvCell(log.getModuleName()));
            writer.write(',');
            writer.write(csvCell(log.getActionName()));
            writer.write(',');
            writer.write(csvCell(log.getEntityType()));
            writer.write(',');
            writer.write(csvCell(log.getEntityId()));
            writer.write(',');
            writer.write(csvCell(log.getTargetSummary()));
            writer.write(',');
            writer.write(csvCell(log.getStatus()));
            writer.write(',');
            writer.write(csvCell(log.getOldValue()));
            writer.write(',');
            writer.write(csvCell(log.getNewValue()));
            writer.write(',');
            writer.write(csvCell(log.getErrorMessage()));
            writer.write(',');
            writer.write(csvCell(log.getIpAddress()));
            writer.write("\r\n");
        }
        writer.flush();
    }

    /**
     * Chuyển đổi Map thành chuỗi JSON an toàn, tự động ẩn các trường nhạy cảm.
     */
    public static String toSanitizedJson(Map<String, ?> map) {
        if (map == null || map.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        appendJsonMap(map, sb);
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private static void appendJsonValue(Object value, StringBuilder sb) {
        if (value == null) {
            sb.append("null");
        } else if (value instanceof Number || value instanceof Boolean) {
            sb.append(value);
        } else if (value instanceof Map<?, ?> nestedMap) {
            appendJsonMap((Map<String, ?>) nestedMap, sb);
        } else if (value instanceof Collection<?> col) {
            sb.append('[');
            boolean first = true;
            for (Object item : col) {
                if (!first) {
                    sb.append(", ");
                }
                first = false;
                appendJsonValue(item, sb);
            }
            sb.append(']');
        } else {
            appendJsonString(String.valueOf(value), sb);
        }
    }

    private static void appendJsonMap(Map<String, ?> map, StringBuilder sb) {
        sb.append('{');
        boolean first = true;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String key = String.valueOf(entry.getKey());
            if (!first) {
                sb.append(", ");
            }
            first = false;
            appendJsonString(key, sb);
            sb.append(": ");
            if (isSensitiveKey(key)) {
                appendJsonString("***REDACTED***", sb);
            } else {
                appendJsonValue(entry.getValue(), sb);
            }
        }
        sb.append('}');
    }

    private static void appendJsonString(String text, StringBuilder sb) {
        sb.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    public static boolean isSensitiveKey(String key) {
        if (key == null) {
            return false;
        }
        String normalized = key.trim().toLowerCase(Locale.ROOT).replace("-", "").replace("_", "");
        if (SENSITIVE_KEYS.contains(normalized)) {
            return true;
        }
        return normalized.contains("password")
                || normalized.contains("token")
                || normalized.contains("secret")
                || normalized.equals("otp")
                || normalized.contains("jsessionid");
    }

    public static String sanitizeErrorMessage(String message) {
        if (message == null || message.isBlank()) {
            return null;
        }
        String clean = SENSITIVE_TEXT_PATTERN.matcher(message.trim()).replaceAll("$1=***REDACTED***");
        return clean.length() <= 500 ? clean : clean.substring(0, 500);
    }

    public static String extractClientIp(HttpServletRequest req) {
        if (req == null) {
            return null;
        }
        String ip = req.getHeader("X-Forwarded-For");
        if (nonBlank(ip)) {
            int comma = ip.indexOf(',');
            ip = (comma > 0 ? ip.substring(0, comma) : ip).trim();
        } else {
            ip = req.getHeader("X-Real-IP");
            if (!nonBlank(ip)) {
                ip = req.getRemoteAddr();
            }
        }
        if ("0:0:0:0:0:0:0:1".equals(ip) || "::1".equals(ip)) {
            return "127.0.0.1";
        }
        if (ip != null && ip.length() > 64) {
            return ip.substring(0, 64);
        }
        return ip;
    }

    public static String extractUserAgent(HttpServletRequest req) {
        if (req == null) {
            return null;
        }
        String ua = req.getHeader("User-Agent");
        if (!nonBlank(ua)) {
            return null;
        }
        String trimmed = ua.trim();
        return trimmed.length() <= 255 ? trimmed : trimmed.substring(0, 255);
    }

    static String csvCell(String raw) {
        if (raw == null) {
            return "\"\"";
        }
        String val = raw;
        if (!val.isEmpty()) {
            char first = val.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                val = "'" + val;
            }
        }
        val = val.replace("\"", "\"\"");
        return "\"" + val + "\"";
    }

    private static boolean nonBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }
}
