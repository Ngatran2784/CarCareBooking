package controller;

import common.SecurityUtil;
import common.ValidationUtil;
import model.bean.User;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Lớp cha của mọi Servlet: gom các thao tác lặp lại (mở view, chuyển trang, đọc tham số).
 * Đăng nhập, phân quyền và CSRF đã được AuthFilter kiểm tra trước khi request tới đây.
 */
public abstract class BaseServlet extends HttpServlet {

    /** Hiển thị JSP trong /WEB-INF/views, ví dụ view(req, res, "vehicle/list.jsp"). */
    protected static void view(HttpServletRequest request, HttpServletResponse response, String page)
            throws ServletException, IOException {
        request.getRequestDispatcher("/WEB-INF/views/" + page).forward(request, response);
    }

    /** Chuyển trang trong ứng dụng, ví dụ redirect(req, res, "/vehicles"). */
    protected static void redirect(HttpServletRequest request, HttpServletResponse response, String path)
            throws IOException {
        response.sendRedirect(request.getContextPath() + path);
    }

    /** Chuyển trang kèm thông báo thành công (tham số msg). */
    protected static void redirectMsg(HttpServletRequest request, HttpServletResponse response,
                                      String path, String message) throws IOException {
        redirect(request, response, withParam(path, "msg", message));
    }

    /** Chuyển trang kèm thông báo lỗi (tham số error). */
    protected static void redirectError(HttpServletRequest request, HttpServletResponse response,
                                        String path, String message) throws IOException {
        redirect(request, response, withParam(path, "error", message));
    }

    private static String withParam(String path, String name, String value) {
        return path + (path.contains("?") ? "&" : "?") + name + "=" + ValidationUtil.urlEncode(value);
    }

    /** Đọc tham số số nguyên, trả 0 nếu thiếu hoặc sai định dạng. */
    protected static int intParam(HttpServletRequest request, String name) {
        return ValidationUtil.parseInt(request.getParameter(name), 0);
    }

    /** Tham số action, mặc định là defaultAction nếu bỏ trống. */
    protected static String action(HttpServletRequest request, String defaultAction) {
        String action = request.getParameter("action");
        return action == null || action.isBlank() ? defaultAction : action.trim().toLowerCase();
    }

    /** Đặt nhiều thuộc tính request theo cặp tên, giá trị. */
    protected static void attrs(HttpServletRequest request, Object... nameValuePairs) {
        for (int i = 0; i + 1 < nameValuePairs.length; i += 2) {
            request.setAttribute((String) nameValuePairs[i], nameValuePairs[i + 1]);
        }
    }

    protected static User currentUser(HttpServletRequest request) {
        return SecurityUtil.getCurrentUser(request);
    }
}
