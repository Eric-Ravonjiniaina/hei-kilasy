package hei.school;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

@Component
public class SimulatedSmsSender implements SmsSender {

    @Override
    public void send(String phone, String title, BigDecimal grade) {
        if (phone == null || phone.isBlank()) {
            System.err.println("SMS non envoyé : numéro de téléphone de l'étudiant absent");
            return;
        }
        String formattedGrade = grade.stripTrailingZeros()
                .toPlainString()
                .replace('.', ',');
        System.out.println("[SMS] " + phone + " : Votre note pour « " + title
                + " » est disponible : " + formattedGrade + "/20.");
    }
}
