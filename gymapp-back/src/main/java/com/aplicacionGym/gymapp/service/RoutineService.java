package com.aplicacionGym.gymapp.service;

import com.aplicacionGym.gymapp.dto.request.AssignRoutineRequestDTO;
import com.aplicacionGym.gymapp.dto.request.RoutineDayRequestDTO;
import com.aplicacionGym.gymapp.dto.request.RoutineRequestDTO;
import com.aplicacionGym.gymapp.dto.response.RoutineResponseDTO;
import com.aplicacionGym.gymapp.entity.*;
import com.aplicacionGym.gymapp.exception.BusinessRuleException;
import com.aplicacionGym.gymapp.exception.ResourceNotFoundException;
import com.aplicacionGym.gymapp.mapper.RoutineMapper;
import com.aplicacionGym.gymapp.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
@SuppressWarnings("null")
public class RoutineService {

    private final RoutineRepository routineRepository;
    private final ExerciseRepository exerciseRepository;
    private final ClientRepository clientRepository;
    private final ClientRoutineRepository clientRoutineRepository;
    // Reloj del negocio (spec 0010, ADR-0011): "hoy" en hora argentina, no en la zona de la JVM.
    private final Clock clock;

    public RoutineService(RoutineRepository routineRepository,
            ExerciseRepository exerciseRepository,
            ClientRepository clientRepository,
            ClientRoutineRepository clientRoutineRepository,
            Clock clock) {
        this.routineRepository = routineRepository;
        this.exerciseRepository = exerciseRepository;
        this.clientRepository = clientRepository;
        this.clientRoutineRepository = clientRoutineRepository;
        this.clock = clock;
    }

    public RoutineResponseDTO createRoutine(RoutineRequestDTO dto) {
        validateUniqueDays(dto.getDays());

        Routine routine = new Routine();
        updateRoutineData(routine, dto);

        List<RoutineDay> routineDays = mapDaysToRoutine(dto.getDays(), routine);
        routine.setDays(routineDays);

        return RoutineMapper.toDTO(routineRepository.save(routine));
    }

    public List<RoutineResponseDTO> getAllRoutines() {
        return routineRepository.findAll().stream()
                .map(RoutineMapper::toDTO)
                .toList();
    }

    public RoutineResponseDTO getRoutineById(Long id) {
        Routine routine = routineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rutina no encontrada con id: " + id));
        return RoutineMapper.toDTO(routine);
    }

    public RoutineResponseDTO updateRoutine(Long id, RoutineRequestDTO routineRequestDTO) {
        validateUniqueDays(routineRequestDTO.getDays());

        Routine routine = routineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rutina no encontrada con id: " + id));
        updateRoutineData(routine, routineRequestDTO);

        routine.getDays().clear();
        List<RoutineDay> routineDays = mapDaysToRoutine(routineRequestDTO.getDays(), routine);

        routine.getDays().addAll(routineDays);
        return RoutineMapper.toDTO(routineRepository.save(routine));
    }

    public void deleteRoutine(Long id) {
        Routine routine = routineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rutina no encontrada con id: " + id));

        if (clientRepository.existsClientWithRoutine(id)) {
            throw new BusinessRuleException("No se puede eliminar la rutina porque está asignada a uno o más alumnos.");
        }

        routineRepository.delete(routine);
    }

    private void validateUniqueDays(List<RoutineDayRequestDTO> days) {
        if (days == null)
            return;
        Set<Integer> uniqueDays = new HashSet<>();
        for (RoutineDayRequestDTO day : days) {
            if (!uniqueDays.add(day.getDayOrder())) {
                throw new IllegalArgumentException("La rutina tiene el día " + day.getDayOrder() + " repetido.");
            }
        }
    }

    private void updateRoutineData(Routine routine, RoutineRequestDTO dto) {
        routine.setActive(dto.isActive());
        routine.setName(dto.getName());
        routine.setGoal(dto.getGoal());
    }

    private List<RoutineDay> mapDaysToRoutine(List<RoutineDayRequestDTO> daysDTO, Routine routine) {
        if (daysDTO == null)
            return List.of();
        return daysDTO.stream().map(dayDTO -> {
            RoutineDay day = new RoutineDay();
            day.setDayOrder(dayDTO.getDayOrder());
            day.setRoutine(routine);

            List<RoutineExercise> routineExercises = dayDTO.getExercises().stream().map(exDTO -> {
                Exercise exercise = exerciseRepository.findById(exDTO.getIdExercise())
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Ejercicio no encontrado con id: " + exDTO.getIdExercise()));

                RoutineExercise re = new RoutineExercise();
                re.setExercise(exercise);
                re.setSets(exDTO.getSets());
                re.setRepetitions(exDTO.getRepetitions());
                re.setWeight(exDTO.getWeight());
                re.setRoutineDay(day);
                return re;
            }).toList();
            day.setExercises(routineExercises);
            return day;
        }).toList();
    }

    public void assignComplexRoutine(AssignRoutineRequestDTO request) {
        Client client = clientRepository.findById(request.getClientId())
                .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado con id: " + request.getClientId()));

        Routine routine = routineRepository.findById(request.getRoutineTemplateId())
                .orElseThrow(() -> new ResourceNotFoundException("Rutina no encontrada con id: " + request.getRoutineTemplateId()));

        if (!client.getRoutines().contains(routine)) {
            client.getRoutines().add(routine);
        }
        client.setRoutineActive(routine);
        clientRepository.save(client);

        ClientRoutine clientRoutine = new ClientRoutine();
        clientRoutine.setClient(client);
        clientRoutine.setRoutine(routine);
        clientRoutine.setActive(true);
        clientRoutine.setStartDate(request.getStartDate() != null ? request.getStartDate() : LocalDate.now(clock));

        if (request.getSchedule() != null) {
            List<ClientSchedule> schedules = request.getSchedule().stream().map(sch -> {
                ClientSchedule clientSchedule = new ClientSchedule();
                clientSchedule.setClientRoutine(clientRoutine);
                clientSchedule.setDayOrder(sch.getDayOrder());
                clientSchedule.setAssignedDay(DayOfWeek.valueOf(sch.getAssignedDay().toUpperCase()));
                return clientSchedule;
            }).toList();

            clientRoutine.setSchedule(schedules);
        }

        clientRoutineRepository.save(clientRoutine);
    }

    public void assignRoutineToClientComplex(AssignRoutineRequestDTO request) {
        assignComplexRoutine(request);
    }
}