package org.example.mapservice.repository;

import org.example.mapservice.entity.FloorEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FloorRepository extends JpaRepository<FloorEntity, Long> {
    List<FloorEntity> findByOfficeId(Long officeId);
}