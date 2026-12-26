package com.moviebooking.config;

import com.moviebooking.model.Movie;
import com.moviebooking.model.MovieStatus;
import com.moviebooking.model.Screen;
import com.moviebooking.model.Seat;
import com.moviebooking.model.Show;
import com.moviebooking.model.Theatre;
import com.moviebooking.model.User;
import com.moviebooking.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataSeederTest {

    @Test
    void createsOnlyMissingSeatsForExistingShow() {
        DataSeeder seeder = new DataSeeder();
        Movie movie = new Movie("Movie", "", "", "", 120, null, MovieStatus.NOW_SHOWING, null);
        Theatre theatre = new Theatre("Theatre", "Chennai", "");
        Screen screen = new Screen(theatre, "Screen 1", 2, 2);
        Show show = new Show(movie, screen, LocalDate.now(), LocalTime.NOON, BigDecimal.valueOf(200));
        List<Seat> existingSeats = List.of(new Seat(show, "A1", 0, 1, true));

        List<Seat> missingSeats = seeder.missingSeatsForShow(show, existingSeats);

        assertEquals(List.of("A2", "B1", "B2"),
                missingSeats.stream().map(seat -> java.util.Objects.requireNonNull(seat).getSeatNumber()).toList());
    }

    @Test
    @SuppressWarnings("null")
    void renderStartupRequiresAdminPasswordBeforeCreatingInitialAdmin() throws Exception {
        UserRepository users = mock(UserRepository.class);
        when(users.findByEmail("admin@smartmovie.com")).thenReturn(Optional.empty());

        CommandLineRunner seeder = new DataSeeder().seed(
                users,
                mock(MovieRepository.class),
                mock(TheatreRepository.class),
                mock(ScreenRepository.class),
                mock(ShowRepository.class),
                mock(SeatRepository.class),
                mock(FoodRepository.class),
                mock(PasswordEncoder.class),
                "",
                true);

        IllegalStateException exception = assertThrows(IllegalStateException.class, seeder::run);

        assertTrue(exception.getMessage().contains("ADMIN_PASSWORD"));
        verify(users, never()).save(any(User.class));
    }
}
