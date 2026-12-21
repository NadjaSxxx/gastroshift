package com.github.nadjasxxx.gastroshift.employee;


import com.github.nadjasxxx.gastroshift.shift.*;
import com.github.nadjasxxx.gastroshift.unavailability.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.dao.DataIntegrityViolationException;
import com.github.nadjasxxx.gastroshift.employee.EmployeeNotFoundException;
import com.github.nadjasxxx.gastroshift.employee.InactiveEmployeeException;
import com.github.nadjasxxx.gastroshift.employee.DuplicateEmployeeIdentityException;
import com.github.nadjasxxx.gastroshift.selfservice.EmployeeIdentityNotLinkedException;
import com.github.nadjasxxx.gastroshift.shift.UnassignedShiftCannotBePublishedException;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(DuplicateEmployeeEmailException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleDuplicateEmployeeEmail(
            DuplicateEmployeeEmailException exception
    ) {
        return new ApiError(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleDataIntegrityViolation(
            DataIntegrityViolationException exception
    ) {
        log.warn(
                "Request rejected because of a data integrity violation"
        );
        return new ApiError(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                "The request conflicts with existing data",
                Instant.now()
        );
    }

    @ExceptionHandler(DataAccessException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ApiError handleDataAccessException(
            DataAccessException exception
    ) {
        log.error(
                "Unexpected database access failure",
                exception
        );

        return new ApiError(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(),
                "An unexpected database error occurred",
                Instant.now()
        );
    }

    @ExceptionHandler(InvalidShiftTimeRangeException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleInvalidShiftTimeRange(
            InvalidShiftTimeRangeException exception
    ) {
        return new ApiError(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler({
            EmployeeNotFoundException.class,
            ShiftNotFoundException.class
    })
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError handleNotFound(RuntimeException exception) {
        return new ApiError(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler(OverlappingShiftException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleOverlappingShift(
            OverlappingShiftException exception
    ) {
        return new ApiError(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler(InvalidShiftFilterRangeException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleInvalidShiftFilterRange(
            InvalidShiftFilterRangeException exception
    ) {
        return new ApiError(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler(InactiveEmployeeException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleInactiveEmployee(
            InactiveEmployeeException exception
    ) {
        return new ApiError(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler(DuplicateEmployeeIdentityException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleDuplicateEmployeeIdentity(
            DuplicateEmployeeIdentityException exception
    ) {
        return new ApiError(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler(EmployeeIdentityNotLinkedException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError handleEmployeeIdentityNotLinked(
            EmployeeIdentityNotLinkedException exception
    ) {
        return new ApiError(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler(
            InvalidUnavailabilityTimeRangeException.class
    )
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleInvalidUnavailabilityTimeRange(
            InvalidUnavailabilityTimeRangeException exception
    ) {
        return new ApiError(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler({
            OverlappingUnavailabilityException.class,
            UnavailabilityOverlapsAssignedShiftException.class
    })
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleUnavailabilityConflict(
            RuntimeException exception
    ) {
        return new ApiError(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler(
            EmployeeUnavailabilityNotFoundException.class
    )
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError handleEmployeeUnavailabilityNotFound(
            EmployeeUnavailabilityNotFoundException exception
    ) {
        return new ApiError(
                HttpStatus.NOT_FOUND.value(),
                HttpStatus.NOT_FOUND.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler(
            EmployeeUnavailableForShiftException.class
    )
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleEmployeeUnavailableForShift(
            EmployeeUnavailableForShiftException exception
    ) {
        return new ApiError(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler(
            InvalidUnavailabilityFilterRangeException.class
    )
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleInvalidUnavailabilityFilterRange(
            InvalidUnavailabilityFilterRangeException exception
    ) {
        return new ApiError(
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }

    @ExceptionHandler(
            UnassignedShiftCannotBePublishedException.class
    )
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleUnassignedShiftCannotBePublished(
            UnassignedShiftCannotBePublishedException exception
    ) {
        return new ApiError(
                HttpStatus.CONFLICT.value(),
                HttpStatus.CONFLICT.getReasonPhrase(),
                exception.getMessage(),
                Instant.now()
        );
    }
}
