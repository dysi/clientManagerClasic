package com.dysi.AngryBoxClientManager.payments;

import com.dysi.AngryBoxClientManager.models.*;
import com.dysi.AngryBoxClientManager.servicesImpl.LicenseExtensionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Instant;
import java.util.Collections;
import javax.persistence.EntityManager;
import javax.persistence.TypedQuery;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Comprobacion aislada del contrato v2, sin base ni cambios de pagos o licencias. */
public class LicenseCertificateMetadataCheck {
    public static void main(String[] args) {
        EntityManager em = mock(EntityManager.class);
        @SuppressWarnings("unchecked")
        TypedQuery<LicenseExtensionCertificate> query = mock(TypedQuery.class);
        when(em.createQuery(anyString(), eq(LicenseExtensionCertificate.class))).thenReturn(query);
        when(query.setParameter(anyString(), any())).thenReturn(query);
        when(query.setMaxResults(1)).thenReturn(query);
        ObjectMapper mapper = new ObjectMapper();
        LicenseExtensionService service = new LicenseExtensionService(em, mapper, 72, true, null, null,
                "America/Argentina/Buenos_Aires");
        when(query.getResultList()).thenReturn(Collections.emptyList());
        ObjectNode response = mapper.createObjectNode();
        service.appendCertificate(response, 1L);
        check(!response.path("certificadoExtension").path("activo").asBoolean(), "Sin certificado");
        LicenseExtensionCertificate certificate = new LicenseExtensionCertificate();
        certificate.setOrigin(LicenseExtensionCertificate.Origin.PAYMENT);
        certificate.setStartsAt(Instant.now().minusSeconds(60));
        certificate.setExpiresAt(Instant.now().plusSeconds(60));
        Payment payment = new Payment();
        certificate.setPayment(payment);
        when(query.getResultList()).thenReturn(Collections.singletonList(certificate));
        service.appendCertificate(response, 1L);
        check(response.path("certificadoExtension").path("activo").asBoolean(), "Certificado vigente");
        check(response.path("certificadoExtension").path("pagoPendiente").asBoolean(), "Pago pendiente asociado");
        check(response.path("certificadoExtension").path("vencimiento").asLong() == certificate.getExpiresAt().toEpochMilli(), "Epoch millis");
        payment.decide(PaymentStatus.APROBADO);
        service.appendCertificate(response, 1L);
        check(!response.path("certificadoExtension").path("pagoPendiente").asBoolean(), "Pago aprobado");
        payment.decide(PaymentStatus.RECHAZADO);
        service.appendCertificate(response, 1L);
        check(!response.path("certificadoExtension").path("pagoPendiente").asBoolean(), "Pago rechazado");
        certificate.setOrigin(LicenseExtensionCertificate.Origin.CLIENT_REQUEST);
        certificate.setPayment(null);
        service.appendCertificate(response, 1L);
        check("CLIENT_REQUEST".equals(response.path("certificadoExtension").path("origen").asText()), "Solicitud expresa");
        check(!response.path("certificadoExtension").path("pagoPendiente").asBoolean(), "Solicitud sin pago");
        certificate.setExpiresAt(Instant.now().minusSeconds(1));
        service.appendCertificate(response, 1L);
        check(!response.path("certificadoExtension").path("activo").asBoolean(), "Caducado");
        certificate.setExpiresAt(Instant.now().plusSeconds(60));
        certificate.markRemoved();
        service.appendCertificate(response, 1L);
        check(!response.path("certificadoExtension").path("activo").asBoolean(), "Anulado");
        System.out.println("OK: certificado ausente, pago pendiente/aprobado/rechazado, solicitud expresa, caducidad y anulacion.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
