package com.carcare;

import com.carcare.controller.WorkOrderController;
import com.carcare.service.WorkOrderRules;
import java.io.ByteArrayOutputStream;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkOrderValidationTest {
    @Test void rejectsNegativeOrOverflowingOdometerAndUnknownFuel() {
        assertThrows(IllegalArgumentException.class,()->WorkOrderRules.intake(-1,"FULL"));
        assertThrows(IllegalArgumentException.class,()->WorkOrderRules.intake(10000000,"FULL"));
        assertThrows(IllegalArgumentException.class,()->WorkOrderRules.intake(0,"unknown"));
        assertDoesNotThrow(()->WorkOrderRules.intake(9999999,"HALF"));
    }
    @Test void preservesQuotedCurrencyWithoutRounding() {
        assertEquals("123456.78",WorkOrderRules.price("123456.78").toPlainString());
        for(String v:new String[]{"-1","1.001","99999999999","NaN","","1e100"})
            assertThrows(IllegalArgumentException.class,()->WorkOrderRules.price(v));
    }
    @Test void requiresConditionAndBoundsNotes() {
        assertThrows(IllegalArgumentException.class,()->WorkOrderRules.text(" ",5000,true));
        assertThrows(IllegalArgumentException.class,()->WorkOrderRules.text("a".repeat(5001),5000,true));
        assertEquals("scratch",WorkOrderRules.text(" scratch ",5000,true));
    }
    @Test void acceptsDecodedPngAndJpeg() throws Exception {
        BufferedImage image=new BufferedImage(8,8,BufferedImage.TYPE_INT_RGB);
        for(String format:new String[]{"png","jpg"}) {
            ByteArrayOutputStream out=new ByteArrayOutputStream(); ImageIO.write(image,format,out);
            assertEquals(format,WorkOrderController.validateImage(out.toByteArray(),format.equals("png")?"image/png":"image/jpeg"));
        }
    }
    @Test void rejectsForgedImageAndMismatchedMime() throws Exception {
        assertThrows(IllegalArgumentException.class,()->WorkOrderController.validateImage("<script>alert(1)</script>".getBytes(),"image/png"));
        ByteArrayOutputStream out=new ByteArrayOutputStream();ImageIO.write(new BufferedImage(8,8,BufferedImage.TYPE_INT_RGB),"png",out);
        assertThrows(IllegalArgumentException.class,()->WorkOrderController.validateImage(out.toByteArray(),"image/jpeg"));
    }
    @Test void rejectsOversizedAndEmptyPhoto() {
        assertThrows(IllegalArgumentException.class,()->WorkOrderController.validateImage(new byte[5242881],"image/jpeg"));
        assertThrows(IllegalArgumentException.class,()->WorkOrderController.validateImage(new byte[0],"image/jpeg"));
    }
}