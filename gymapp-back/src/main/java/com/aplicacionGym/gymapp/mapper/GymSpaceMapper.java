package com.aplicacionGym.gymapp.mapper;

import com.aplicacionGym.gymapp.dto.response.GymSpaceResponseDTO;
import com.aplicacionGym.gymapp.entity.GymSpace;

public class GymSpaceMapper {

    private GymSpaceMapper() {
    }

    public static GymSpaceResponseDTO toDTO(GymSpace space) {
        if (space == null) {
            return null;
        }
        return new GymSpaceResponseDTO(space.getId(), space.getName(), space.isActive());
    }
}
