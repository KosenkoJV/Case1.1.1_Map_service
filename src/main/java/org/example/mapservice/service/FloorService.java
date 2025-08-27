package org.example.mapservice.service;

import lombok.RequiredArgsConstructor;
import org.example.mapservice.repository.FloorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;

@Service
@RequiredArgsConstructor
public class FloorService {

    private final FloorRepository floorRepository;
    private final ObjectService objectService;
    private final MapService mapService;

    @Transactional
    public void deleteFloorById(Long floorId) {
        objectService.listByFloor(floorId)
                .forEach(o -> objectService.delete(o.getId()));

        mapService.listByFloor(floorId).forEach(m -> {
            try {
                mapService.deleteMap(m.getId());
            } catch (IOException e) {
                throw new RuntimeException("Failed to delete map file for mapId=" + m.getId(), e);
            }
        });

        floorRepository.deleteById(floorId);
    }
}

