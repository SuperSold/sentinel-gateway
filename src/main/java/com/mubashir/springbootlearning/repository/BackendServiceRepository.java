package com.mubashir.springbootlearning.repository;
import com.mubashir.springbootlearning.entity.BackendService;
import org.springframework.data.jpa.repository.JpaRepository;
public interface BackendServiceRepository extends JpaRepository<BackendService, Long> {
    boolean existsByName(String name);
}
