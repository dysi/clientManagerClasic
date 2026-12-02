package com.dysi.AngryBoxClientManager.servicesImpl;

import com.dysi.AngryBoxClientManager.dtos.ParameterInputs.AlertInput;
import com.dysi.AngryBoxClientManager.models.AlertConfiguration;
import com.dysi.AngryBoxClientManager.repositories.AlertConfigurationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Fuente unica del plazo global enviado por v2 y editado por administracion. */
@Service
@Transactional(readOnly = true)
public class AlertConfigurationService {
    private final AlertConfigurationRepository configurations;

    public AlertConfigurationService(AlertConfigurationRepository configurations) {
        this.configurations = configurations;
    }

    public AlertInput get() {
        AlertInput result = new AlertInput();
        result.licenciaAvisoVencimientoDias = configurations.findById(1L)
                .map(AlertConfiguration::getLicenseExpiryNoticeDays).orElse(10);
        return result;
    }

    @Transactional
    public AlertInput save(AlertInput input) {
        if (input == null || input.licenciaAvisoVencimientoDias == null || input.licenciaAvisoVencimientoDias < 0) {
            throw new IllegalArgumentException("Ingresá una cantidad de días mayor o igual a cero.");
        }
        AlertConfiguration configuration = configurations.findById(1L)
                .orElseGet(AlertConfiguration::new);
        configuration.setLicenseExpiryNoticeDays(input.licenciaAvisoVencimientoDias);
        configurations.saveAndFlush(configuration);
        return get();
    }
}
