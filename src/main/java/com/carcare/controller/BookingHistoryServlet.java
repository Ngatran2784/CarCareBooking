package com.carcare.controller;

import com.carcare.dal.BookingDAO;
import com.carcare.dal.CustomerDAO;
import com.carcare.model.Customer;
import com.carcare.model.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Customer booking tracking and history; staff can use it to review bookings. */
@WebServlet(name = "BookingHistoryServlet", urlPatterns = {"/booking-history"})
public class BookingHistoryServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private final BookingDAO bookingDAO = new BookingDAO();
    private final CustomerDAO customerDAO = new CustomerDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("currentUser");
        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }

        boolean staff = isStaff(user);
        if (!staff && !user.hasRole("CUSTOMER")) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String action = request.getParameter("action");
        if ("detail".equals(action)) {
            int bookingId;
            try {
                bookingId = Integer.parseInt(request.getParameter("id"));
                if (bookingId <= 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
            response.sendRedirect(request.getContextPath()
                    + "/bookings?action=detail&id=" + bookingId);
            return;
        }

        Integer customerId = null;
        if (!staff) {
            Customer customer = customerDAO.findByUserId(user.getUserId());
            // Keep an absent profile scoped to no rows, never to all customers.
            customerId = customer == null ? -1 : customer.getCustomerId();
        }

        String keyword = request.getParameter("keyword");
        String date = request.getParameter("date");
        String status = request.getParameter("status");
        List<Map<String, Object>> historyList = bookingDAO.findForList(
                customerId, keyword, date, status);

        request.setAttribute("historyList", historyList == null
                ? new ArrayList<>() : historyList);
        request.setAttribute("isCustomer", !staff);
        request.setAttribute("keyword", keyword);
        request.setAttribute("selectedDate", date);
        request.setAttribute("selectedStatus", status);
        request.setAttribute("moduleName", "BookingHistory");
        request.setAttribute("pageTitle", "Theo dõi và lịch sử đặt lịch - CarCareBooking");
        request.getRequestDispatcher("/WEB-INF/views/booking/history.jsp")
                .forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
    }

    private boolean isStaff(User user) {
        return user.hasRole("ADMIN") || user.hasRole("MANAGER")
                || user.hasRole("RECEPTIONIST");
    }
}
