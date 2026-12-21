package com.github.nadjasxxx.gastroshift.employee;

import org.springframework.stereotype.Service;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Service
public class EmployeeService {
    private static final Logger log =
            LoggerFactory.getLogger(EmployeeService.class);

    private final EmployeeRepository employeeRepository;

    public EmployeeService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    public List<Employee> findAll() {
        return employeeRepository.findAll();
    }

    public Employee create(CreateEmployeeRequest request) {

        if (employeeRepository.existsByEmailIgnoreCase(request.email())) {
            throw new DuplicateEmployeeEmailException(request.email());
        }

        Employee employee = new Employee(
                UUID.randomUUID(),
                request.firstName(),
                request.lastName(),
                request.email(),
                true
        );
        Employee savedEmployee =
                employeeRepository.saveAndFlush(employee);

        log.info(
                "Employee created: employeeId={}, active={}",
                savedEmployee.getId(),
                savedEmployee.isActive()
        );

        return savedEmployee;
    }

    public Employee update(
            UUID employeeId,
            UpdateEmployeeRequest request
    ) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() ->
                        new EmployeeNotFoundException(employeeId)
                );
        boolean emailAlreadyExists =
                employeeRepository.existsByEmailIgnoreCaseAndIdNot(
                        request.email(),
                        employeeId
                );

        if (emailAlreadyExists) {
            throw new DuplicateEmployeeEmailException(request.email());
        }

        employee.updateDetails(
                request.firstName(),
                request.lastName(),
                request.email()
        );

        Employee savedEmployee =
                employeeRepository.saveAndFlush(employee);

        log.info(
                "Employee details updated: employeeId={}",
                savedEmployee.getId()
        );

        return savedEmployee;
    }

    public Employee updateStatus(
            UUID employeeId,
            UpdateEmployeeStatusRequest request
    ) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() ->
                        new EmployeeNotFoundException(employeeId)
                );

        boolean previousActiveStatus = employee.isActive();

        employee.updateActiveStatus(request.active());

        Employee savedEmployee =
                employeeRepository.saveAndFlush(employee);

        if (previousActiveStatus == savedEmployee.isActive()) {
            log.debug(
                    "Employee active status remained unchanged: employeeId={}, active={}",
                    employeeId,
                    savedEmployee.isActive()
            );
        } else {
            log.info(
                    "Employee active status changed: employeeId={}, previousActive={}, newActive={}",
                    employeeId,
                    previousActiveStatus,
                    savedEmployee.isActive()
            );
        }

        return savedEmployee;
    }

    public Employee findById(UUID employeeId) {
        return employeeRepository.findById(employeeId)
                .orElseThrow(() ->
                        new EmployeeNotFoundException(employeeId)
                );
    }

    public Employee linkIdentity(
            UUID employeeId,
            LinkEmployeeIdentityRequest request
    ) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() ->
                        new EmployeeNotFoundException(employeeId)
                );

        employeeRepository
                .findByIdentitySubject(request.identitySubject())
                .filter(existingEmployee ->
                        !existingEmployee.getId().equals(employeeId)
                )
                .ifPresent(existingEmployee -> {
                    throw new DuplicateEmployeeIdentityException(
                            request.identitySubject()
                    );
                });

        employee.linkIdentity(request.identitySubject());

        Employee savedEmployee =
                employeeRepository.saveAndFlush(employee);

        log.info(
                "Employee identity linked: employeeId={}",
                savedEmployee.getId()
        );

        return savedEmployee;
    }
}
