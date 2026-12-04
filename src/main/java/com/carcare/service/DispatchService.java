package com.carcare.service;

import com.carcare.dal.BookingDAO;
import com.carcare.dal.DispatchDAO;
import com.carcare.model.Assignment;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Service: DispatchService
 * Điều phối khoang dịch vụ & kỹ thuật viên cho xưởng chăm sóc xe.
 */
public class DispatchService {

    private final DispatchDAO dispatchDAO;

    public DispatchService() {
        this.dispatchDAO = new DispatchDAO();
    }

    public DispatchService(DispatchDAO dispatchDAO) {
        this.dispatchDAO = dispatchDAO;
    }

    public boolean assignTechnicianAndBay(Assignment assignment) {
        if (assignment == null) {
            return false;
        }
        return dispatchDAO.insert(assignment);
    }

    public List<Map<String, Object>> getLiveBaysOverview() {
        return dispatchDAO.getLiveBaysOverview();
    }

    public List<Map<String, Object>> getDispatchableBookings(LocalDate dateFilter) {
        return dispatchDAO.getDispatchableBookings(dateFilter);
    }

    public List<Map<String, Object>> getAssignmentsByBooking(int bookingId) {
        return dispatchDAO.getAssignmentsByBooking(bookingId);
    }

    public List<Map<String, Object>> getAssignmentsForDate(LocalDate date) {
        return dispatchDAO.getAssignmentsForDate(date);
    }

    public List<Map<String, Object>> getActiveTechnicians() {
        return dispatchDAO.getActiveTechnicians();
    }

    public List<BookingDAO.StageWindow> getStagesForBooking(int bookingId) {
        return dispatchDAO.getStagesForBooking(bookingId);
    }

    public String assignStage(int bookingId, int bayId, int technicianId,
                              LocalDateTime startTime, LocalDateTime endTime,
                              String requiredBayType, List<Integer> stageServiceIds,
                              int actorUserId) {
        return dispatchDAO.assignOrReassignStage(
                bookingId, null, bayId, technicianId, startTime, endTime,
                requiredBayType, stageServiceIds, actorUserId);
    }

    public String reassignStage(int bookingId, int existingAssignmentId,
                                int bayId, int technicianId,
                                LocalDateTime startTime, LocalDateTime endTime,
                                String requiredBayType, List<Integer> stageServiceIds,
                                int actorUserId) {
        return dispatchDAO.assignOrReassignStage(
                bookingId, existingAssignmentId, bayId, technicianId, startTime, endTime,
                requiredBayType, stageServiceIds, actorUserId);
    }

    public String autoAssignBooking(int bookingId, int actorUserId) {
        return dispatchDAO.autoAssignBooking(bookingId, actorUserId);
    }
}
