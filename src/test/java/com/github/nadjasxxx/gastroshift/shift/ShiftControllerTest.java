package com.github.nadjasxxx.gastroshift.shift;

import com.github.nadjasxxx.gastroshift.unavailability.EmployeeUnavailability;
import com.github.nadjasxxx.gastroshift.unavailability.EmployeeUnavailabilityRepository;
import com.github.nadjasxxx.gastroshift.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.github.nadjasxxx.gastroshift.employee.Employee;
import com.github.nadjasxxx.gastroshift.employee.EmployeeRepository;
import org.junit.jupiter.api.AfterEach;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.hamcrest.Matchers.containsInAnyOrder;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@WithMockUser(roles = "MANAGER")
class ShiftControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Autowired
    private ShiftRepository shiftRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private EmployeeUnavailabilityRepository unavailabilityRepository;

    @BeforeEach
    void setUp() {
        cleanDatabase();
    }

    @AfterEach
    void tearDown() {
        cleanDatabase();
    }

    private void cleanDatabase() {
        shiftRepository.deleteAll();
        unavailabilityRepository.deleteAll();
        employeeRepository.deleteAll();
    }

    @Test
    void shouldCreateShift() throws Exception {
        String requestBody = """
            {
              "startTime": "2026-08-15T17:00:00",
              "endTime": "2026-08-15T23:30:00",
              "position": "Service",
              "notes": "Terrace"
            }
            """;

        mockMvc.perform(post("/api/shifts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.startTime").value("2026-08-15T17:00:00"))
                .andExpect(jsonPath("$.endTime").value("2026-08-15T23:30:00"))
                .andExpect(jsonPath("$.position").value("Service"))
                .andExpect(jsonPath("$.notes").value("Terrace"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void shouldReturnDraftAndPublishedShifts() throws Exception {
        Employee employee = employeeRepository.saveAndFlush(
                new Employee(
                        UUID.fromString(
                                "11111111-1111-1111-1111-111111111111"
                        ),
                        "Mira",
                        "Beispiel",
                        "mira.beispiel@example.com",
                        true
                )
        );

        Shift draftShift = new Shift(
                UUID.fromString(
                        "33333333-3333-3333-3333-333333333333"
                ),
                LocalDateTime.parse("2026-08-16T10:00:00"),
                LocalDateTime.parse("2026-08-16T16:00:00"),
                "Kitchen",
                null
        );

        Shift publishedShift = new Shift(
                UUID.fromString(
                        "44444444-4444-4444-4444-444444444444"
                ),
                LocalDateTime.parse("2026-08-17T10:00:00"),
                LocalDateTime.parse("2026-08-17T16:00:00"),
                "Service",
                "Terrace"
        );
        publishedShift.assignEmployee(employee);
        publishedShift.updateStatus(ShiftStatus.PUBLISHED);

        shiftRepository.saveAllAndFlush(
                List.of(draftShift, publishedShift)
        );

        mockMvc.perform(get("/api/shifts"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].status").value(
                        containsInAnyOrder("DRAFT", "PUBLISHED")
                ))
                .andExpect(jsonPath("$[*].position").value(
                        containsInAnyOrder("Kitchen", "Service")
                ));
    }

    @Test
    void shouldRejectShiftWhenEndIsNotAfterStart() throws Exception {
        String requestBody = """
            {
              "startTime": "2026-08-15T18:00:00",
              "endTime": "2026-08-15T17:00:00",
              "position": "Service"
            }
            """;

        mockMvc.perform(post("/api/shifts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("End time must be after start time"));
    }


    @Test
    void shouldAssignEmployeeToShift() throws Exception {
        UUID employeeId =
                UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        employeeRepository.save(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                true
        ));

        shiftRepository.save(new Shift(
                shiftId,
                LocalDateTime.parse("2026-08-20T17:00:00"),
                LocalDateTime.parse("2026-08-20T23:00:00"),
                "Service",
                null
        ));

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}/employee/{employeeId}",
                        shiftId,
                        employeeId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(shiftId.toString()))
                .andExpect(jsonPath("$.position").value("Service"))
                .andExpect(jsonPath("$.employee.id")
                        .value(employeeId.toString()))
                .andExpect(jsonPath("$.employee.firstName").value("Mira"))
                .andExpect(jsonPath("$.employee.lastName").value("Beispiel"))
                .andExpect(jsonPath("$.employee.email")
                        .value("mira.beispiel@example.com"));
    }

    @Test
    void shouldReturnNotFoundWhenAssigningUnknownShift() throws Exception {
        UUID employeeId =
                UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID unknownShiftId =
                UUID.fromString("99999999-9999-9999-9999-999999999999");

        employeeRepository.save(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                true
        ));

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}/employee/{employeeId}",
                        unknownShiftId,
                        employeeId
                ))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message")
                        .value("Shift not found: " + unknownShiftId));
    }

    @Test
    void shouldReturnNotFoundWhenAssigningUnknownEmployee() throws Exception {
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");
        UUID unknownEmployeeId =
                UUID.fromString("99999999-9999-9999-9999-999999999999");

        shiftRepository.save(new Shift(
                shiftId,
                LocalDateTime.parse("2026-08-20T17:00:00"),
                LocalDateTime.parse("2026-08-20T23:00:00"),
                "Service",
                null
        ));

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}/employee/{employeeId}",
                        shiftId,
                        unknownEmployeeId
                ))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message")
                        .value("Employee not found: " + unknownEmployeeId));
    }

    @Test
    void shouldRejectOverlappingAssignmentAndKeepExistingEmployee()
            throws Exception {
        UUID conflictingEmployeeId =
                UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID originalEmployeeId =
                UUID.fromString("22222222-2222-2222-2222-222222222222");
        UUID existingShiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");
        UUID targetShiftId =
                UUID.fromString("44444444-4444-4444-4444-444444444444");

        Employee conflictingEmployee = employeeRepository.save(new Employee(
                conflictingEmployeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                true
        ));

        Employee originalEmployee = employeeRepository.save(new Employee(
                originalEmployeeId,
                "Nora",
                "Muster",
                "nora.muster@example.com",
                true
        ));

        Shift existingShift = new Shift(
                existingShiftId,
                LocalDateTime.parse("2026-08-20T10:00:00"),
                LocalDateTime.parse("2026-08-20T16:00:00"),
                "Kitchen",
                null
        );
        existingShift.assignEmployee(conflictingEmployee);
        shiftRepository.save(existingShift);

        Shift targetShift = new Shift(
                targetShiftId,
                LocalDateTime.parse("2026-08-20T15:00:00"),
                LocalDateTime.parse("2026-08-20T18:00:00"),
                "Service",
                null
        );
        targetShift.assignEmployee(originalEmployee);
        shiftRepository.saveAndFlush(targetShift);

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}/employee/{employeeId}",
                        targetShiftId,
                        conflictingEmployeeId
                ))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value(
                        "Employee already has an overlapping shift: "
                                + conflictingEmployeeId
                ));

        Shift unchangedShift = shiftRepository.findById(targetShiftId)
                .orElseThrow();

        assertEquals(
                originalEmployeeId,
                unchangedShift.getEmployee().getId()
        );
    }

    @Test
    void shouldAllowAssignmentWhenShiftsOnlyTouchAtBoundary()
            throws Exception {
        UUID employeeId =
                UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID existingShiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");
        UUID targetShiftId =
                UUID.fromString("44444444-4444-4444-4444-444444444444");

        Employee employee = employeeRepository.save(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                true
        ));

        Shift existingShift = new Shift(
                existingShiftId,
                LocalDateTime.parse("2026-08-20T10:00:00"),
                LocalDateTime.parse("2026-08-20T16:00:00"),
                "Kitchen",
                null
        );
        existingShift.assignEmployee(employee);
        shiftRepository.save(existingShift);

        shiftRepository.saveAndFlush(new Shift(
                targetShiftId,
                LocalDateTime.parse("2026-08-20T16:00:00"),
                LocalDateTime.parse("2026-08-20T20:00:00"),
                "Service",
                null
        ));

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}/employee/{employeeId}",
                        targetShiftId,
                        employeeId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(targetShiftId.toString()))
                .andExpect(jsonPath("$.employee.id")
                        .value(employeeId.toString()));
    }

    @Test
    void shouldAllowAssigningSameEmployeeToSameShiftAgain()
            throws Exception {
        UUID employeeId =
                UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        Employee employee = employeeRepository.save(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                true
        ));

        Shift shift = new Shift(
                shiftId,
                LocalDateTime.parse("2026-08-20T10:00:00"),
                LocalDateTime.parse("2026-08-20T16:00:00"),
                "Kitchen",
                null
        );
        shift.assignEmployee(employee);
        shiftRepository.saveAndFlush(shift);

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}/employee/{employeeId}",
                        shiftId,
                        employeeId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(shiftId.toString()))
                .andExpect(jsonPath("$.employee.id")
                        .value(employeeId.toString()));
    }

    @Test
    void shouldUnassignEmployeeAndReturnPublishedShiftToDraft() throws Exception {
        UUID employeeId =
                UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        Employee employee = employeeRepository.save(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                true
        ));

        Shift shift = new Shift(
                shiftId,
                LocalDateTime.parse("2026-08-20T10:00:00"),
                LocalDateTime.parse("2026-08-20T16:00:00"),
                "Kitchen",
                null
        );
        shift.assignEmployee(employee);
        shift.updateStatus(ShiftStatus.PUBLISHED);
        shiftRepository.saveAndFlush(shift);

        mockMvc.perform(delete(
                        "/api/shifts/{shiftId}/employee",
                        shiftId
                ))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        Shift persistedShift = shiftRepository.findById(shiftId)
                .orElseThrow();

        assertNull(persistedShift.getEmployee());
        assertEquals(
                ShiftStatus.DRAFT,
                persistedShift.getStatus()
        );
    }

    @Test
    void shouldAllowUnassigningAlreadyUnassignedShift() throws Exception {
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        shiftRepository.saveAndFlush(new Shift(
                shiftId,
                LocalDateTime.parse("2026-08-20T10:00:00"),
                LocalDateTime.parse("2026-08-20T16:00:00"),
                "Kitchen",
                null
        ));

        mockMvc.perform(delete(
                        "/api/shifts/{shiftId}/employee",
                        shiftId
                ))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        Shift persistedShift = shiftRepository.findById(shiftId)
                .orElseThrow();

        assertNull(persistedShift.getEmployee());
        assertEquals(
                ShiftStatus.DRAFT,
                persistedShift.getStatus()
        );
    }

    @Test
    void shouldReturnNotFoundWhenUnassigningUnknownShift()
            throws Exception {
        UUID unknownShiftId =
                UUID.fromString("99999999-9999-9999-9999-999999999999");

        mockMvc.perform(delete(
                        "/api/shifts/{shiftId}/employee",
                        unknownShiftId
                ))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message")
                        .value("Shift not found: " + unknownShiftId));
    }

    @Test
    void shouldReturnShiftsOverlappingRequestedRange() throws Exception {
        shiftRepository.saveAll(List.of(
                new Shift(
                        UUID.fromString("11111111-1111-1111-1111-111111111111"),
                        LocalDateTime.parse("2026-09-07T08:00:00"),
                        LocalDateTime.parse("2026-09-07T10:00:00"),
                        "Ends at boundary",
                        null
                ),
                new Shift(
                        UUID.fromString("22222222-2222-2222-2222-222222222222"),
                        LocalDateTime.parse("2026-09-07T09:00:00"),
                        LocalDateTime.parse("2026-09-07T11:00:00"),
                        "Overlaps start",
                        null
                ),
                new Shift(
                        UUID.fromString("33333333-3333-3333-3333-333333333333"),
                        LocalDateTime.parse("2026-09-07T12:00:00"),
                        LocalDateTime.parse("2026-09-07T16:00:00"),
                        "Inside range",
                        null
                ),
                new Shift(
                        UUID.fromString("44444444-4444-4444-4444-444444444444"),
                        LocalDateTime.parse("2026-09-07T17:00:00"),
                        LocalDateTime.parse("2026-09-07T19:00:00"),
                        "Overlaps end",
                        null
                ),
                new Shift(
                        UUID.fromString("55555555-5555-5555-5555-555555555555"),
                        LocalDateTime.parse("2026-09-07T18:00:00"),
                        LocalDateTime.parse("2026-09-07T20:00:00"),
                        "Starts at boundary",
                        null
                )
        ));
        shiftRepository.flush();

        mockMvc.perform(get("/api/shifts")
                        .param("from", "2026-09-07T10:00:00")
                        .param("to", "2026-09-07T18:00:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].position")
                        .value("Overlaps start"))
                .andExpect(jsonPath("$[1].position")
                        .value("Inside range"))
                .andExpect(jsonPath("$[2].position")
                        .value("Overlaps end"));
    }

    @Test
    void shouldRejectShiftFilterWhenToIsMissing() throws Exception {
        mockMvc.perform(get("/api/shifts")
                        .param("from", "2026-09-07T10:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("Both from and to must be provided"));
    }

    @Test
    void shouldRejectShiftFilterWhenToIsNotAfterFrom()
            throws Exception {
        mockMvc.perform(get("/api/shifts")
                        .param("from", "2026-09-07T18:00:00")
                        .param("to", "2026-09-07T10:00:00"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("To must be after from"));
    }

    @Test
    void shouldRejectShiftFilterWithInvalidDateFormat()
            throws Exception {
        mockMvc.perform(get("/api/shifts")
                        .param("from", "not-a-date")
                        .param("to", "2026-09-07T18:00:00"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectAssignmentOfInactiveEmployee() throws Exception {
        UUID employeeId =
                UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        employeeRepository.saveAndFlush(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                false
        ));

        shiftRepository.saveAndFlush(new Shift(
                shiftId,
                LocalDateTime.parse("2026-09-10T10:00:00"),
                LocalDateTime.parse("2026-09-10T16:00:00"),
                "Service",
                null
        ));

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}/employee/{employeeId}",
                        shiftId,
                        employeeId
                ))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value(
                        "Employee is inactive: " + employeeId
                ));

        Shift unchangedShift = shiftRepository.findById(shiftId)
                .orElseThrow();

        assertNull(unchangedShift.getEmployee());
    }

    @Test
    void shouldAllowAssignmentAfterEmployeeReactivation()
            throws Exception {
        UUID employeeId =
                UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        employeeRepository.saveAndFlush(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                false
        ));

        shiftRepository.saveAndFlush(new Shift(
                shiftId,
                LocalDateTime.parse("2026-09-10T10:00:00"),
                LocalDateTime.parse("2026-09-10T16:00:00"),
                "Service",
                null
        ));

        mockMvc.perform(patch(
                        "/api/employees/{employeeId}/status",
                        employeeId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "active": true
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}/employee/{employeeId}",
                        shiftId,
                        employeeId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employee.id")
                        .value(employeeId.toString()))
                .andExpect(jsonPath("$.employee.active").value(true));
    }

    @Test
    void shouldUpdateShiftAndKeepEmployeeAssignment()
            throws Exception {
        UUID employeeId =
                UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        Employee employee = employeeRepository.save(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                true
        ));

        Shift shift = new Shift(
                shiftId,
                LocalDateTime.parse("2026-09-15T10:00:00"),
                LocalDateTime.parse("2026-09-15T16:00:00"),
                "Service",
                "Original notes"
        );
        shift.assignEmployee(employee);
        shiftRepository.saveAndFlush(shift);

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}",
                        shiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "startTime": "2026-09-15T12:00:00",
                              "endTime": "2026-09-15T18:00:00",
                              "position": "Kitchen",
                              "notes": "Updated shift"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(shiftId.toString()))
                .andExpect(jsonPath("$.startTime")
                        .value("2026-09-15T12:00:00"))
                .andExpect(jsonPath("$.endTime")
                        .value("2026-09-15T18:00:00"))
                .andExpect(jsonPath("$.position").value("Kitchen"))
                .andExpect(jsonPath("$.notes").value("Updated shift"))
                .andExpect(jsonPath("$.employee.id")
                        .value(employeeId.toString()));

        Shift persistedShift = shiftRepository.findById(shiftId)
                .orElseThrow();

        assertEquals(
                LocalDateTime.parse("2026-09-15T12:00:00"),
                persistedShift.getStartTime()
        );
        assertEquals(
                LocalDateTime.parse("2026-09-15T18:00:00"),
                persistedShift.getEndTime()
        );
        assertEquals("Kitchen", persistedShift.getPosition());
        assertEquals("Updated shift", persistedShift.getNotes());
        assertEquals(
                employeeId,
                persistedShift.getEmployee().getId()
        );
    }

    @Test
    void shouldUpdateUnassignedShift() throws Exception {
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        shiftRepository.saveAndFlush(new Shift(
                shiftId,
                LocalDateTime.parse("2026-09-15T10:00:00"),
                LocalDateTime.parse("2026-09-15T16:00:00"),
                "Service",
                "Original notes"
        ));

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}",
                        shiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                          "startTime": "2026-09-15T12:00:00",
                          "endTime": "2026-09-15T18:00:00",
                          "position": "Kitchen",
                          "notes": "Updated unassigned shift"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(shiftId.toString()))
                .andExpect(jsonPath("$.startTime")
                        .value("2026-09-15T12:00:00"))
                .andExpect(jsonPath("$.endTime")
                        .value("2026-09-15T18:00:00"))
                .andExpect(jsonPath("$.position").value("Kitchen"))
                .andExpect(jsonPath("$.notes")
                        .value("Updated unassigned shift"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.employee").doesNotExist());

        Shift persistedShift = shiftRepository.findById(shiftId)
                .orElseThrow();

        assertEquals(
                LocalDateTime.parse("2026-09-15T12:00:00"),
                persistedShift.getStartTime()
        );
        assertEquals(
                LocalDateTime.parse("2026-09-15T18:00:00"),
                persistedShift.getEndTime()
        );
        assertEquals("Kitchen", persistedShift.getPosition());
        assertEquals(
                "Updated unassigned shift",
                persistedShift.getNotes()
        );
        assertEquals(ShiftStatus.DRAFT, persistedShift.getStatus());
        assertNull(persistedShift.getEmployee());
    }

    @Test
    void shouldReturnNotFoundWhenUpdatingUnknownShift()
            throws Exception {
        UUID unknownShiftId =
                UUID.fromString("99999999-9999-9999-9999-999999999999");

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}",
                        unknownShiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "startTime": "2026-09-15T12:00:00",
                              "endTime": "2026-09-15T18:00:00",
                              "position": "Kitchen",
                              "notes": "Updated shift"
                            }
                            """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message")
                        .value("Shift not found: " + unknownShiftId));
    }

    @Test
    void shouldRejectUpdateWithInvalidTimeRangeAndKeepOriginalValues()
            throws Exception {
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        shiftRepository.saveAndFlush(new Shift(
                shiftId,
                LocalDateTime.parse("2026-09-15T10:00"),
                LocalDateTime.parse("2026-09-15T16:00:00"),
                "Service",
                "Original notes"
        ));

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}",
                        shiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "startTime": "2026-09-15T18:00:00",
                              "endTime": "2026-09-15T12:00:00",
                              "position": "Kitchen",
                              "notes": "Invalid update"
                            }
                            """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message")
                        .value("End time must be after start time"));

        Shift unchangedShift = shiftRepository.findById(shiftId)
                .orElseThrow();

        assertEquals(
                LocalDateTime.parse("2026-09-15T10:00:00"),
                unchangedShift.getStartTime()
        );
        assertEquals(
                LocalDateTime.parse("2026-09-15T16:00:00"),
                unchangedShift.getEndTime()
        );
        assertEquals("Service", unchangedShift.getPosition());
        assertEquals("Original notes", unchangedShift.getNotes());
    }

    @Test
    void shouldRejectUpdateWhenPositionIsMissing() throws Exception {
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        shiftRepository.saveAndFlush(new Shift(
                shiftId,
                LocalDateTime.parse("2026-09-15T10:00:00"),
                LocalDateTime.parse("2026-09-15T16:00:00"),
                "Service",
                null
        ));

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}",
                        shiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "startTime": "2026-09-15T12:00:00",
                              "endTime": "2026-09-15T18:00:00"
                            }
                            """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectOverlappingUpdateAndKeepOriginalValues()
            throws Exception {
        UUID employeeId =
                UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID existingShiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");
        UUID targetShiftId =
                UUID.fromString("44444444-4444-4444-4444-444444444444");

        Employee employee = employeeRepository.save(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                true
        ));

        Shift existingShift = new Shift(
                existingShiftId,
                LocalDateTime.parse("2026-09-15T10:00:00"),
                LocalDateTime.parse("2026-09-15T16:00:00"),
                "Kitchen",
                null
        );
        existingShift.assignEmployee(employee);
        shiftRepository.save(existingShift);

        Shift targetShift = new Shift(
                targetShiftId,
                LocalDateTime.parse("2026-09-15T18:00:00"),
                LocalDateTime.parse("2026-09-15T22:00:00"),
                "Service",
                "Original notes"
        );
        targetShift.assignEmployee(employee);
        shiftRepository.saveAndFlush(targetShift);

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}",
                        targetShiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "startTime": "2026-09-15T15:00:00",
                              "endTime": "2026-09-15T19:00:00",
                              "position": "Bar",
                              "notes": "Conflicting update"
                            }
                            """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value(
                        "Employee already has an overlapping shift: "
                                + employeeId
                ));

        Shift unchangedShift = shiftRepository.findById(targetShiftId)
                .orElseThrow();

        assertEquals(
                LocalDateTime.parse("2026-09-15T18:00:00"),
                unchangedShift.getStartTime()
        );
        assertEquals(
                LocalDateTime.parse("2026-09-15T22:00:00"),
                unchangedShift.getEndTime()
        );
        assertEquals("Service", unchangedShift.getPosition());
        assertEquals("Original notes", unchangedShift.getNotes());
        assertEquals(
                employeeId,
                unchangedShift.getEmployee().getId()
        );
    }

    @Test
    void shouldDeleteUnassignedShift() throws Exception {
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        shiftRepository.saveAndFlush(new Shift(
                shiftId,
                LocalDateTime.parse("2026-09-20T10:00:00"),
                LocalDateTime.parse("2026-09-20T16:00:00"),
                "Service",
                null
        ));

        mockMvc.perform(delete(
                        "/api/shifts/{shiftId}",
                        shiftId
                ))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertFalse(shiftRepository.existsById(shiftId));
    }

    @Test
    void shouldDeleteAssignedShiftWithoutDeletingEmployee()
            throws Exception {
        UUID employeeId =
                UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        Employee employee = employeeRepository.save(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                true
        ));

        Shift shift = new Shift(
                shiftId,
                LocalDateTime.parse("2026-09-20T10:00:00"),
                LocalDateTime.parse("2026-09-20T16:00:00"),
                "Service",
                null
        );
        shift.assignEmployee(employee);
        shiftRepository.saveAndFlush(shift);

        mockMvc.perform(delete(
                        "/api/shifts/{shiftId}",
                        shiftId
                ))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertFalse(shiftRepository.existsById(shiftId));
        assertTrue(employeeRepository.existsById(employeeId));
    }

    @Test
    void shouldReturnNotFoundWhenDeletingUnknownShift()
            throws Exception {
        UUID unknownShiftId =
                UUID.fromString("99999999-9999-9999-9999-999999999999");

        mockMvc.perform(delete(
                        "/api/shifts/{shiftId}",
                        unknownShiftId
                ))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message")
                        .value("Shift not found: " + unknownShiftId));
    }

    @Test
    void shouldReturnAssignedShiftById() throws Exception {
        UUID employeeId =
                UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        Employee employee = employeeRepository.save(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                true
        ));

        Shift shift = new Shift(
                shiftId,
                LocalDateTime.parse("2026-09-20T10:00:00"),
                LocalDateTime.parse("2026-09-20T16:00:00"),
                "Service",
                "Terrace"
        );
        shift.assignEmployee(employee);
        shiftRepository.saveAndFlush(shift);

        mockMvc.perform(get(
                        "/api/shifts/{shiftId}",
                        shiftId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(shiftId.toString()))
                .andExpect(jsonPath("$.startTime")
                        .value("2026-09-20T10:00:00"))
                .andExpect(jsonPath("$.endTime")
                        .value("2026-09-20T16:00:00"))
                .andExpect(jsonPath("$.position").value("Service"))
                .andExpect(jsonPath("$.notes").value("Terrace"))
                .andExpect(jsonPath("$.employee.id")
                        .value(employeeId.toString()))
                .andExpect(jsonPath("$.employee.firstName").value("Mira"));
    }

    @Test
    void shouldReturnUnassignedShiftById() throws Exception {
        UUID shiftId =
                UUID.fromString("33333333-3333-3333-3333-333333333333");

        shiftRepository.saveAndFlush(new Shift(
                shiftId,
                LocalDateTime.parse("2026-09-20T10:00:00"),
                LocalDateTime.parse("2026-09-20T16:00:00"),
                "Service",
                null
        ));

        mockMvc.perform(get(
                        "/api/shifts/{shiftId}",
                        shiftId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(shiftId.toString()))
                .andExpect(jsonPath("$.employee").doesNotExist());
    }

    @Test
    void shouldReturnNotFoundWhenFindingUnknownShift()
            throws Exception {
        UUID unknownShiftId =
                UUID.fromString("99999999-9999-9999-9999-999999999999");

        mockMvc.perform(get(
                        "/api/shifts/{shiftId}",
                        unknownShiftId
                ))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message")
                        .value("Shift not found: " + unknownShiftId));
    }

    @Test
    void shouldRejectAssignmentDuringEmployeeUnavailability()
            throws Exception {
        UUID employeeId = UUID.fromString(
                "11111111-1111-1111-1111-111111111111"
        );
        UUID shiftId = UUID.fromString(
                "33333333-3333-3333-3333-333333333333"
        );

        Employee employee = new Employee(
                employeeId,
                "Anna",
                "Nass",
                "anna.nass@example.com",
                true
        );
        employeeRepository.saveAndFlush(employee);

        unavailabilityRepository.saveAndFlush(
                new EmployeeUnavailability(
                        UUID.randomUUID(),
                        employee,
                        LocalDateTime.parse(
                                "2026-11-10T08:00:00"
                        ),
                        LocalDateTime.parse(
                                "2026-11-10T16:00:00"
                        ),
                        null
                )
        );

        shiftRepository.saveAndFlush(
                new Shift(
                        shiftId,
                        LocalDateTime.parse(
                                "2026-11-10T12:00:00"
                        ),
                        LocalDateTime.parse(
                                "2026-11-10T18:00:00"
                        ),
                        "Service",
                        null
                )
        );

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}/employee/{employeeId}",
                        shiftId,
                        employeeId
                ))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Employee is unavailable during shift: "
                                + employeeId
                ));
    }

    @Test
    void shouldRejectAssignedShiftUpdateDuringUnavailability()
            throws Exception {
        UUID employeeId = UUID.fromString(
                "11111111-1111-1111-1111-111111111111"
        );
        UUID shiftId = UUID.fromString(
                "33333333-3333-3333-3333-333333333333"
        );

        Employee employee = new Employee(
                employeeId,
                "Anna",
                "Nass",
                "anna.nass@example.com",
                true
        );
        employeeRepository.saveAndFlush(employee);

        unavailabilityRepository.saveAndFlush(
                new EmployeeUnavailability(
                        UUID.randomUUID(),
                        employee,
                        LocalDateTime.parse(
                                "2026-11-10T08:00:00"
                        ),
                        LocalDateTime.parse(
                                "2026-11-10T16:00:00"
                        ),
                        null
                )
        );

        Shift shift = new Shift(
                shiftId,
                LocalDateTime.parse("2026-11-10T18:00:00"),
                LocalDateTime.parse("2026-11-10T22:00:00"),
                "Service",
                null
        );
        shift.assignEmployee(employee);
        shiftRepository.saveAndFlush(shift);

        mockMvc.perform(put(
                        "/api/shifts/{shiftId}",
                        shiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "startTime": "2026-11-10T12:00:00",
                              "endTime": "2026-11-10T18:00:00",
                              "position": "Service",
                              "notes": null
                            }
                            """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Employee is unavailable during shift: "
                                + employeeId
                ));
    }

    @Test
    void shouldPublishAssignedShift() throws Exception {
        UUID employeeId =
                UUID.fromString(
                        "11111111-1111-1111-1111-111111111111"
                );
        UUID shiftId =
                UUID.fromString(
                        "33333333-3333-3333-3333-333333333333"
                );

        Employee employee = employeeRepository.save(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                true
        ));

        Shift shift = new Shift(
                shiftId,
                LocalDateTime.parse("2026-12-01T10:00:00"),
                LocalDateTime.parse("2026-12-01T16:00:00"),
                "Service",
                null
        );
        shift.assignEmployee(employee);
        shiftRepository.saveAndFlush(shift);

        mockMvc.perform(patch(
                        "/api/shifts/{shiftId}/status",
                        shiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "status": "PUBLISHED"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id")
                        .value(shiftId.toString()))
                .andExpect(jsonPath("$.status")
                        .value("PUBLISHED"));

        Shift publishedShift = shiftRepository.findById(shiftId)
                .orElseThrow();

        assertEquals(
                ShiftStatus.PUBLISHED,
                publishedShift.getStatus()
        );
    }

    @Test
    void shouldRejectPublishingUnassignedShift() throws Exception {
        UUID shiftId =
                UUID.fromString(
                        "33333333-3333-3333-3333-333333333333"
                );

        shiftRepository.saveAndFlush(new Shift(
                shiftId,
                LocalDateTime.parse("2026-12-01T10:00:00"),
                LocalDateTime.parse("2026-12-01T16:00:00"),
                "Service",
                null
        ));

        mockMvc.perform(patch(
                        "/api/shifts/{shiftId}/status",
                        shiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "status": "PUBLISHED"
                            }
                            """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error")
                        .value("Conflict"))
                .andExpect(jsonPath("$.message").value(
                        "Cannot publish unassigned shift: "
                                + shiftId
                ));

        Shift unchangedShift = shiftRepository.findById(shiftId)
                .orElseThrow();

        assertEquals(
                ShiftStatus.DRAFT,
                unchangedShift.getStatus()
        );
    }

    @Test
    void shouldReturnPublishedShiftToDraft() throws Exception {
        UUID employeeId =
                UUID.fromString(
                        "11111111-1111-1111-1111-111111111111"
                );
        UUID shiftId =
                UUID.fromString(
                        "33333333-3333-3333-3333-333333333333"
                );

        Employee employee = employeeRepository.save(new Employee(
                employeeId,
                "Mira",
                "Beispiel",
                "mira.beispiel@example.com",
                true
        ));

        Shift shift = new Shift(
                shiftId,
                LocalDateTime.parse("2026-12-01T10:00:00"),
                LocalDateTime.parse("2026-12-01T16:00:00"),
                "Service",
                null
        );
        shift.assignEmployee(employee);
        shift.updateStatus(ShiftStatus.PUBLISHED);
        shiftRepository.saveAndFlush(shift);

        mockMvc.perform(patch(
                        "/api/shifts/{shiftId}/status",
                        shiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "status": "DRAFT"
                            }
                            """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status")
                        .value("DRAFT"));

        Shift draftShift = shiftRepository.findById(shiftId)
                .orElseThrow();

        assertEquals(
                ShiftStatus.DRAFT,
                draftShift.getStatus()
        );
    }

    @Test
    void shouldReturnNotFoundWhenUpdatingStatusOfUnknownShift()
            throws Exception {
        UUID unknownShiftId =
                UUID.fromString(
                        "99999999-9999-9999-9999-999999999999"
                );

        mockMvc.perform(patch(
                        "/api/shifts/{shiftId}/status",
                        unknownShiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "status": "PUBLISHED"
                            }
                            """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error")
                        .value("Not Found"))
                .andExpect(jsonPath("$.message").value(
                        "Shift not found: " + unknownShiftId
                ));
    }

    @Test
    void shouldRejectStatusUpdateWhenStatusIsMissing()
            throws Exception {
        UUID shiftId =
                UUID.fromString(
                        "33333333-3333-3333-3333-333333333333"
                );

        shiftRepository.saveAndFlush(new Shift(
                shiftId,
                LocalDateTime.parse("2026-12-01T10:00:00"),
                LocalDateTime.parse("2026-12-01T16:00:00"),
                "Service",
                null
        ));

        mockMvc.perform(patch(
                        "/api/shifts/{shiftId}/status",
                        shiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                            }
                            """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectUnknownShiftStatus() throws Exception {
        UUID shiftId =
                UUID.fromString(
                        "33333333-3333-3333-3333-333333333333"
                );

        shiftRepository.saveAndFlush(new Shift(
                shiftId,
                LocalDateTime.parse("2026-12-01T10:00:00"),
                LocalDateTime.parse("2026-12-01T16:00:00"),
                "Service",
                null
        ));

        mockMvc.perform(patch(
                        "/api/shifts/{shiftId}/status",
                        shiftId
                )
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {
                              "status": "READY"
                            }
                            """))
                .andExpect(status().isBadRequest());
    }
}