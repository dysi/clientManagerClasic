package com.dysi.AngryBoxClientManager.payments;

import com.dysi.AngryBoxClientManager.models.ClientAccountBalance;
import com.dysi.AngryBoxClientManager.models.PaymentStatus;
import com.dysi.AngryBoxClientManager.repositories.ClientAccountBalanceRepository;
import com.dysi.AngryBoxClientManager.repositories.PaymentRepository;
import com.dysi.AngryBoxClientManager.servicesImpl.LicenseAccountService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import static org.mockito.Mockito.*;

/** Estados y textos del indicador remoto, sin JUnit ni cambios en base de datos. */
public class LicenseAccountMessageCheck {
    public static void main(String[] args) {
        ClientAccountBalanceRepository balances = mock(ClientAccountBalanceRepository.class);
        PaymentRepository payments = mock(PaymentRepository.class);
        ClientAccountBalance balance = new ClientAccountBalance();
        balance.setAmount(BigDecimal.ZERO);
        balance.setSynchronizedAt(LocalDateTime.now());
        when(balances.findByClientIdAndRemoveDateIsNull(1L)).thenReturn(Optional.of(balance));
        LicenseAccountService service = new LicenseAccountService(balances, payments, "America/Argentina/Buenos_Aires");
        ZoneId zone = ZoneId.of("America/Argentina/Buenos_Aires");
        ObjectMapper mapper = new ObjectMapper();
        long[] days = {7, 5, 1, 0, -1, -3};
        String[] colors = {"VERDE", "AMARILLO", "AMARILLO", "AMARILLO", "AMARILLO", "AMARILLO"};
        String[] texts = {"en 7 días", "en 5 días", "vence mañana", "vence hoy", "hace 1 día", "hace 3 días"};
        for (int i = 0; i < days.length; i++) {
            ObjectNode response = mapper.createObjectNode();
            LocalDate date = LocalDate.now(zone).plusDays(days[i]);
            response.putArray("licenseStatuses").addObject()
                    .put("lockDate", date.atStartOfDay(zone).toInstant().toEpochMilli()).put("forcedLock", false);
            service.append(response, 1L, 5);
            JsonNode account = response.path("estadoCuenta");
            check(colors[i].equals(account.path("color").asText()), "Color para " + days[i]);
            check(account.path("mensaje").asText().contains(texts[i]), "Mensaje exacto para " + days[i]);
            check(account.path("mensaje").asText().contains(date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))), "Fecha española");
            check(!account.path("mensaje").asText().contains("15 días"), "Sin umbral fijo");
            if (days[i] == 7) {
                check("Al día".equals(account.path("etiqueta").asText()), "Siete dias con umbral cinco");
                service.append(response, 1L, 7);
                check("AMARILLO".equals(response.path("estadoCuenta").path("color").asText()), "Umbral inclusivo configurable");
                balance.setAmount(BigDecimal.TEN);
                service.append(response, 1L, 5);
                check("AMARILLO".equals(response.path("estadoCuenta").path("color").asText()), "Deuda fuera del umbral");
                service.append(response, 1L, 7);
                check("ROJO".equals(response.path("estadoCuenta").path("color").asText()), "Deuda dentro del umbral");
                when(payments.countByClientIdAndStatusAndRemoveDateIsNull(1L, PaymentStatus.PENDIENTE)).thenReturn(1L);
                service.append(response, 1L, 7);
                check("AZUL".equals(response.path("estadoCuenta").path("color").asText()), "Prioridad del pago pendiente");
                when(payments.countByClientIdAndStatusAndRemoveDateIsNull(1L, PaymentStatus.PENDIENTE)).thenReturn(0L);
                balance.setAmount(BigDecimal.ZERO);
                ((ObjectNode) response.path("licenseStatuses").path(0)).put("forcedLock", true);
                service.append(response, 1L, 5);
                check("ROJO".equals(response.path("estadoCuenta").path("color").asText()), "Prioridad del bloqueo");
            }
        }
        ObjectNode missing = mapper.createObjectNode();
        service.append(missing, 1L, 5);
        check("AMARILLO".equals(missing.path("estadoCuenta").path("color").asText()), "Fecha desconocida");
        check(missing.path("estadoCuenta").path("mensaje").asText().contains("No disponemos de la fecha"), "No inventar vencimiento");
        System.out.println("OK: umbral 5/7, vencida/hoy/mañana/futura, fechas, deuda, pago pendiente y bloqueo.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
