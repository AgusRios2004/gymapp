package com.aplicacionGym.gymapp.service;

import com.aplicacionGym.gymapp.entity.GroupClass;
import com.aplicacionGym.gymapp.entity.GymSpace;
import com.aplicacionGym.gymapp.entity.Person;
import com.aplicacionGym.gymapp.entity.Professor;
import com.aplicacionGym.gymapp.exception.BusinessRuleException;
import com.aplicacionGym.gymapp.exception.ResourceNotFoundException;
import com.aplicacionGym.gymapp.repository.GroupClassRepository;
import com.aplicacionGym.gymapp.repository.GymSpaceRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.aplicacionGym.gymapp.dto.response.ClientResponseDTO;
import com.aplicacionGym.gymapp.mapper.ClientMapper;
import com.aplicacionGym.gymapp.repository.ClientRepository;
import com.aplicacionGym.gymapp.repository.PaymentRepository;
import com.aplicacionGym.gymapp.entity.Payment;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class GroupClassService {

    @Autowired
    private GroupClassRepository groupClassRepository;

    @Autowired
    private ClientRepository clientRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private GymSpaceRepository gymSpaceRepository;

    // Reloj del negocio (spec 0010, ADR-0011): "hoy" en hora argentina, no en la zona de la JVM.
    @Autowired
    private Clock clock;

    public List<GroupClass> getAllClasses() {
        return groupClassRepository.findAll();
    }

    public List<ClientResponseDTO> getStudentsByClass(Long id) {
        return clientRepository.findByActiveClassId(id)
                .stream()
                .map(client -> {
                    ClientResponseDTO dto = ClientMapper.toDTO(client);
                    dto.setDebtor(isDebtor(client.getId()));
                    return dto;
                })
                .toList();
    }

    private boolean isDebtor(Long clientId) {
        Optional<Payment> lastPayment = paymentRepository
                .findFirstByClientIdAndMonthlyTypeIsNotNullOrderByDateDesc(clientId);
        if (lastPayment.isEmpty())
            return true;
        LocalDate expirationDate = lastPayment.get().getExpirationDate();
        return expirationDate == null || expirationDate.isBefore(LocalDate.now(clock));
    }

    private static final List<String> WEEKDAY_ORDER = List.of(
            "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY");

    private List<String> normalizeDaysOfWeek(List<String> daysOfWeek) {
        if (daysOfWeek == null || daysOfWeek.isEmpty()) {
            throw new IllegalArgumentException("Debés seleccionar al menos un día para la clase.");
        }
        for (String day : daysOfWeek) {
            if (!WEEKDAY_ORDER.contains(day)) {
                throw new IllegalArgumentException("Día inválido: " + day);
            }
        }
        return WEEKDAY_ORDER.stream()
                .filter(new LinkedHashSet<>(daysOfWeek)::contains)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    // Spec 0006: HH:mm estricto (dos dígitos de hora), el formato que manda <input type="time">.
    private static final Pattern HH_MM = Pattern.compile("([01]\\d|2[0-3]):[0-5]\\d");

    private LocalTime parseTime(String value, String label) {
        if (value == null || !HH_MM.matcher(value).matches()) {
            throw new IllegalArgumentException("La hora de " + label + " tiene que tener el formato HH:mm"
                    + (value == null || value.isBlank() ? "." : " (se recibió \"" + value + "\")."));
        }
        return LocalTime.parse(value);
    }

    // No hay clases que crucen la medianoche: el fin es posterior al inicio el mismo día.
    private void validateTimes(String startTime, String endTime) {
        LocalTime start = parseTime(startTime, "inicio");
        LocalTime end = parseTime(endTime, "fin");
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("La hora de fin (" + endTime
                    + ") tiene que ser posterior a la de inicio (" + startTime + ").");
        }
    }

    /**
     * Espacio obligatorio, existente y activo (spec 0006). currentSpace es el que la clase ya tenía
     * al editarla: si es el mismo y fue dado de baja después, se puede conservar.
     */
    private GymSpace resolveSpace(GymSpace requested, GymSpace currentSpace) {
        if (requested == null || requested.getId() == null) {
            throw new IllegalArgumentException("Debés elegir un espacio para la clase.");
        }
        GymSpace space = gymSpaceRepository.findById(requested.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró el espacio con id " + requested.getId()));
        boolean keepsCurrent = currentSpace != null && space.getId().equals(currentSpace.getId());
        if (!space.isActive() && !keepsCurrent) {
            throw new BusinessRuleException("El espacio " + space.getName()
                    + " está dado de baja. Elegí otro o reactivalo.");
        }
        return space;
    }

    private static final Map<String, String> DAY_NAMES_ES = Map.of(
            "MONDAY", "lunes", "TUESDAY", "martes", "WEDNESDAY", "miércoles", "THURSDAY", "jueves",
            "FRIDAY", "viernes", "SATURDAY", "sábado", "SUNDAY", "domingo");

    /** Hora tolerante para clases viejas: si no se puede leer, esa clase no participa del choque. */
    private LocalTime tryParseTime(String value) {
        return value != null && HH_MM.matcher(value).matches() ? LocalTime.parse(value) : null;
    }

    /** Primer día (en orden de semana) que comparten las dos clases, o null si no comparten ninguno. */
    private String firstSharedDay(List<String> days, List<String> otherDays) {
        if (days == null || otherDays == null) {
            return null;
        }
        return WEEKDAY_ORDER.stream().filter(d -> days.contains(d) && otherDays.contains(d)).findFirst().orElse(null);
    }

    /**
     * Spec 0006: controla primero el choque de espacio y después el de profesor. Chocan las clases que
     * comparten al menos un día y se superponen con desigualdad estricta (10-11 y 11-12 no chocan).
     * Una clase sin espacio nunca choca por espacio; sin profesor, nunca por profesor.
     */
    private void checkConflicts(Long ownId, GymSpace space, Professor professor, List<String> days,
                                String startTime, String endTime) {
        LocalTime start = LocalTime.parse(startTime);
        LocalTime end = LocalTime.parse(endTime);
        List<GroupClass> others = groupClassRepository.findAll().stream()
                .filter(other -> ownId == null || !ownId.equals(other.getId()))
                .toList();

        for (GroupClass other : others) {
            if (space == null || other.getSpace() == null || !space.getId().equals(other.getSpace().getId())) {
                continue;
            }
            String day = overlapDay(other, days, start, end);
            if (day != null) {
                throw new BusinessRuleException("El espacio " + space.getName() + " ya está ocupado el " + day
                        + " de " + other.getStartTime() + " a " + other.getEndTime()
                        + " por la clase " + other.getClassName() + ".");
            }
        }
        for (GroupClass other : others) {
            if (professor == null || professor.getId() == null || other.getProfessor() == null
                    || !professor.getId().equals(other.getProfessor().getId())) {
                continue;
            }
            String day = overlapDay(other, days, start, end);
            if (day != null) {
                throw new BusinessRuleException("El profesor " + personName(other.getProfessor()) + " ya da la clase "
                        + other.getClassName() + " el " + day + " de " + other.getStartTime() + " a "
                        + other.getEndTime() + ".");
            }
        }
    }

    /** Nombre en español del primer día en que `other` se superpone con el horario dado, o null. */
    private String overlapDay(GroupClass other, List<String> days, LocalTime start, LocalTime end) {
        LocalTime otherStart = tryParseTime(other.getStartTime());
        LocalTime otherEnd = tryParseTime(other.getEndTime());
        if (otherStart == null || otherEnd == null || !start.isBefore(otherEnd) || !otherStart.isBefore(end)) {
            return null;
        }
        String day = firstSharedDay(days, other.getDaysOfWeek());
        return day == null ? null : DAY_NAMES_ES.get(day);
    }

    private String personName(Person person) {
        String name = ((person.getName() == null ? "" : person.getName()) + " "
                + (person.getLastName() == null ? "" : person.getLastName())).trim();
        return name.isEmpty() ? "(sin nombre)" : name;
    }

    public GroupClass createClass(GroupClass groupClass) {
        Objects.requireNonNull(groupClass, "GroupClass cannot be null");
        groupClass.setDaysOfWeek(normalizeDaysOfWeek(groupClass.getDaysOfWeek()));
        validateTimes(groupClass.getStartTime(), groupClass.getEndTime());
        groupClass.setSpace(resolveSpace(groupClass.getSpace(), null));
        checkConflicts(null, groupClass.getSpace(), groupClass.getProfessor(), groupClass.getDaysOfWeek(),
                groupClass.getStartTime(), groupClass.getEndTime());
        return groupClassRepository.save(groupClass);
    }

    public void deleteClass(Long id) {
        Objects.requireNonNull(id, "ID cannot be null");
        groupClassRepository.deleteById(id);
    }

    public GroupClass updateClass(Long id, GroupClass updatedClass) {
        GroupClass existingClass = groupClassRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró la clase con id " + id));
        List<String> daysOfWeek = normalizeDaysOfWeek(updatedClass.getDaysOfWeek());
        validateTimes(updatedClass.getStartTime(), updatedClass.getEndTime());
        GymSpace space = resolveSpace(updatedClass.getSpace(), existingClass.getSpace());
        checkConflicts(id, space, updatedClass.getProfessor(), daysOfWeek,
                updatedClass.getStartTime(), updatedClass.getEndTime());

        existingClass.setClassName(updatedClass.getClassName());
        existingClass.setProfessor(updatedClass.getProfessor());
        existingClass.setDaysOfWeek(daysOfWeek);
        existingClass.setStartTime(updatedClass.getStartTime());
        existingClass.setEndTime(updatedClass.getEndTime());
        existingClass.setCapacity(updatedClass.getCapacity());
        existingClass.setRoutine(updatedClass.getRoutine());
        existingClass.setSpace(space);
        return groupClassRepository.save(existingClass);
    }
}
