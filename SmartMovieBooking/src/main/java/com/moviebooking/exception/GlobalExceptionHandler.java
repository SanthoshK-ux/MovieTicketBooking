package com.moviebooking.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.ModelAndView;

/**
 * Friendly error page for business rule violations (seat already taken,
 * duplicate queue entry, invalid upload type and unexpected failures).
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IllegalStateException.class)
    public ModelAndView handleBusiness(IllegalStateException ex) {
        return errorView(ex.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ModelAndView handleValidation(IllegalArgumentException ex) {
        return errorView(ex.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ModelAndView handleTooLarge(MaxUploadSizeExceededException ex) {
        return errorView("Uploaded image is too large. Maximum size is 5 MB.");
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView handleGeneric(Exception ex) {
        logger.error("Unexpected error while processing a request.", ex);
        return errorView("Something went wrong while processing your request. Please try again.");
    }

    private ModelAndView errorView(String message) {
        ModelAndView mav = new ModelAndView("error");
        mav.addObject("message", message == null || message.isBlank() ? "Unexpected error." : message);
        return mav;
    }
}
