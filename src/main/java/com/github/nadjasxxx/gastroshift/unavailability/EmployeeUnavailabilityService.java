package com.github.nadjasxxx.gastroshift.unavailability;

import com.github.nadjasxxx.gastroshift.employee.Employee;
import com.github.nadjasxxx.gastroshift.employee.EmployeeNotFoundException;
import com.github.nadjasxxx.gastroshift.employee.EmployeeRepository;
import com.github.nadjasxxx.gastroshift.selfservice.EmployeeIdentityNotLinkedException;
import com.github.nadjasxxx.gastroshift.shift.ShiftRepository;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;

import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class EmployeeUnavailabilityService {

    private static final Logger log =
            LoggerFactory.getLogger(
                    EmployeeUnavailabilityService.class
            );

    private final EmployeeRepository employeeRepository;
    private final EmployeeUnavailabilityRepository
            unavailabilityRepository;
    private final ShiftRepository shiftRepository;

    public EmployeeUnavailabilityService(
            EmployeeRepository employeeRepository,
            EmployeeUnavailabilityRepository
                    unavailabilityRepository,
            ShiftRepository shiftRepository
    ) {
        this.employeeRepository = employeeRepository;
        this.unavailabilityRepository =
                unavailabilityRepository;
        this.shiftRepository = shiftRepository;
    }

    public List<EmployeeUnavailability> findOwn(
            String identitySubject
    ) {
        Employee employee = findEmployee(identitySubject);

        return unavailabilityRepository
                .findByEmployee_IdOrderByStartTimeAsc(
                        employee.getId()
                );
    }

    public EmployeeUnavailability createOwn(
            String identitySubject,
            CreateUnavailabilityRequest request
    ) {
        if (!request.endTime().isAfter(
                request.startTime()
        )) {
            throw new InvalidUnavailabilityTimeRangeException();
        }

        Employee employee = findEmployee(identitySubject);

        boolean overlapsUnavailability =
                unavailabilityRepository.existsOverlapping(
                        employee.getId(),
                        request.startTime(),
                        request.endTime()
                );

        if (overlapsUnavailability) {
            log.warn(
                    "Unavailability creation rejected because of overlapping unavailability: employeeId={}",
                    employee.getId()
            );
            throw new OverlappingUnavailabilityException();
        }

        boolean overlapsAssignedShift =
                shiftRepository
                        .existsAssignedShiftOverlapping(
                                employee.getId(),
                                request.startTime(),
                                request.endTime()
                        );

        if (overlapsAssignedShift) {
            log.warn(
                    "Unavailability creation rejected because of overlapping assigned shift: employeeId={}",
                    employee.getId()
            );
            throw new UnavailabilityOverlapsAssignedShiftException();
        }

        EmployeeUnavailability unavailability =
                new EmployeeUnavailability(
                        UUID.randomUUID(),
                        employee,
                        request.startTime(),
                        request.endTime(),
                        request.notes()
                );

        EmployeeUnavailability savedUnavailability =
                unavailabilityRepository.saveAndFlush(
                        unavailability
                );

        log.info(
                "Employee unavailability created: unavailabilityId={}, employeeId={}",
                savedUnavailability.getId(),
                employee.getId()
        );

        return savedUnavailability;
    }

    public void deleteOwn(
            String identitySubject,
            UUID unavailabilityId
    ) {
        Employee employee = findEmployee(identitySubject);

        EmployeeUnavailability unavailability =
                unavailabilityRepository
                        .findByIdAndEmployee_Id(
                                unavailabilityId,
                                employee.getId()
                        )
                        .orElseThrow(() ->
                                new EmployeeUnavailabilityNotFoundException(
                                        unavailabilityId
                                )
                        );

        unavailabilityRepository.delete(unavailability);
        unavailabilityRepository.flush();

        log.info(
                "Employee unavailability deleted: unavailabilityId={}, employeeId={}",
                unavailabilityId,
                employee.getId()
        );
    }

    private Employee findEmployee(String identitySubject) {
        return employeeRepository
                .findByIdentitySubject(identitySubject)
                .orElseThrow(
                        EmployeeIdentityNotLinkedException::new
                );
    }

    public List<EmployeeUnavailability> findForEmployee(
            UUID employeeId,
            LocalDateTime from,
            LocalDateTime to
    ) {
        if (from == null || to == null) {
            throw new InvalidUnavailabilityFilterRangeException(
                    "Both from and to must be provided"
            );
        }

        if (!to.isAfter(from)) {
            throw new InvalidUnavailabilityFilterRangeException(
                    "To must be after from"
            );
        }

        if (!employeeRepository.existsById(employeeId)) {
            throw new EmployeeNotFoundException(employeeId);
        }

        return unavailabilityRepository
                .findOverlappingRangeForEmployee(
                        employeeId,
                        from,
                        to
                );
    }
}