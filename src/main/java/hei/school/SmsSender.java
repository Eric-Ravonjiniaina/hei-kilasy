package hei.school;

import java.math.BigDecimal;

public interface SmsSender {
    void send(String phone, String title, BigDecimal grade);
}
