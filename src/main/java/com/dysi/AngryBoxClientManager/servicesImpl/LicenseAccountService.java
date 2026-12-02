package com.dysi.AngryBoxClientManager.servicesImpl;

import com.dysi.AngryBoxClientManager.models.ClientAccountBalance;
import com.dysi.AngryBoxClientManager.models.PaymentStatus;
import com.dysi.AngryBoxClientManager.repositories.ClientAccountBalanceRepository;
import com.dysi.AngryBoxClientManager.repositories.PaymentRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Situación informativa de la cuenta: no modifica saldo, pagos ni habilitación de licencia. */
@Service
@Transactional(readOnly = true)
public class LicenseAccountService {
    private final ClientAccountBalanceRepository balances;
    private final PaymentRepository payments;
    private final ZoneId zone;

    public LicenseAccountService(ClientAccountBalanceRepository balances, PaymentRepository payments,
            @Value("${portal.review.time-zone:America/Argentina/Buenos_Aires}") String zone) {
        this.balances = balances;
        this.payments = payments;
        this.zone = ZoneId.of(zone);
    }

    public void append(ObjectNode response, Long clientId, int noticeDays) {
        ObjectNode account = response.putObject("estadoCuenta");
        ClientAccountBalance balance = balances.findByClientIdAndRemoveDateIsNull(clientId).orElse(null);
        long pending = payments.countByClientIdAndStatusAndRemoveDateIsNull(clientId, PaymentStatus.PENDIENTE);
        account.put("saldoDisponible", balance != null);
        account.put("pagosPendientes", pending);
        if (balance == null) {
            account.putNull("saldo");
            account.putNull("deuda");
            account.putNull("tieneDeuda");
            account.putNull("moneda");
            account.putNull("saldoActualizadoEn");
        } else {
            account.put("saldo", balance.getAmount());
            account.put("deuda", balance.getAmount().max(BigDecimal.ZERO));
            account.put("tieneDeuda", balance.getAmount().signum() > 0);
            account.put("moneda", balance.getCurrency().name());
            account.put("saldoActualizadoEn", balance.getSynchronizedAt().toString());
        }
        // La respuesta ya contiene la fecha efectiva y el primer estado resueltos por licenciamiento.
        JsonNode state = response.path("licenseStatuses").path(0);
        boolean forced = state.path("forcedLock").asBoolean(false);
        Long days = null;
        LocalDate expiry = null;
        if (state.path("lockDate").isIntegralNumber()) {
            expiry = Instant.ofEpochMilli(state.path("lockDate").asLong()).atZone(zone).toLocalDate();
            days = ChronoUnit.DAYS.between(LocalDate.now(zone), expiry);
        }
        account.put("bloqueoForzado", forced);
        if (days == null) {
            account.putNull("diasHastaBloqueo");
        } else {
            account.put("diasHastaBloqueo", days);
        }
        boolean debt = balance != null && balance.getAmount().signum() > 0;
        String validity = expiry == null ? "No disponemos de la fecha de vencimiento de la licencia."
                : describeValidity(expiry, days);
        // El indicador usa el mismo umbral global que recibe Angrybox; no decide la habilitacion.
        if (debt && pending > 0) {
            signal(account, "AZUL", "En proceso de revisión",
                    "Tenés deuda informada y un pago pendiente de aprobación. " + validity
                    + " La presentación del pago no cancela el saldo ni habilita automáticamente la licencia."
                    + (forced ? " La licencia mantiene un bloqueo administrativo." : ""));
        } else if (forced) {
            signal(account, "ROJO", "Requiere revisión",
                    "La licencia tiene un bloqueo administrativo. " + validity + " Contactanos para revisar tu situación.");
        } else if (balance == null || days == null) {
            signal(account, "AMARILLO", "Sin información completa",
                    (balance == null ? "No disponemos del saldo de tu cuenta. " : (debt ? "Tenés deuda informada. " : "No tenés deuda informada. "))
                    + validity + " Consultá el portal o contactanos para revisar tu cuenta.");
        } else if (debt) {
            signal(account, days <= noticeDays ? "ROJO" : "AMARILLO", "Requiere revisión",
                    "Tenés deuda informada. " + validity + " Revisá tu cuenta e informá el pago para regularizarla.");
        } else if (days <= noticeDays) {
            signal(account, "AMARILLO", "Requiere revisión",
                    "No tenés deuda informada. " + validity + " Revisá su vigencia.");
        } else {
            signal(account, "VERDE", "Al día", "No tenés deuda informada. " + validity);
        }
        // Contrato reservado para avisos futuros; actualmente no se generan mensajes.
        response.putArray("mensajes");
    }

    /** Distingue fechas pasadas, hoy y vigencia futura en la zona comercial configurada. */
    private String describeValidity(LocalDate expiry, long days) {
        String date = expiry.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        if (days < 0) {
            long elapsed = -days;
            return "Tu licencia venció el " + date + " (hace " + elapsed + (elapsed == 1 ? " día)." : " días).");
        }
        if (days == 0) {
            return "Tu licencia vence hoy, " + date + ".";
        }
        if (days == 1) {
            return "Tu licencia vence mañana, " + date + ".";
        }
        return "Tu licencia vence el " + date + " (en " + days + " días).";
    }

    private void signal(ObjectNode account, String color, String label, String message) {
        account.put("color", color);
        account.put("etiqueta", label);
        account.put("mensaje", message);
    }
}
