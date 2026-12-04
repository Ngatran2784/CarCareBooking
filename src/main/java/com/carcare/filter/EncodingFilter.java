package com.carcare.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;

/**
 * Filter thiết lập mã hóa UTF-8 cho Request và Response động.
 * Được khai báo thứ tự chạy đầu tiên trong WEB-INF/web.xml.
 * Bỏ qua response.setCharacterEncoding đối với tài nguyên tĩnh (/assets/*)
 * để tránh DefaultServlet chuyển mã kép trên JVM Windows (Cp1252 -> UTF-8).
 */
public class EncodingFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {}

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        request.setCharacterEncoding("UTF-8");
        boolean isStatic = false;
        if (request instanceof HttpServletRequest req) {
            String uri = req.getRequestURI();
            String ctx = req.getContextPath();
            String path = uri.substring(ctx.length());
            if (path.startsWith("/assets/")) {
                isStatic = true;
            }
        }
        if (!isStatic) {
            response.setCharacterEncoding("UTF-8");
        }
        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {}
}
