package com.moviebooking.config;

import com.moviebooking.controller.MovieController;
import org.junit.jupiter.api.Test;
import org.springframework.ui.Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ControllerParameterMetadataTest {

    @Test
    void compilerRetainsNamesRequiredBySpringMvc() throws NoSuchMethodException {
        var homeMethod = MovieController.class.getMethod(
                "home", Model.class, String.class, String.class, String.class, String.class);

        assertTrue(homeMethod.getParameters()[1].isNamePresent());
        assertEquals("search", homeMethod.getParameters()[1].getName());
    }
}
