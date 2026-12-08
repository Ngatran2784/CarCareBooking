package com.carcare.service;

import com.carcare.model.User;
import com.carcare.util.SecurityUtil;
import java.util.List;
import java.util.Map;

/** Shared decisions for rendering forms and validating commands. IDs are staff IDs, not user IDs. */
public final class WorkflowAccess {
    private WorkflowAccess() {}

    public static boolean supervisor(User user) {
        return user != null && (user.hasRole("ADMIN") || user.hasRole("MANAGER"));
    }

    public static boolean assigned(List<Map<String, Object>> assignments, int staffId) {
        return staffId > 0 && assignments.stream().anyMatch(a ->
                a.get("technician_id") instanceof Number
                && ((Number) a.get("technician_id")).intValue() == staffId);
    }

    public static boolean canWork(User user, int staffId, List<Map<String, Object>> assignments) {
        return !assignments.isEmpty() && (supervisor(user)
                || (user != null && user.hasRole("TECHNICIAN") && assigned(assignments, staffId)));
    }

    public static boolean canQc(User user, int staffId, boolean participated, String status) {
        return user != null && staffId > 0 && "QC_PENDING".equals(status) && !participated
                && (supervisor(user) || user.hasRole("TECHNICIAN"));
    }

    public static void requireFrontDesk(User user) {
        if (!SecurityUtil.isFrontDesk(user)) {
            throw new IllegalArgumentException("Chỉ bộ phận điều hành được thực hiện thao tác này.");
        }
    }
}
