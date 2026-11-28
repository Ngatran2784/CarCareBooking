package com.carcare.controller;

import com.carcare.dal.ServiceDAO;
import com.carcare.model.Service;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * Controller: ServiceServlet
 * Quản lý & Hiển thị Bảng giá dịch vụ chăm sóc xe
 * Mapping: /services
 */
@WebServlet(name = "ServiceServlet", urlPatterns = {"/services"})
public class ServiceServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private ServiceDAO serviceDAO;

    @Override
    public void init() throws ServletException {
        super.init();
        this.serviceDAO = new ServiceDAO();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String action = request.getParameter("action");
        if (action == null) {
            action = "list";
        }

        List<Service> serviceList = serviceDAO.findAll();
        request.setAttribute("serviceList", serviceList);
        request.setAttribute("moduleName", "Service");
        request.setAttribute("action", action);

        request.getRequestDispatcher("/WEB-INF/views/service/list.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }
}
