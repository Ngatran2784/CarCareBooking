package controller;

import model.bean.Notification;
import model.bean.User;
import model.dao.NotificationDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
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
public class NotificationServlet extends BaseServlet {
    private final NotificationDAO notificationDAO = new NotificationDAO();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        User currentUser = session != null ? (User) session.getAttribute("currentUser") : null;

        List<Notification> notifications = notificationDAO.findByUserId(currentUser.getUserId());
        int unreadCount = notificationDAO.countUnread(currentUser.getUserId());
        attrs(request, "notifications", notifications, "unreadCount", unreadCount,
                "pageTitle", "Thông báo hệ thống - CarCareBooking");
        view(request, response, "notification/list.jsp");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        User currentUser = session != null ? (User) session.getAttribute("currentUser") : null;

        String action = request.getParameter("action");
        if ("markAllRead".equalsIgnoreCase(action)) {
            notificationDAO.markAllRead(currentUser.getUserId());
        } else if ("markRead".equalsIgnoreCase(action)) {
            try {
                int id = Integer.parseInt(request.getParameter("notificationId").trim());
                notificationDAO.markRead(id, currentUser.getUserId());
            } catch (RuntimeException ignored) {}
        }
        redirect(request, response, "/notifications");
    }
}
