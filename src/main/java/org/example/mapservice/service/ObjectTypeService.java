package org.example.mapservice.service;

import lombok.RequiredArgsConstructor;
import org.example.mapservice.dto.ObjectTypeDto;
import org.example.mapservice.entity.ObjectTypeEntity;
import org.example.mapservice.repository.ObjectTypeRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ObjectTypeService {

    private final ObjectTypeRepository objectTypeRepository;

    public ObjectTypeDto create(ObjectTypeDto dto) {
        if (objectTypeRepository.existsById(dto.getId())) {
            throw new RuntimeException("Object type with id " + dto.getId() + " already exists");
        }
        ObjectTypeEntity entity = ObjectTypeEntity.builder()
                .id(dto.getId())
                .name(dto.getName())
                .icon(dto.getIcon())
                .build();
        objectTypeRepository.save(entity);
        return dto;
    }

    public List<ObjectTypeDto> listAll() {
        return objectTypeRepository.findAll().stream()
                .map(e -> new ObjectTypeDto(e.getId(), e.getName(), e.getIcon()))
                .collect(Collectors.toList());
    }

    public void delete(String id) {
        if (!objectTypeRepository.existsById(id)) {
            throw new RuntimeException("Object type not found: " + id);
        }
        objectTypeRepository.deleteById(id);
    }
}