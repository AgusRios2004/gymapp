package com.aplicacionGym.gymapp.controller;

import com.aplicacionGym.gymapp.dto.request.GymSpaceRequestDTO;
import com.aplicacionGym.gymapp.dto.request.GymSpaceStatusRequestDTO;
import com.aplicacionGym.gymapp.dto.response.GymSpaceResponseDTO;
import com.aplicacionGym.gymapp.dto.response.WebApiResponse;
import com.aplicacionGym.gymapp.dto.response.WebApiResponseBuilder;
import com.aplicacionGym.gymapp.service.GymSpaceService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// Spec 0006: no hay DELETE. Un espacio se da de baja con PATCH /{id}/status.
@RestController
@RequestMapping("/api/spaces")
public class SpaceController {

    @Autowired
    private GymSpaceService gymSpaceService;

    @GetMapping
    public ResponseEntity<WebApiResponse> getSpaces() {
        List<GymSpaceResponseDTO> spaces = gymSpaceService.getAll();
        return ResponseEntity.ok(WebApiResponseBuilder.success("Espacios obtenidos correctamente", spaces));
    }

    @PostMapping
    public ResponseEntity<WebApiResponse> createSpace(@Valid @RequestBody GymSpaceRequestDTO dto) {
        GymSpaceResponseDTO space = gymSpaceService.create(dto.getName());
        return ResponseEntity.ok(WebApiResponseBuilder.success("Espacio creado correctamente", space));
    }

    @PutMapping("/{id}")
    public ResponseEntity<WebApiResponse> renameSpace(@PathVariable Long id, @Valid @RequestBody GymSpaceRequestDTO dto) {
        GymSpaceResponseDTO space = gymSpaceService.rename(id, dto.getName());
        return ResponseEntity.ok(WebApiResponseBuilder.success("Espacio actualizado correctamente", space));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<WebApiResponse> setSpaceStatus(@PathVariable Long id, @Valid @RequestBody GymSpaceStatusRequestDTO dto) {
        GymSpaceResponseDTO space = gymSpaceService.setStatus(id, dto.getActive());
        String message = dto.getActive() ? "Espacio reactivado correctamente" : "Espacio dado de baja correctamente";
        return ResponseEntity.ok(WebApiResponseBuilder.success(message, space));
    }
}
