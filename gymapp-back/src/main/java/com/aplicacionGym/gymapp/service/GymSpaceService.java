package com.aplicacionGym.gymapp.service;

import com.aplicacionGym.gymapp.dto.response.GymSpaceResponseDTO;
import com.aplicacionGym.gymapp.entity.GymSpace;
import com.aplicacionGym.gymapp.exception.BusinessRuleException;
import com.aplicacionGym.gymapp.exception.ResourceNotFoundException;
import com.aplicacionGym.gymapp.mapper.GymSpaceMapper;
import com.aplicacionGym.gymapp.repository.GymSpaceRepository;
import com.aplicacionGym.gymapp.security.AuthenticatedStaffService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Espacios del gimnasio (spec 0006). Los lee cualquier usuario autenticado; solo un ADMIN los
 * crea, renombra, da de baja o reactiva. El rol sale de la persona autenticada, no del front.
 */
@Service
public class GymSpaceService {

    @Autowired
    private GymSpaceRepository gymSpaceRepository;

    @Autowired
    private AuthenticatedStaffService authenticatedStaffService;

    @Transactional(readOnly = true)
    public List<GymSpaceResponseDTO> getAll() {
        return gymSpaceRepository.findAll(Sort.by(Sort.Order.asc("name").ignoreCase())).stream()
                .map(GymSpaceMapper::toDTO)
                .toList();
    }

    @Transactional
    public GymSpaceResponseDTO create(String name) {
        requireAdmin();
        String cleanName = cleanName(name);
        requireNameAvailable(cleanName, null);

        GymSpace space = new GymSpace();
        space.setName(cleanName);
        space.setActive(true);
        return GymSpaceMapper.toDTO(gymSpaceRepository.save(space));
    }

    @Transactional
    public GymSpaceResponseDTO rename(Long id, String name) {
        requireAdmin();
        String cleanName = cleanName(name);
        GymSpace space = findOrThrow(id);
        requireNameAvailable(cleanName, id);

        space.setName(cleanName);
        return GymSpaceMapper.toDTO(gymSpaceRepository.save(space));
    }

    @Transactional
    public GymSpaceResponseDTO setStatus(Long id, boolean active) {
        requireAdmin();
        GymSpace space = findOrThrow(id);
        space.setActive(active);
        return GymSpaceMapper.toDTO(gymSpaceRepository.save(space));
    }

    private void requireAdmin() {
        if (!authenticatedStaffService.esAdmin(authenticatedStaffService.getAuthenticatedPerson())) {
            throw new AccessDeniedException("No tenés permiso para administrar los espacios.");
        }
    }

    private GymSpace findOrThrow(Long id) {
        return gymSpaceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el espacio con id " + id));
    }

    private String cleanName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("El nombre del espacio es obligatorio.");
        }
        return name.strip();
    }

    // Único sin distinguir mayúsculas. ownId es el espacio que se está renombrando: su propio
    // nombre no cuenta como repetido.
    private void requireNameAvailable(String cleanName, Long ownId) {
        gymSpaceRepository.findByNameIgnoreCase(cleanName)
                .filter(existing -> !existing.getId().equals(ownId))
                .ifPresent(existing -> {
                    throw new BusinessRuleException("Ya existe un espacio con el nombre " + existing.getName() + ".");
                });
    }
}
