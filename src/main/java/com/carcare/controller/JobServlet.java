package com.carcare.controller;
import jakarta.servlet.annotation.WebServlet;
@WebServlet(name="JobServlet", urlPatterns={"/jobs"})

public class JobServlet extends WorkOrderController { private static final long serialVersionUID=1L; }
