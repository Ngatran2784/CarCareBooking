package com.carcare.controller;

import com.carcare.dal.NotificationDAO;
import com.carcare.model.Notification;
import com.carcare.model.User;
import com.carcare.util.CsrfUtil;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.List;

/**
 * Controller: NotificationServlet
 * Hiển thị và đánh dấu đã đọc thông báo hệ thống của người dùng đang đăng nhập.
 */
@WebServlet(name = "NotificationServlet", urlPatterns = {"/notifications"})
public class NotificationServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private final NotificationDAO notificationDAO = new NotificationDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        User currentUser = session != null ? (User) session.getAttribute("currentUser") : null;
        if (currentUser == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }

        List<Notification> notifications = notificationDAO.findByUserId(currentUser.getUserId());
        int unreadCount = notificationDAO.countUnread(currentUser.getUserId());
        request.setAttribute("notifications", notifications);
        request.setAttribute("unreadCount", unreadCount);
        request.setAttribute("pageTitle", "Thông báo hệ thống - CarCareBooking");
        request.getRequestDispatcher("/WEB-INF/views/notification/list.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        User currentUser = session != null ? (User) session.getAttribute("currentUser") : null;
        if (currentUser == null) {
            response.sendRedirect(request.getContextPath() + "/auth?action=login");
            return;
        }
        if (!CsrfUtil.validateToken(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String action = request.getParameter("action");
        if ("markAllRead".equalsIgnoreCase(action)) {
            notificationDAO.markAllRead(currentUser.getUserId());
        } else if ("markRead".equalsIgnoreCase(action)) {
            try {
                int id = Integer.parseInt(request.getParameter("notificationId").trim());
                notificationDAO.markRead(id, currentUser.getUserId());
            } catch (RuntimeException ignored) {}
        }
        response.sendRedirect(request.getContextPath() + "/notifications");
    }
}
