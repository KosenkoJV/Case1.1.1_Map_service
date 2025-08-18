package org.example.mapservice.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class FloorDto {
    private Long id;
    private Integer floorNumber;
    private List<ObjectDto> objects = new ArrayList<>();
    private String file;
}
