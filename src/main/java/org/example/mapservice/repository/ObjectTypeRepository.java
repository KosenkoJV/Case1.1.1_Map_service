package org.example.mapservice.repository;

import org.example.mapservice.entity.ObjectTypeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ObjectTypeRepository extends JpaRepository<ObjectTypeEntity, String> {
}