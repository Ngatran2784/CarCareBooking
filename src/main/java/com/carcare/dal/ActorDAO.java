package com.carcare.dal;

import com.carcare.model.User;
import com.carcare.service.AuditLogService;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

/** Transaction-local authorization for commands that receive an actor user ID. */
public final class ActorDAO {
    private ActorDAO() {}

    public static boolean frontDesk(Connection c, int userId) throws SQLException {
        return !JobDAO.rows(c, "SELECT u.user_id FROM users u WITH (HOLDLOCK) "
                + "WHERE u.user_id=? AND u.status='ACTIVE' AND EXISTS (SELECT 1 FROM roles r "
                + "WHERE r.role_name IN ('ADMIN','MANAGER','RECEPTIONIST') AND (r.role_id=u.role_id "
                + "OR EXISTS (SELECT 1 FROM user_roles ur WHERE ur.user_id=u.user_id AND ur.role_id=r.role_id)))", userId).isEmpty();
    }

    public static boolean bookingOwner(Connection c, int bookingId, int userId) throws SQLException {
        return !JobDAO.rows(c, "SELECT b.booking_id FROM bookings b JOIN customers c ON c.customer_id=b.customer_id "
                + "JOIN users u ON u.user_id=c.user_id WHERE b.booking_id=? AND c.user_id=? AND u.status='ACTIVE' "
                + "AND EXISTS (SELECT 1 FROM roles r WHERE r.role_name='CUSTOMER' AND (r.role_id=u.role_id "
                + "OR EXISTS (SELECT 1 FROM user_roles ur WHERE ur.user_id=u.user_id AND ur.role_id=r.role_id)))", bookingId, userId).isEmpty();
    }

    public static void audit(Connection c, int userId, String action, String entity, Object id, Map<String, ?> value) throws SQLException {
        Map<String, Object> row = JobDAO.one(c, "SELECT username FROM users WHERE user_id=?", userId);
        User actor = AuditLogService.actorOf(userId, (String) row.get("username"), "STAFF");
        new AuditLogService().recordSuccess(c, null, actor, "WORKFLOW", action, entity, id, action, null, value);
    }
}
