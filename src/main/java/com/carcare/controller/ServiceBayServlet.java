package com.carcare.controller;

import com.carcare.dal.ServiceBayDAO;
import com.carcare.model.ServiceBay;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * Controller: ServiceBayServlet
 * Quản lý Khoang và Cầu dịch vụ
 * Mapping: /bays
 */
@WebServlet(name = "ServiceBayServlet", urlPatterns = {"/bays"})
public class ServiceBayServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private ServiceBayDAO serviceBayDAO;

    @Override
    public void init() throws ServletException {
        super.init();
        this.serviceBayDAO = new ServiceBayDAO();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String action = request.getParameter("action");
        if (action == null) {
            action = "list";
        }

        List<ServiceBay> bayList = serviceBayDAO.findAll();
        request.setAttribute("bayList", bayList);
        request.setAttribute("moduleName", "ServiceBay");
        request.setAttribute("action", action);

        request.getRequestDispatcher("/WEB-INF/views/bay/list.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }
}
