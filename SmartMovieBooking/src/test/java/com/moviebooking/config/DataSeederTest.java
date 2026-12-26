package com.moviebooking.config;

import com.moviebooking.model.*;
import com.moviebooking.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import java.util.Optional;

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
                missingSeats.stream()
                        .map(s -> java.util.Objects.requireNonNull(s).getSeatNumber())
                        .toList());
    }

    @Test
    void adminPasswordDefaultsToAdmin123WhenNotSet() throws Exception {
        UserRepository users = mock(UserRepository.class);
        when(users.findByEmail("admin@smartmovie.com")).thenReturn(Optional.empty());
        when(users.findByEmail("customer@smartmovie.com")).thenReturn(Optional.of(new User()));
        MovieRepository movies = mock(MovieRepository.class);
        when(movies.count()).thenReturn(1L); // skip seeding
        when(movies.findAll()).thenReturn(List.of());

        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(encoder.encode("admin123")).thenReturn("hashed_admin123");

        // No exception should be thrown when ADMIN_PASSWORD is blank (defaults to admin123)
        new DataSeeder().seed(
                users,
                movies,
                mock(TheatreRepository.class),
                mock(ScreenRepository.class),
                mock(ShowRepository.class),
                mock(SeatRepository.class),
                mock(FoodRepository.class),
                encoder,
                "" // blank password → should use default "admin123"
        ).run();
    }
}
