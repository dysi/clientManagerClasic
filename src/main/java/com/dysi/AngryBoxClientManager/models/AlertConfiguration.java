package com.dysi.AngryBoxClientManager.models;

import javax.persistence.*;

/** Configuracion global de alertas, independiente de las licencias de cada cliente. */
@Entity
@Table(name = "alert_configuration")
public class AlertConfiguration extends AuditableEntity {
    @Id
    @Column(name = "ID")
    private Long id = 1L;

    @Column(name = "LICENSE_EXPIRY_NOTICE_DAYS", nullable = false)
    private int licenseExpiryNoticeDays = 10;

    public Long getId() {
        return id;
    }

    public int getLicenseExpiryNoticeDays() {
        return licenseExpiryNoticeDays;
    }

    public void setLicenseExpiryNoticeDays(int days) {
        if (days < 0) {
            throw new IllegalArgumentException("Los dias de anticipacion no pueden ser negativos.");
        }
        licenseExpiryNoticeDays = days;
    }
}
