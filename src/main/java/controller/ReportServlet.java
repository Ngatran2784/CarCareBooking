package controller;

import common.ValidationUtil;
import model.bean.User;
import model.dao.ReportDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Controller: ReportServlet
 * Báo cáo thống kê doanh thu, lượt dịch vụ, công suất khoang và năng suất kỹ thuật viên.
 * Chỉ dành cho ADMIN và MANAGER.
 * Mapping: /reports
 */
@WebServlet(name = "ReportServlet", urlPatterns = {"/reports"})
public class ReportServlet extends BaseServlet {

    private final ReportDAO reportDAO = new ReportDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        User currentUser = currentUser(request);

        if (!currentUser.hasRole("ADMIN") && !currentUser.hasRole("MANAGER")) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            view(request, response, "error/403.jsp");
            return;
        }

        LocalDate today = LocalDate.now();
        String preset = request.getParameter("preset");
        LocalDate fromDate = ValidationUtil.parseDate(request.getParameter("fromDate"));
        LocalDate toDate = ValidationUtil.parseDate(request.getParameter("toDate"));

        if (preset != null && !preset.isBlank()) {
            switch (preset.toLowerCase()) {
                case "7d":
                    fromDate = today.minusDays(6);
                    toDate = today;
                    break;
                case "month":
                    fromDate = today.withDayOfMonth(1);
                    toDate = today;
                    break;
                case "year":
                    fromDate = today.withDayOfYear(1);
                    toDate = today;
                    break;
                case "30d":
                default:
                    fromDate = today.minusDays(29);
                    toDate = today;
                    break;
            }
        } else {
            if (toDate == null) {
                toDate = today;
            }
            if (fromDate == null) {
                fromDate = toDate.minusDays(29);
            }
        }

        if (fromDate.isAfter(toDate)) {
            LocalDate tmp = fromDate;
            fromDate = toDate;
            toDate = tmp;
        }

        Map<String, Object> overview = reportDAO.getRevenueOverview(fromDate, toDate);
        List<Map<String, Object>> revenueByDate = reportDAO.getRevenueByDate(fromDate, toDate);
        List<Map<String, Object>> revenueByMethod = reportDAO.getRevenueByPaymentMethod(fromDate, toDate);
        List<Map<String, Object>> serviceBreakdown = reportDAO.getServiceBreakdown(fromDate, toDate);
        List<Map<String, Object>> bayUtilization = reportDAO.getBayUtilization(fromDate, toDate);
        List<Map<String, Object>> techProductivity = reportDAO.getTechnicianProductivity(fromDate, toDate);
        Map<String, Object> satisfaction = reportDAO.getSatisfactionSummary(fromDate, toDate);

        // Tính tỷ lệ sử dụng khoang trung bình
        double avgBayUtilization = 0.0;
        if (!bayUtilization.isEmpty()) {
            double sum = 0.0;
            for (Map<String, Object> b : bayUtilization) {
                sum += (double) b.get("utilizationPct");
            }
            avgBayUtilization = Math.round((sum / bayUtilization.size()) * 10.0) / 10.0;
        }

        attrs(request, "fromDate", fromDate.toString(), "toDate", toDate.toString(), "preset", preset != null ? preset : "",
                "overview", overview, "revenueByDate", revenueByDate, "revenueByMethod", revenueByMethod,
                "serviceBreakdown", serviceBreakdown, "bayUtilization", bayUtilization,
                "avgBayUtilization", avgBayUtilization, "techProductivity", techProductivity, "satisfaction", satisfaction);

        view(request, response, "report/dashboard.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }
}
