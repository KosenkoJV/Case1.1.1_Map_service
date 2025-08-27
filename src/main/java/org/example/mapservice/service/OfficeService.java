package org.example.mapservice.service;

import lombok.RequiredArgsConstructor;
import org.example.mapservice.dto.FloorDto;
import org.example.mapservice.dto.MapDto;
import org.example.mapservice.dto.ObjectDto;
import org.example.mapservice.dto.OfficeDto;
import org.example.mapservice.entity.FloorEntity;
import org.example.mapservice.entity.OfficeEntity;
import org.example.mapservice.repository.FloorRepository;
import org.example.mapservice.repository.OfficeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OfficeService {

    private final OfficeRepository officeRepository;
    private final FloorRepository floorRepository;
    private final ObjectService objectService;
    private final MapService mapService;
    private final FloorService floorService;

    public List<OfficeDto> getAllOffices() {
        List<OfficeEntity> entities = officeRepository.findAll();
        return entities.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    public OfficeDto createOffice(OfficeDto request) {
        OfficeEntity office = new OfficeEntity();
        office.setName(request.getName());
        office.setAddress(request.getAddress());
        office = officeRepository.save(office);

        List<FloorEntity> floors = new ArrayList<>();
        if (request.getFloors() != null) {
            for (FloorDto f : request.getFloors()) {
                FloorEntity floor = new FloorEntity();
                floor.setFloorNumber(f.getFloorNumber());
                floor.setOffice(office);
                floors.add(floor);
                floor = floorRepository.save(floor);

                objectService.createObjectsForFloor(floor.getId(), f.getObjects());

                floors.add(floor);
            }
        }
        office.setFloors(floors);

        return toDto(office);
    }

    public OfficeDto getOfficeById(Long id) {
        OfficeEntity office = officeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Office not found"));
        return toDto(office);
    }

    @Transactional
    public OfficeDto updateOffice(Long officeId, OfficeDto updatesDto) {
        OfficeEntity office = officeRepository.findById(officeId)
                .orElseThrow(() -> new RuntimeException("Office not found"));

        if (updatesDto.getName() != null) office.setName(updatesDto.getName());
        if (updatesDto.getAddress() != null) office.setAddress(updatesDto.getAddress());
        if (updatesDto.getDescription() != null) office.setDescription(updatesDto.getDescription());

        List<Long> incomingFloorIds = updatesDto.getFloors() == null
                ? List.of()
                : updatesDto.getFloors().stream()
                .map(FloorDto::getId)
                .filter(Objects::nonNull)
                .toList();

        List<FloorEntity> existingFloors = new ArrayList<>(office.getFloors());
        for (FloorEntity existingFloor : existingFloors) {
            if (existingFloor.getId() != null && !incomingFloorIds.contains(existingFloor.getId())) {

                floorService.deleteFloorById(existingFloor.getId());
                office.getFloors().remove(existingFloor);
            }
        }

        List<FloorEntity> newFloors = new ArrayList<>();
        if (updatesDto.getFloors() != null) {
            for (FloorDto fDto : updatesDto.getFloors()) {
                FloorEntity floor;

                if (fDto.getId() != null) {
                    floor = office.getFloors().stream()
                            .filter(fl -> fl.getId().equals(fDto.getId()))
                            .findFirst()
                            .orElseThrow(() -> new RuntimeException("Floor not found: " + fDto.getId()));

                    floor.setFloorNumber(fDto.getFloorNumber());
                    syncFloorObjects(floor.getId(), fDto.getObjects());

                } else {
                    floor = new FloorEntity();
                    floor.setFloorNumber(fDto.getFloorNumber());
                    floor.setOffice(office);

                    floor = floorRepository.save(floor);
                    objectService.createObjectsForFloor(floor.getId(), fDto.getObjects());
                }

                newFloors.add(floor);
            }
        }

        office.getFloors().clear();
        office.getFloors().addAll(newFloors);

        office = officeRepository.save(office);

        return toDto(office);
    }


    private void syncFloorObjects(Long floorId, List<ObjectDto> incomingObjects) {
        if (incomingObjects == null) return;

        List<ObjectDto> existing = objectService.listByFloor(floorId);

        for (ObjectDto e : existing) {
            boolean stillExists = incomingObjects.stream()
                    .anyMatch(o -> o.getId() != null && o.getId().equals(e.getId()));
            if (!stillExists) {
                objectService.delete(e.getId());
            }
        }

        for (ObjectDto o : incomingObjects) {
            o.setFloorId(floorId);

            if (o.getId() == null) {
                objectService.create(o);
            } else {
                objectService.update(o);
            }
        }
    }

    public void deleteOffice(Long officeId) {
        OfficeEntity office = officeRepository.findById(officeId)
                .orElseThrow(() -> new RuntimeException("Office not found"));

        if (office.getFloors() != null) {
            for (FloorEntity floor : office.getFloors()) {
                objectService.listByFloor(floor.getId())
                        .forEach(obj -> objectService.delete(obj.getId()));

                mapService.listByFloor(floor.getId())
                        .forEach(map -> {
                            try {
                                mapService.deleteMap(map.getId());
                            } catch (IOException e) {
                                throw new RuntimeException("Failed to delete map file", e);
                            }
                        });
                floorRepository.delete(floor);
            }
        }
        officeRepository.delete(office);
    }

    public FloorDto createFloor(Long officeId, FloorEntity floor) {
        OfficeEntity office = officeRepository.findById(officeId)
                .orElseThrow(() -> new RuntimeException("Office not found"));
        floor.setOffice(office);
        FloorEntity saved = floorRepository.save(floor);

        return FloorDto.builder()
                .id(saved.getId())
                .floorNumber(saved.getFloorNumber())
                .build();
    }

    private OfficeDto toDto(OfficeEntity office) {
        List<FloorDto> floorsDto = office.getFloors() == null ? List.of() :
                office.getFloors().stream()
                        .map(floor -> FloorDto.builder()
                                .id(floor.getId())
                                .floorNumber(floor.getFloorNumber())
                                .objects(objectService.listByFloor(floor.getId()))
                                .build())
                        .collect(Collectors.toList());

        return OfficeDto.builder()
                .id(office.getId())
                .name(office.getName())
                .address(office.getAddress())
                .floors(floorsDto)
                .build();
    }
}
