package com.carcare.controller;
import jakarta.servlet.annotation.WebServlet;
@WebServlet(name="AdditionalServiceServlet", urlPatterns={"/additional-services"})

public class AdditionalServiceServlet extends WorkOrderController { private static final long serialVersionUID=1L; }
