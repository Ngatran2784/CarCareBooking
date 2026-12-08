package com.carcare;

import com.carcare.model.User;
import com.carcare.service.AuditLogService;
import com.carcare.service.WorkflowAccess;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkflowAccessTest {
    @Test void qcRequiresIndependentLoggedInStaffAndPendingStateForEveryRole() {
        for (String role : List.of("ADMIN", "MANAGER", "TECHNICIAN", "RECEPTIONIST", "CUSTOMER")) {
            User actor = AuditLogService.actorOf(100, "actor", role);
            boolean allowedRole = List.of("ADMIN", "MANAGER", "TECHNICIAN").contains(role);
            assertEquals(allowedRole, WorkflowAccess.canQc(actor, 7, false, "QC_PENDING"), role);
            assertFalse(WorkflowAccess.canQc(actor, 7, true, "QC_PENDING"), role + " self-QC");
            assertFalse(WorkflowAccess.canQc(actor, 0, false, "QC_PENDING"), role + " inactive staff");
            for (String state : List.of("CREATED", "INSPECTING", "IN_SERVICE", "QC_PASSED", "DONE")) {
                assertFalse(WorkflowAccess.canQc(actor, 7, false, state), role + " " + state);
            }
        }
        assertFalse(WorkflowAccess.canQc(null, 7, false, "QC_PENDING"));
    }

    @Test void independentCheckerCannotWorkOnUnassignedJob() {
        User tech = AuditLogService.actorOf(100, "tech", "TECHNICIAN");
        List<Map<String, Object>> assignments = List.of(Map.of("technician_id", 7));
        assertTrue(WorkflowAccess.canWork(tech, 7, assignments));
        assertFalse(WorkflowAccess.canWork(tech, 100, assignments)); // staff ID != user ID
        assertFalse(WorkflowAccess.canWork(tech, 8, assignments));
        assertFalse(WorkflowAccess.canWork(tech, 7, List.of()));
        assertFalse(WorkflowAccess.canWork(AuditLogService.actorOf(2, "desk", "RECEPTIONIST"), 7, assignments));
        assertTrue(WorkflowAccess.canWork(AuditLogService.actorOf(3, "manager", "MANAGER"), 9, assignments));
    }
}
