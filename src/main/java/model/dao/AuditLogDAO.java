package model.dao;

import common.DBContext;
import model.bean.AuditLog;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * DAO truy vấn và ghi nhận Nhật ký hoạt động (audit_logs).
 */
public class AuditLogDAO extends DBContext {

    private static final String INSERT_SQL =
            "INSERT INTO audit_logs (actor_user_id, actor_username, actor_role, module_name, action_name, " +
            "entity_type, entity_id, target_summary, old_value, new_value, status, error_message, ip_address, user_agent) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String BASE_SELECT =
            "SELECT a.audit_id, a.actor_user_id, a.actor_username, u.full_name AS actor_full_name, " +
            "a.actor_role, a.module_name, a.action_name, a.entity_type, a.entity_id, a.target_summary, " +
            "a.old_value, a.new_value, a.status, a.error_message, a.ip_address, a.user_agent, a.created_at " +
            "FROM audit_logs a LEFT JOIN users u ON a.actor_user_id = u.user_id ";

    /** Ghi nhật ký trong cùng Connection/Transaction của nghiệp vụ để đảm bảo tính nhất quán dữ liệu. */
    public long insert(Connection conn, AuditLog log) throws SQLException {
        if (conn == null || log == null) {
            return -1L;
        }
        Object[] args = {
                log.getActorUserId() != null && log.getActorUserId() > 0 ? log.getActorUserId() : null,
                truncate(log.getActorUsername(), 50),
                truncate(defaultIfBlank(log.getActorRole(), "ANONYMOUS"), 30),
                truncate(defaultIfBlank(log.getModuleName(), "SYSTEM"), 50),
                truncate(defaultIfBlank(log.getActionName(), "UNKNOWN"), 80),
                truncate(log.getEntityType(), 60), truncate(log.getEntityId(), 64), truncate(log.getTargetSummary(), 255),
                log.getOldValue(), log.getNewValue(), "FAILED".equalsIgnoreCase(log.getStatus()) ? "FAILED" : "SUCCESS",
                truncate(log.getErrorMessage(), 500), truncate(log.getIpAddress(), 64), truncate(log.getUserAgent(), 255)};
        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < args.length; i++) {
                ps.setObject(i + 1, args[i]);
            }
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (!rs.next()) return -1L;
                log.setAuditId(rs.getLong(1));
                return log.getAuditId();
            }
        }
    }

    /** Ghi nhật ký độc lập (dùng cho thao tác không mở transaction riêng hoặc ghi nhận lỗi/từ chối). */
    public long insert(AuditLog log) {
        if (log == null) {
            return -1L;
        }
        try (Connection conn = getConnection()) {
            return insert(conn, log);
        } catch (SQLException e) {
            e.printStackTrace();
            return -1L;
        }
    }

    public AuditLog findById(long auditId) {
        return selectOne(null, BASE_SELECT + "WHERE a.audit_id = ?", this::mapRow, auditId);
    }

    public AuditLog.Summary getSummary(AuditLog.Filter filter) {
        List<Object> params = new ArrayList<>();
        String where = where(filter, params);
        return selectOne(new AuditLog.Summary(), "SELECT COUNT(*) AS total_cnt, "
                + "COALESCE(SUM(CASE WHEN a.status = 'SUCCESS' THEN 1 ELSE 0 END), 0) AS success_cnt, "
                + "COALESCE(SUM(CASE WHEN a.status = 'FAILED' THEN 1 ELSE 0 END), 0) AS failed_cnt "
                + "FROM audit_logs a " + where, rs -> {
            AuditLog.Summary summary = new AuditLog.Summary();
            summary.setTotalCount(rs.getLong("total_cnt"));
            summary.setSuccessCount(rs.getLong("success_cnt"));
            summary.setFailedCount(rs.getLong("failed_cnt"));
            return summary;
        }, params.toArray());
    }

    public int countFiltered(AuditLog.Filter filter) {
        List<Object> params = new ArrayList<>();
        String where = where(filter, params);
        return selectOne(0, "SELECT COUNT(*) FROM audit_logs a " + where, rs -> rs.getInt(1), params.toArray());
    }

    public List<AuditLog> findFiltered(AuditLog.Filter filter, int page, int pageSize) {
        int safeSize = Math.max(1, Math.min(200, pageSize));
        List<Object> params = new ArrayList<>();
        String sql = BASE_SELECT + where(filter, params) + " ORDER BY a.created_at DESC, a.audit_id DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        params.add((Math.max(1, page) - 1) * safeSize);
        params.add(safeSize);
        return select(sql, this::mapRow, params.toArray());
    }

    public List<AuditLog> findAllForExport(AuditLog.Filter filter, int maxRows) {
        List<Object> params = new ArrayList<>();
        String sql = BASE_SELECT + where(filter, params) + " ORDER BY a.created_at DESC, a.audit_id DESC OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY";
        params.add(Math.max(1, Math.min(10000, maxRows)));
        return select(sql, this::mapRow, params.toArray());
    }

    public List<String> findDistinctActions(boolean excludeSecurityModules) {
        return distinct("action_name", excludeSecurityModules);
    }

    public List<String> findDistinctModules(boolean excludeSecurityModules) {
        return distinct("module_name", excludeSecurityModules);
    }

    private List<String> distinct(String column, boolean excludeSecurityModules) {
        return select("SELECT DISTINCT " + column + " FROM audit_logs "
                + (excludeSecurityModules ? "WHERE module_name NOT IN ('AUTH', 'USER') " : "")
                + "ORDER BY " + column, rs -> rs.getString(1));
    }

    /** Điều kiện lọc " WHERE ..." theo bộ lọc; tham số được thêm vào params theo đúng thứ tự dấu ?. */
    private String where(AuditLog.Filter filter, List<Object> params) {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        if (filter == null) {
            return where.toString();
        }
        if (filter.isExcludeSecurityModules()) {
            where.append(" AND a.module_name NOT IN ('AUTH', 'USER') ");
        }
        if (notBlank(filter.getKeyword())) {
            String like = "%" + filter.getKeyword().trim() + "%";
            where.append(" AND (a.actor_username LIKE ? OR a.action_name LIKE ? OR a.entity_type LIKE ? " +
                    "OR a.entity_id LIKE ? OR a.target_summary LIKE ? OR a.error_message LIKE ?) ");
            params.addAll(Collections.nCopies(6, like));
        }
        if (notBlank(filter.getActorRole())) {
            where.append(" AND a.actor_role = ? ");
            params.add(filter.getActorRole().trim().toUpperCase());
        }
        if (notBlank(filter.getModuleName())) {
            where.append(" AND a.module_name = ? ");
            params.add(filter.getModuleName().trim().toUpperCase());
        }
        if (notBlank(filter.getActionName())) {
            where.append(" AND a.action_name = ? ");
            params.add(filter.getActionName().trim().toUpperCase());
        }
        if (notBlank(filter.getStatus())) {
            where.append(" AND a.status = ? ");
            params.add(filter.getStatus().trim().toUpperCase());
        }
        if (notBlank(filter.getDateFrom())) {
            where.append(" AND a.created_at >= ? ");
            params.add(filter.getDateFrom().trim() + " 00:00:00");
        }
        if (notBlank(filter.getDateTo())) {
            where.append(" AND a.created_at <= ? ");
            params.add(filter.getDateTo().trim() + " 23:59:59");
        }
        return where.toString();
    }

    private AuditLog mapRow(ResultSet rs) throws SQLException {
        AuditLog log = new AuditLog();
        log.setAuditId(rs.getLong("audit_id"));
        log.setActorUserId((Integer) rs.getObject("actor_user_id"));
        log.setActorUsername(rs.getString("actor_username"));
        log.setActorFullName(rs.getString("actor_full_name"));
        log.setActorRole(rs.getString("actor_role"));
        log.setModuleName(rs.getString("module_name"));
        log.setActionName(rs.getString("action_name"));
        log.setEntityType(rs.getString("entity_type"));
        log.setEntityId(rs.getString("entity_id"));
        log.setTargetSummary(rs.getString("target_summary"));
        log.setOldValue(rs.getString("old_value"));
        log.setNewValue(rs.getString("new_value"));
        log.setStatus(rs.getString("status"));
        log.setErrorMessage(rs.getString("error_message"));
        log.setIpAddress(rs.getString("ip_address"));
        log.setUserAgent(rs.getString("user_agent"));
        log.setCreatedAt(rs.getTimestamp("created_at"));
        return log;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static String defaultIfBlank(String s, String fallback) {
        return notBlank(s) ? s.trim() : fallback;
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return null;
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen);
    }
}
