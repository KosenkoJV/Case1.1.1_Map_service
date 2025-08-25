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

    // Получение всех офисов с этажами в виде DTO
    public List<OfficeDto> getAllOffices() {
        List<OfficeEntity> entities = officeRepository.findAll();
        return entities.stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    // Создание офиса с этажами из DTO, возвращаем DTO
    public OfficeDto createOffice(OfficeDto request) {
        // Создаём офис
        OfficeEntity office = new OfficeEntity();
        office.setName(request.getName());
        office.setAddress(request.getAddress());
        office = officeRepository.save(office);

        // Создаём этажи и объекты
        List<FloorEntity> floors = new ArrayList<>();
        if (request.getFloors() != null) {
            for (FloorDto f : request.getFloors()) {
                FloorEntity floor = new FloorEntity();
                floor.setFloorNumber(f.getFloorNumber());
                floor.setOffice(office);
                floors.add(floor);
                floor = floorRepository.save(floor);

                // Сохраняем объекты этажа через ObjectService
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

        // === обновляем офис ===
        if (updatesDto.getName() != null) office.setName(updatesDto.getName());
        if (updatesDto.getAddress() != null) office.setAddress(updatesDto.getAddress());
        if (updatesDto.getDescription() != null) office.setDescription(updatesDto.getDescription());

        // === синхронизация этажей ===
        List<FloorEntity> newFloors = new ArrayList<>();

        if (updatesDto.getFloors() != null) {
            for (FloorDto fDto : updatesDto.getFloors()) {
                FloorEntity floor;

                if (fDto.getId() != null) {
                    // обновляем существующий этаж
                    floor = office.getFloors().stream()
                            .filter(fl -> fl.getId().equals(fDto.getId()))
                            .findFirst()
                            .orElseThrow(() -> new RuntimeException("Floor not found: " + fDto.getId()));

                    floor.setFloorNumber(fDto.getFloorNumber());

                    //  синхронизация объектов через ObjectService
                    syncFloorObjects(floor.getId(), fDto.getObjects());

                } else {
                    // создаём новый этаж
                    floor = new FloorEntity();
                    floor.setFloorNumber(fDto.getFloorNumber());
                    floor.setOffice(office);

                    floor = floorRepository.save(floor); // сохраняем, чтобы получить ID
                    // создаём объекты для этого этажа
                    objectService.createObjectsForFloor(floor.getId(), fDto.getObjects());
                }

                newFloors.add(floor);
            }
        }

        // === УДАЛЯЕМ этажи, которых нет в обновлении ===
        List<Long> incomingIds = updatesDto.getFloors() != null
                ? updatesDto.getFloors().stream()
                .filter(f -> f.getId() != null)
                .map(FloorDto::getId)
                .toList()
                : List.of();

        for (FloorEntity existing : office.getFloors()) {
            if (existing.getId() != null && !incomingIds.contains(existing.getId())) {
                floorService.deleteFloorById(existing.getId()); // удаляем с картами и объектами
            }
        }

        // заменяем список этажей
        office.getFloors().clear();
        office.getFloors().addAll(newFloors);

        office = officeRepository.save(office);

        return toDto(office);
    }

    private void syncFloorObjects(Long floorId, List<ObjectDto> incomingObjects) {
        if (incomingObjects == null) return;

        List<ObjectDto> existing = objectService.listByFloor(floorId);

        // Удаляем те, которых больше нет
        for (ObjectDto e : existing) {
            boolean stillExists = incomingObjects.stream()
                    .anyMatch(o -> o.getId() != null && o.getId().equals(e.getId()));
            if (!stillExists) {
                objectService.delete(e.getId());
            }
        }

        // Добавляем или обновляем
        for (ObjectDto o : incomingObjects) {
            o.setFloorId(floorId); // обязательно привязываем к этажу

            if (o.getId() == null) {
                objectService.create(o); // новый объект
            } else {
                objectService.update(o); // обновление существующего без смены id
            }
        }
    }

    public void deleteOffice(Long officeId) {
        OfficeEntity office = officeRepository.findById(officeId)
                .orElseThrow(() -> new RuntimeException("Office not found"));

        // Удаляем все этажи офиса
        if (office.getFloors() != null) {
            for (FloorEntity floor : office.getFloors()) {
                // Удаляем все объекты этажа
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


    // Создание отдельного этажа для существующего офиса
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

    // Преобразование OfficeEntity в OfficeDto с вложенными FloorDto
    private OfficeDto toDto(OfficeEntity office) {
        List<FloorDto> floorsDto = office.getFloors() == null ? List.of() :
                office.getFloors().stream()
                        .map(floor -> FloorDto.builder()
                                .id(floor.getId())
                                .floorNumber(floor.getFloorNumber())
                                .objects(objectService.listByFloor(floor.getId())) // подтягиваем объекты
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
