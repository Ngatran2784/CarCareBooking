package com.carcare.controller;
import jakarta.servlet.annotation.WebServlet;
@WebServlet(name="CheckInServlet", urlPatterns={"/checkin"})
@jakarta.servlet.annotation.MultipartConfig(maxFileSize=5242880, maxRequestSize=23068672, fileSizeThreshold=1048576)
public class CheckInServlet extends WorkOrderController { private static final long serialVersionUID=1L; }
