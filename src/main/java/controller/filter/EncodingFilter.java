package controller.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;

/**
 * Filter thiết lập mã hóa UTF-8 cho Request và Response động.
 * Được khai báo thứ tự chạy đầu tiên trong WEB-INF/web.xml.
 * Bỏ qua response.setCharacterEncoding đối với tài nguyên tĩnh (/css, /js, /img)
 * để tránh DefaultServlet chuyển mã kép trên JVM Windows (Cp1252 -> UTF-8).
 */
public class EncodingFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        request.setCharacterEncoding("UTF-8");
        boolean isStatic = false;
        if (request instanceof HttpServletRequest req) {
            String path = req.getRequestURI().substring(req.getContextPath().length());
            isStatic = AuthFilter.isStaticResource(path);
        }
        if (!isStatic) {
            response.setCharacterEncoding("UTF-8");
        }
        chain.doFilter(request, response);
    }
}
