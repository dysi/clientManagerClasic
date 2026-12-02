package com.dysi.AngryBoxClientManager.repositories;

import com.dysi.AngryBoxClientManager.models.AlertConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertConfigurationRepository extends JpaRepository<AlertConfiguration, Long> {
}
