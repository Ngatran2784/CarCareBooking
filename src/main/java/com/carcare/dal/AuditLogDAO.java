package com.carcare.dal;

import com.carcare.model.AuditLog;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * DAO truy vấn và ghi nhận Nhật ký hoạt động (audit_logs).
 */
public class AuditLogDAO {

    private static final String INSERT_SQL =
            "INSERT INTO audit_logs (actor_user_id, actor_username, actor_role, module_name, action_name, " +
            "entity_type, entity_id, target_summary, old_value, new_value, status, error_message, ip_address, user_agent) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String BASE_SELECT =
            "SELECT a.audit_id, a.actor_user_id, a.actor_username, u.full_name AS actor_full_name, " +
            "a.actor_role, a.module_name, a.action_name, a.entity_type, a.entity_id, a.target_summary, " +
            "a.old_value, a.new_value, a.status, a.error_message, a.ip_address, a.user_agent, a.created_at " +
            "FROM audit_logs a LEFT JOIN users u ON a.actor_user_id = u.user_id ";

    /**
     * Ghi nhật ký trong cùng Connection/Transaction của nghiệp vụ để đảm bảo tính nhất quán dữ liệu.
     */
    public long insert(Connection conn, AuditLog log) throws SQLException {
        if (conn == null || log == null) {
            return -1L;
        }
        try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            if (log.getActorUserId() != null && log.getActorUserId() > 0) {
                ps.setInt(1, log.getActorUserId());
            } else {
                ps.setNull(1, Types.INTEGER);
            }
            ps.setString(2, truncate(log.getActorUsername(), 50));
            ps.setString(3, truncate(defaultIfBlank(log.getActorRole(), "ANONYMOUS"), 30));
            ps.setString(4, truncate(defaultIfBlank(log.getModuleName(), "SYSTEM"), 50));
            ps.setString(5, truncate(defaultIfBlank(log.getActionName(), "UNKNOWN"), 80));
            ps.setString(6, truncate(log.getEntityType(), 60));
            ps.setString(7, truncate(log.getEntityId(), 64));
            ps.setString(8, truncate(log.getTargetSummary(), 255));
            ps.setString(9, log.getOldValue());
            ps.setString(10, log.getNewValue());
            ps.setString(11, "FAILED".equalsIgnoreCase(log.getStatus()) ? "FAILED" : "SUCCESS");
            ps.setString(12, truncate(log.getErrorMessage(), 500));
            ps.setString(13, truncate(log.getIpAddress(), 64));
            ps.setString(14, truncate(log.getUserAgent(), 255));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    long id = rs.getLong(1);
                    log.setAuditId(id);
                    return id;
                }
            }
        }
        return -1L;
    }

    /**
     * Ghi nhật ký độc lập (dùng cho thao tác không mở transaction riêng hoặc ghi nhận lỗi/từ chối).
     */
    public long insert(AuditLog log) {
        if (log == null) {
            return -1L;
        }
        try (Connection conn = DBContext.getConnection()) {
            return insert(conn, log);
        } catch (SQLException e) {
            e.printStackTrace();
            return -1L;
        }
    }

    public AuditLog findById(long auditId) {
        String sql = BASE_SELECT + "WHERE a.audit_id = ?";
        try (Connection conn = DBContext.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, auditId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return mapRow(rs);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public AuditLog.Summary getSummary(AuditLog.Filter filter) {
        AuditLog.Summary summary = new AuditLog.Summary();
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        appendWhereClauses(filter, where, params);

        String sql = "SELECT COUNT(*) AS total_cnt, " +
                "COALESCE(SUM(CASE WHEN a.status = 'SUCCESS' THEN 1 ELSE 0 END), 0) AS success_cnt, " +
                "COALESCE(SUM(CASE WHEN a.status = 'FAILED' THEN 1 ELSE 0 END), 0) AS failed_cnt " +
                "FROM audit_logs a " + where;

        try (Connection conn = DBContext.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    summary.setTotalCount(rs.getLong("total_cnt"));
                    summary.setSuccessCount(rs.getLong("success_cnt"));
                    summary.setFailedCount(rs.getLong("failed_cnt"));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return summary;
    }

    public int countFiltered(AuditLog.Filter filter) {
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        appendWhereClauses(filter, where, params);
        String sql = "SELECT COUNT(*) FROM audit_logs a " + where;
        try (Connection conn = DBContext.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    public List<AuditLog> findFiltered(AuditLog.Filter filter, int page, int pageSize) {
        List<AuditLog> list = new ArrayList<>();
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(200, pageSize));
        int offset = (safePage - 1) * safeSize;

        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        appendWhereClauses(filter, where, params);

        String sql = BASE_SELECT + where + " ORDER BY a.created_at DESC, a.audit_id DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY";
        try (Connection conn = DBContext.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int idx = bindParams(ps, params);
            ps.setInt(idx++, offset);
            ps.setInt(idx, safeSize);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    public List<AuditLog> findAllForExport(AuditLog.Filter filter, int maxRows) {
        List<AuditLog> list = new ArrayList<>();
        int safeLimit = Math.max(1, Math.min(10000, maxRows));

        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        appendWhereClauses(filter, where, params);

        String sql = BASE_SELECT + where + " ORDER BY a.created_at DESC, a.audit_id DESC OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY";
        try (Connection conn = DBContext.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int idx = bindParams(ps, params);
            ps.setInt(idx, safeLimit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    public List<AuditLog> findRecent(int limit) {
        AuditLog.Filter filter = new AuditLog.Filter();
        return findFiltered(filter, 1, Math.max(1, Math.min(50, limit)));
    }

    public List<String> findDistinctActions(boolean excludeSecurityModules) {
        List<String> list = new ArrayList<>();
        String sql = "SELECT DISTINCT action_name FROM audit_logs " +
                (excludeSecurityModules ? "WHERE module_name NOT IN ('AUTH', 'USER') " : "") +
                "ORDER BY action_name";
        try (Connection conn = DBContext.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(rs.getString(1));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    public List<String> findDistinctModules(boolean excludeSecurityModules) {
        List<String> list = new ArrayList<>();
        String sql = "SELECT DISTINCT module_name FROM audit_logs " +
                (excludeSecurityModules ? "WHERE module_name NOT IN ('AUTH', 'USER') " : "") +
                "ORDER BY module_name";
        try (Connection conn = DBContext.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(rs.getString(1));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    private void appendWhereClauses(AuditLog.Filter filter, StringBuilder where, List<Object> params) {
        if (filter == null) {
            return;
        }
        if (filter.isExcludeSecurityModules()) {
            where.append(" AND a.module_name NOT IN ('AUTH', 'USER') ");
        }
        if (notBlank(filter.getKeyword())) {
            String like = "%" + filter.getKeyword().trim() + "%";
            where.append(" AND (a.actor_username LIKE ? OR a.action_name LIKE ? OR a.entity_type LIKE ? " +
                    "OR a.entity_id LIKE ? OR a.target_summary LIKE ? OR a.error_message LIKE ?) ");
            for (int i = 0; i < 6; i++) {
                params.add(like);
            }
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
    }

    private int bindParams(PreparedStatement ps, List<Object> params) throws SQLException {
        int idx = 1;
        for (Object param : params) {
            ps.setObject(idx++, param);
        }
        return idx;
    }

    private AuditLog mapRow(ResultSet rs) throws SQLException {
        AuditLog log = new AuditLog();
        log.setAuditId(rs.getLong("audit_id"));
        int uid = rs.getInt("actor_user_id");
        if (!rs.wasNull()) {
            log.setActorUserId(uid);
        }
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
