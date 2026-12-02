package com.carcare.controller;
import jakarta.servlet.annotation.WebServlet;
@WebServlet(name="QualityCheckServlet", urlPatterns={"/quality-checks"})

public class QualityCheckServlet extends WorkOrderController { private static final long serialVersionUID=1L; }
