package hei.school;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SmsSenderTest {

    @Test
    void simulatedSmsUsesProfilePhoneAndGrade() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream previous = System.out;
        System.setOut(new PrintStream(output));
        try {
            new SimulatedSmsSender().send("+261 34 00 000 00", "Tri à bulles", new BigDecimal("14.40"));
        } finally {
            System.setOut(previous);
        }

        assertTrue(output.toString().contains(
                "[SMS] +261 34 00 000 00 : Votre note pour « Tri à bulles » est disponible : 14,4/20."));
    }

    @Test
    void simulatedSmsDoesNotThrowWhenPhoneIsMissing() {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        PrintStream previous = System.err;
        System.setErr(new PrintStream(output));
        try {
            new SimulatedSmsSender().send(null, "Tri à bulles", new BigDecimal("14.4"));
        } finally {
            System.setErr(previous);
        }

        assertTrue(output.toString().contains("numéro de téléphone"));
    }

    @Test
    void smsFailureDoesNotCancelGradeOrEmail() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        JavaMailSender mailSender = mock(JavaMailSender.class);
        SmsSender failingSms = mock(SmsSender.class);

        Map<String, Object> row = Map.of(
                "title", "Tri à bulles",
                "deadline", Date.valueOf(LocalDate.of(2026, 11, 10)),
                "max_points", new BigDecimal("20"),
                "submitted_at", Timestamp.valueOf("2026-11-11 02:00:00"),
                "full_name", "Alice Martin",
                "email", "alice@etu.kilasy.test",
                "phone", "+261 34 00 000 01");
        when(jdbcTemplate.queryForList(
                "SELECT s.*, e.title, e.deadline, e.max_points, st.full_name, st.email, st.phone "
                        + "FROM submission s JOIN exercise e ON e.id = s.exercise_id JOIN student st ON st.id = s.student_id "
                        + "WHERE s.id = ?", 2L)).thenReturn(List.of(row));

        org.mockito.Mockito.doThrow(new RuntimeException("SMS indisponible"))
                .when(failingSms).send("+261 34 00 000 01", "Tri à bulles", new BigDecimal("14.40"));

        SubmissionController controller = new SubmissionController();
        ReflectionTestUtils.setField(controller, "jdbcTemplate", jdbcTemplate);
        ReflectionTestUtils.setField(controller, "mailSender", mailSender);
        ReflectionTestUtils.setField(controller, "smsSender", failingSms);

        ResponseEntity<?> response = controller.grade(2L,
                Map.of("points", 16, "feedback", "Bien travaillé"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(jdbcTemplate).update(
                "UPDATE submission SET raw_points = ?, feedback = ?, graded_at = now() WHERE id = ?",
                new BigDecimal("16"), "Bien travaillé", 2L);
        verify(mailSender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));
    }
}
