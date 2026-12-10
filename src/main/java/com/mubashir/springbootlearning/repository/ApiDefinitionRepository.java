package com.mubashir.springbootlearning.repository;
import com.mubashir.springbootlearning.entity.ApiDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface ApiDefinitionRepository extends JpaRepository<ApiDefinition, Long> {
    Optional<ApiDefinition> findByNameAndEnabledTrue(String name);
    boolean existsByName(String name);
}
