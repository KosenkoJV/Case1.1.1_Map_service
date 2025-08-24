package org.example.mapservice.service;

import lombok.RequiredArgsConstructor;
import org.example.mapservice.Exception.BadRequestException;
import org.example.mapservice.Exception.NotFoundException;
import org.example.mapservice.dto.ObjectDto;
import org.example.mapservice.dto.ObjectRequest;
import org.example.mapservice.entity.FloorEntity;
import org.example.mapservice.entity.ObjectEntity;
import org.example.mapservice.repository.FloorRepository;
import org.example.mapservice.repository.ObjectRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ObjectService {

    private final ObjectRepository objectRepo;
    private final FloorRepository floorRepo;

    public ObjectDto create(ObjectRequest req) {
        if (req.getFloorId() == null) throw new BadRequestException("floorId required");
        if (req.getX() == null || req.getY() == null) throw new BadRequestException("x,y required");
        if (req.getType() == null || req.getType().isBlank()) throw new BadRequestException("type required");

        FloorEntity floor = floorRepo.findById(req.getFloorId())
                .orElseThrow(() -> new RuntimeException("Floor not found"));

        ObjectEntity e = ObjectEntity.builder()
                .floor(floor)
                .x(req.getX())
                .y(req.getY())
                .type(req.getType().toUpperCase())
                .label(req.getLabel())
                .createdAt(Instant.now())
                .build();

        ObjectEntity saved = objectRepo.save(e);

        return toDto(saved);
    }

    public void createObjectsForFloor(Long floorId, List<ObjectDto> objects) {
        if (objects == null) return;
        for (ObjectDto obj : objects) {
            ObjectRequest req = ObjectRequest.builder()
                    .floorId(floorId)
                    .x(obj.getX())
                    .y(obj.getY())
                    .type(obj.getType())
                    .label(obj.getLabel())
                    .build();
            create(req);
        }
    }

    public ObjectDto get(Long id) {
        ObjectEntity e = objectRepo.findById(id)
                .orElseThrow(() -> new NotFoundException("Object not found"));
        return toDto(e);
    }


    public List<ObjectDto> listByFloor(Long floorId) {
        return objectRepo.findByFloorId(floorId).stream().map(this::toDto).collect(Collectors.toList());
    }

    public List<ObjectDto> listByType(String type) {
        return objectRepo.findByTypeIgnoreCase(type).stream().map(this::toDto).collect(Collectors.toList());
    }

    public void delete(Long id) {
        ObjectEntity e = objectRepo.findById(id)
                .orElseThrow(() -> new NotFoundException("Object not found"));
        objectRepo.delete(e);
    }

    private ObjectDto toDto(ObjectEntity e) {
        return ObjectDto.builder()
                .id(e.getId())
                .floorId(e.getFloor().getId())
                .x(e.getX())
                .y(e.getY())
                .type(e.getType())
                .label(e.getLabel())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
