package com.carcare.controller;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;

import com.carcare.dal.DBContext;
import com.carcare.dal.ReportDAO;
import com.carcare.model.User;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Controller: HomeServlet
 * Hiển thị Bảng điều khiển nghiệp vụ (Dashboard) cho hệ thống quản lý chăm sóc xe.
 * Mapping: /home
 */
@WebServlet(name = "HomeServlet", urlPatterns = {"/home"})
public class HomeServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private ReportDAO reportDAO;

    @Override
    public void init() throws ServletException {
        super.init();
        this.reportDAO = new ReportDAO();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // Kiểm tra an toàn trạng thái kết nối cơ sở dữ liệu
        boolean dbConnected = DBContext.isDatabaseConnected();
        request.setAttribute("dbConnected", dbConnected);

        // Xác định loại Dashboard theo vai trò (ưu tiên vai trò quyền cao nhất)
        User user = (User) request.getSession().getAttribute("currentUser");
        String dashboardRole = resolveDashboardRole(user);
        request.setAttribute("dashboardRole", dashboardRole);

        // Truy vấn bộ số liệu riêng biệt cho từng vai trò
        switch (dashboardRole) {
            case "ADMIN":
                request.setAttribute("stats", reportDAO.getAdminDashboardStatistics());
                break;
            case "MANAGER":
                LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
                LocalDate weekStart = today.minusDays(6);
                request.setAttribute("dailyRevenue", reportDAO.getRevenueByDate(weekStart, today));
                request.setAttribute("technicianPerformance", reportDAO.getTechnicianProductivity(weekStart, today));
                var bays = reportDAO.getServiceBaysOverview();
                request.setAttribute("stats", reportDAO.getManagerDashboardStatistics(bays));
                request.setAttribute("bays", bays);
                break;
            case "RECEPTIONIST":
                request.setAttribute("stats", reportDAO.getReceptionistDashboardStatistics());
                break;
            case "TECHNICIAN":
                request.setAttribute("stats", reportDAO.getTechnicianStatistics(user.getUserId()));
                break;
            default:
                request.setAttribute("stats", reportDAO.getCustomerStatistics(user == null ? 0 : user.getUserId()));
                break;
        }

        // Chuyển tiếp tới giao diện Dashboard
        request.getRequestDispatcher("/WEB-INF/views/dashboard/index.jsp").forward(request, response);
    }

    /** Chọn Dashboard hiển thị theo vai trò. */
    private String resolveDashboardRole(User user) {
        if (user == null) return "CUSTOMER";
        if (user.hasRole("ADMIN")) return "ADMIN";
        if (user.hasRole("MANAGER")) return "MANAGER";
        if (user.hasRole("RECEPTIONIST")) return "RECEPTIONIST";
        if (user.hasRole("TECHNICIAN")) return "TECHNICIAN";
        return "CUSTOMER";
    }
}
