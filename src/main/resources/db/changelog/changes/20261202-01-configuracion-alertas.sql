--liquibase formatted sql

--changeset dysi:20261202-01-configuracion-alertas dbms:mysql
--preconditions onFail:HALT onError:HALT
--precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'alert_configuration'
-- Tabla independiente; no altera licencias ni pagos existentes. Actores historicos desconocidos: NULL.
CREATE TABLE alert_configuration (
    ID bigint NOT NULL,
    LICENSE_EXPIRY_NOTICE_DAYS int NOT NULL,
    CREATIONDATE datetime NULL,
    MODIFICATIONDATE datetime NULL,
    REMOVEDATE datetime NULL,
    CREATED_BY_ID bigint NULL,
    MODIFIED_BY_ID bigint NULL,
    REMOVED_BY_ID bigint NULL,
    PRIMARY KEY (ID),
    CONSTRAINT fk_alert_created FOREIGN KEY (CREATED_BY_ID) REFERENCES user (ID),
    CONSTRAINT fk_alert_modified FOREIGN KEY (MODIFIED_BY_ID) REFERENCES user (ID),
    CONSTRAINT fk_alert_removed FOREIGN KEY (REMOVED_BY_ID) REFERENCES user (ID)
) ENGINE=InnoDB;
-- Rollback elimina exclusivamente la configuracion global; respaldar su valor antes de revertir.
--rollback DROP TABLE alert_configuration;

--changeset dysi:20261202-02-inicializar-alertas dbms:mysql
-- Valor inicial solicitado; la auditoria no se atribuye a un usuario ficticio.
INSERT INTO alert_configuration (ID, LICENSE_EXPIRY_NOTICE_DAYS) VALUES (1, 10);
--rollback DELETE FROM alert_configuration WHERE ID = 1;
