package com.carcare.controller;

import com.carcare.dal.StaffDAO;
import com.carcare.model.Staff;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * Controller: StaffServlet
 * Quản lý Nhân sự & Kỹ thuật viên
 * Mapping: /staff
 */
@WebServlet(name = "StaffServlet", urlPatterns = {"/staff"})
public class StaffServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private StaffDAO staffDAO;

    @Override
    public void init() throws ServletException {
        super.init();
        this.staffDAO = new StaffDAO();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String action = request.getParameter("action");
        if (action == null) {
            action = "list";
        }

        List<Staff> staffList = staffDAO.findAll();
        request.setAttribute("staffList", staffList);
        request.setAttribute("moduleName", "Staff");
        request.setAttribute("action", action);

        request.getRequestDispatcher("/WEB-INF/views/staff/list.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        doGet(request, response);
    }
}
