package com.carcare.service;

import java.math.BigDecimal;
import java.util.Set;

public final class WorkOrderRules {
    private WorkOrderRules() {}
    public static String text(String value,int max,boolean required) {
        String v=value==null?"":value.trim();
        if((required && v.isEmpty()) || v.length()>max) throw new IllegalArgumentException("Nội dung bắt buộc hoặc vượt giới hạn " + max + " ký tự.");
        return v;
    }
    public static void intake(int odo,String fuel) {
        if(odo<0 || odo>9999999) throw new IllegalArgumentException("ODO phải từ 0 đến 9.999.999 km.");
        if(!Set.of("EMPTY","QUARTER","HALF","THREE_QUARTERS","FULL").contains(fuel)) throw new IllegalArgumentException("Mức nhiên liệu không hợp lệ.");
    }
    public static BigDecimal price(String value) {
        try {
            BigDecimal p=new BigDecimal(value);
            if(p.signum()<0 || p.compareTo(new BigDecimal("9999999999.99"))>0 || p.scale()>2) throw new NumberFormatException();
            return p;
        } catch(RuntimeException e) { throw new IllegalArgumentException("Chi phí phải là số không âm, tối đa hai chữ số thập phân."); }
    }
    public static void require(boolean condition,String message) {
        if(!condition) throw new IllegalArgumentException(message);
    }
}