package com.github.nadjasxxx.gastroshift.shift;

import com.github.nadjasxxx.gastroshift.unavailability.EmployeeUnavailabilityRepository;
import org.springframework.stereotype.Service;
import com.github.nadjasxxx.gastroshift.employee.Employee;
import com.github.nadjasxxx.gastroshift.employee.EmployeeNotFoundException;
import com.github.nadjasxxx.gastroshift.employee.EmployeeRepository;
import com.github.nadjasxxx.gastroshift.employee.InactiveEmployeeException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class ShiftService {

    private static final Logger log =
            LoggerFactory.getLogger(ShiftService.class);

    private final ShiftRepository shiftRepository;

    private final EmployeeRepository employeeRepository;

    private final EmployeeUnavailabilityRepository unavailabilityRepository;

    public ShiftService(
            ShiftRepository shiftRepository,
            EmployeeRepository employeeRepository,
            EmployeeUnavailabilityRepository
                    unavailabilityRepository
    ) {
        this.shiftRepository = shiftRepository;
        this.employeeRepository = employeeRepository;
        this.unavailabilityRepository = unavailabilityRepository;
    }

    public List<Shift> findAll() {
        return shiftRepository.findAll();
    }

    public Shift create(CreateShiftRequest request) {
        if (!request.endTime().isAfter(request.startTime())) {
            throw new InvalidShiftTimeRangeException();
        }
        Shift shift = new Shift(
                UUID.randomUUID(),
                request.startTime(),
                request.endTime(),
                request.position(),
                request.notes()
        );
        Shift savedShift = shiftRepository.saveAndFlush(shift);

        log.info(
                "Shift created: shiftId={}, status={}",
                savedShift.getId(),
                savedShift.getStatus()
        );

        return savedShift;
    }

    public List<Shift> findAll(
            LocalDateTime from,
            LocalDateTime to
    ) {
        if (from == null || to == null) {
            throw new InvalidShiftFilterRangeException(
                    "Both from and to must be provided"
            );
        }

        if (!to.isAfter(from)) {
            throw new InvalidShiftFilterRangeException(
                    "To must be after from"
            );
        }

        return shiftRepository.findOverlappingRange(from, to);
    }

    public Shift assignEmployee(UUID shiftId, UUID employeeId) {
        Shift shift = shiftRepository.findById(shiftId)
                .orElseThrow(() -> new ShiftNotFoundException(shiftId));

        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new EmployeeNotFoundException(employeeId));

        if (!employee.isActive()) {
            log.warn(
                    "Employee assignment rejected because employee is inactive: shiftId={}, employeeId={}",
                    shiftId,
                    employeeId
            );
            throw new InactiveEmployeeException(employeeId);
        }

        boolean hasOverlap = shiftRepository.existsOverlappingShift(
                employeeId,
                shiftId,
                shift.getStartTime(),
                shift.getEndTime()
        );

        if (hasOverlap) {
            log.warn(
                    "Employee assignment rejected because of overlapping shift: shiftId={}, employeeId={}",
                    shiftId,
                    employeeId
            );
            throw new OverlappingShiftException(employeeId);
        }

        ensureEmployeeIsAvailable(
                employeeId,
                shift.getStartTime(),
                shift.getEndTime()
        );

        shift.assignEmployee(employee);

        Shift savedShift = shiftRepository.saveAndFlush(shift);

        log.info(
                "Employee assigned to shift: shiftId={}, employeeId={}",
                savedShift.getId(),
                employeeId
        );

        return savedShift;
    }

    public void unassignEmployee(UUID shiftId) {
        Shift shift = shiftRepository.findById(shiftId)
                .orElseThrow(() -> new ShiftNotFoundException(shiftId));

        Employee assignedEmployee = shift.getEmployee();
        ShiftStatus previousStatus = shift.getStatus();

        shift.unassignEmployee();

        shiftRepository.saveAndFlush(shift);

        if (assignedEmployee == null) {
            log.debug(
                    "Shift was already unassigned: shiftId={}",
                    shiftId
            );
        } else {
            log.info(
                    "Employee unassigned from shift: shiftId={}, employeeId={}, previousStatus={}, newStatus={}",
                    shiftId,
                    assignedEmployee.getId(),
                    previousStatus,
                    shift.getStatus()
            );
        }
    }

    public Shift update(
            UUID shiftId,
            UpdateShiftRequest request
    ) {
        Shift shift = shiftRepository.findById(shiftId)
                .orElseThrow(() -> new ShiftNotFoundException(shiftId));

        if (!request.endTime().isAfter(request.startTime())) {
            throw new InvalidShiftTimeRangeException();
        }

        Employee assignedEmployee = shift.getEmployee();

        if (assignedEmployee != null) {
            boolean hasOverlap = shiftRepository.existsOverlappingShift(
                    assignedEmployee.getId(),
                    shiftId,
                    request.startTime(),
                    request.endTime()
            );

            if (hasOverlap) {
                throw new OverlappingShiftException(
                        assignedEmployee.getId()
                );
            }

            ensureEmployeeIsAvailable(
                    assignedEmployee.getId(),
                    request.startTime(),
                    request.endTime()
            );
        }



        shift.updateDetails(
                request.startTime(),
                request.endTime(),
                request.position(),
                request.notes()
        );

        return shiftRepository.saveAndFlush(shift);
    }

    public Shift updateStatus(
            UUID shiftId,
            UpdateShiftStatusRequest request
    ) {
        Shift shift = shiftRepository.findById(shiftId)
                .orElseThrow(() ->
                        new ShiftNotFoundException(shiftId)
                );

        ShiftStatus previousStatus = shift.getStatus();

        shift.updateStatus(request.status());

        Shift savedShift = shiftRepository.saveAndFlush(shift);

        log.info(
                "Shift status changed: shiftId={}, previousStatus={}, newStatus={}",
                savedShift.getId(),
                previousStatus,
                savedShift.getStatus()
        );

        return savedShift;
    }

    public void delete(UUID shiftId) {
        Shift shift = shiftRepository.findById(shiftId)
                .orElseThrow(() ->
                        new ShiftNotFoundException(shiftId));

        shiftRepository.delete(shift);
        shiftRepository.flush();

        log.info(
                "Shift deleted: shiftId={}",
                shiftId
        );
    }

    public Shift findById(UUID shiftId) {
        return shiftRepository.findById(shiftId)
                .orElseThrow(() ->
                        new ShiftNotFoundException(shiftId)
                );
    }

    private void ensureEmployeeIsAvailable(
            UUID employeeId,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) {
        boolean unavailable =
                unavailabilityRepository.existsOverlapping(
                        employeeId,
                        startTime,
                        endTime
                );

        if (unavailable) {
            throw new EmployeeUnavailableForShiftException(
                    employeeId
            );
        }
    }
}
