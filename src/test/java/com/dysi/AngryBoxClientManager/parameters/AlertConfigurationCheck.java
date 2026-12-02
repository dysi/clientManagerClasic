package com.dysi.AngryBoxClientManager.parameters;

import com.dysi.AngryBoxClientManager.dtos.ParameterInputs.AlertInput;
import com.dysi.AngryBoxClientManager.models.AlertConfiguration;
import com.dysi.AngryBoxClientManager.repositories.AlertConfigurationRepository;
import com.dysi.AngryBoxClientManager.servicesImpl.AlertConfigurationService;
import java.util.Optional;
import javax.validation.Validation;
import javax.validation.Validator;
import static org.mockito.Mockito.*;

/** Verificacion sin JUnit del valor inicial, guardado y validacion del parametro. */
public class AlertConfigurationCheck {
    public static void main(String[] args) throws Exception {
        AlertConfigurationRepository repository = mock(AlertConfigurationRepository.class);
        when(repository.findById(1L)).thenReturn(Optional.empty());
        AlertConfigurationService service = new AlertConfigurationService(repository);
        check(service.get().licenciaAvisoVencimientoDias == 10, "Default de 10 dias");
        AlertConfiguration stored = new AlertConfiguration();
        when(repository.findById(1L)).thenReturn(Optional.of(stored));
        AlertInput input = new AlertInput();
        input.licenciaAvisoVencimientoDias = 7;
        check(service.save(input).licenciaAvisoVencimientoDias == 7, "Guardar siete dias");
        verify(repository).saveAndFlush(stored);
        input.licenciaAvisoVencimientoDias = 0;
        check(service.save(input).licenciaAvisoVencimientoDias == 0, "Cero valido");
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        input.licenciaAvisoVencimientoDias = -1;
        check(!validator.validate(input).isEmpty(), "Negativo rechazado por HTTP");
        try {
            service.save(input);
            throw new AssertionError("El servicio acepto un negativo");
        } catch (IllegalArgumentException expected) {
            // La validacion tambien protege llamadas internas.
        }
        input.licenciaAvisoVencimientoDias = null;
        check(!validator.validate(input).isEmpty(), "Null rechazado");
        org.springframework.test.web.servlet.MockMvc mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders
                .standaloneSetup(new com.dysi.AngryBoxClientManager.restControllers.WebParameterController(null, service)).build();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/web/api/parameters/alerts"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/web/api/parameters/alerts")
                .contentType("application/json").content("{\"licenciaAvisoVencimientoDias\":7}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.licenciaAvisoVencimientoDias").value(7));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/web/api/parameters/alerts")
                .contentType("application/json").content("{\"licenciaAvisoVencimientoDias\":-1}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/web/api/parameters/alerts")
                .contentType("application/json").content("{\"licenciaAvisoVencimientoDias\":null}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isBadRequest());
        System.out.println("OK: default, guardado, cero, negativos, null y contrato HTTP GET/PUT.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
