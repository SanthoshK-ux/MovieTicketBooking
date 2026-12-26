package com.moviebooking.config;

import com.moviebooking.model.*;
import com.moviebooking.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

/**
 * Seeds and synchronizes default admin/customer accounts, 42 real-world movies
 * (with official posters, ratings, votes, formats, cast & director), multi-city
 * multiplex theatres, screens, multi-day showtimes, per-show seats and food items.
 */
@Configuration
public class DataSeeder {

    private static final String ADMIN_EMAIL = "admin@smartmovie.com";
    private static final String CUSTOMER_EMAIL = "customer@smartmovie.com";

    @Bean
    CommandLineRunner seed(UserRepository users,
                           MovieRepository movies,
                           TheatreRepository theatres,
                           ScreenRepository screens,
                           ShowRepository shows,
                           SeatRepository seats,
                           FoodRepository food,
                           PasswordEncoder encoder,
                           @Value("${ADMIN_PASSWORD:}") String adminPassword,
                           @Value("${RENDER:false}") boolean renderEnvironment) {
        return args -> {
            if (users.findByEmail(ADMIN_EMAIL).isEmpty()) {
                if (renderEnvironment && adminPassword.isBlank()) {
                    throw new IllegalStateException(
                            "ADMIN_PASSWORD must be set in the Render environment before the first startup.");
                }
                String password = adminPassword.isBlank() ? "admin123" : adminPassword;
                users.save(new User("Smart Admin", ADMIN_EMAIL, encoder.encode(password), Role.ADMIN));
            }
            if (users.findByEmail(CUSTOMER_EMAIL).isEmpty()) {
                users.save(new User("Sample Customer", CUSTOMER_EMAIL, encoder.encode("customer123"), Role.CUSTOMER));
            }

            List<Movie> catalog = buildRealWorldMovies();
            List<Movie> allMovies = syncMovies(movies, catalog);

            List<Theatre> allTheatres = syncTheatres(theatres);
            List<Screen> allScreens = syncScreens(screens, allTheatres);

            syncShowsAndSeats(shows, seats, allMovies, allScreens);

            if (food.count() == 0) {
                food.saveAll(Objects.requireNonNull(List.of(
                        new FoodItem("Classic Butter Popcorn", "Freshly popped corn with golden butter.", "Snacks",
                                BigDecimal.valueOf(180), "/images/food/popcorn.svg"),
                        new FoodItem("Cheese Nachos", "Crunchy nachos with molten cheese and salsa.", "Snacks",
                                BigDecimal.valueOf(220), "/images/food/nachos.svg"),
                        new FoodItem("Cola (Large)", "Chilled 500 ml cola served with ice.", "Beverages",
                                BigDecimal.valueOf(120), "/images/food/coke.svg"),
                        new FoodItem("Paneer Tikka Wrap", "Grilled paneer tikka rolled in a soft paratha.", "Meals",
                                BigDecimal.valueOf(260), "/images/food/wrap.svg"),
                        new FoodItem("Choco Lava Brownie", "Warm brownie with a molten chocolate centre.", "Desserts",
                                BigDecimal.valueOf(190), "/images/food/brownie.svg"),
                        new FoodItem("Cappuccino", "Double-shot cappuccino with velvet foam.", "Beverages",
                                BigDecimal.valueOf(150), "/images/food/coffee.svg"))));
            }
        };
    }

    private List<Movie> syncMovies(MovieRepository movieRepo, List<Movie> catalog) {
        List<Movie> existing = movieRepo.findAll();
        Map<String, Movie> byTitle = new LinkedHashMap<>();
        for (Movie m : existing) {
            if (m.getTitle() != null && m.getTitle().startsWith("Mission: Impossible")) {
                m.setTitle("Mission: Impossible - The Final Reckoning");
            }
            byTitle.put(m.getTitle().toLowerCase(Locale.ROOT), m);
        }

        List<Movie> toSave = new ArrayList<>();
        for (Movie spec : catalog) {
            Movie target = byTitle.get(spec.getTitle().toLowerCase(Locale.ROOT));
            if (target == null) {
                toSave.add(spec);
            } else {
                target.setTitle(spec.getTitle());
                target.setDescription(spec.getDescription());
                target.setGenre(spec.getGenre());
                target.setLanguage(spec.getLanguage());
                target.setDurationMinutes(spec.getDurationMinutes());
                target.setReleaseDate(spec.getReleaseDate());
                target.setStatus(spec.getStatus());
                if (target.getPosterUrl() == null || target.getPosterUrl().endsWith(".svg") || target.getPosterUrl().isBlank()) {
                    target.setPosterUrl(spec.getPosterUrl());
                }
                target.setRating(spec.getRating());
                target.setVotes(spec.getVotes());
                target.setCertificate(spec.getCertificate());
                target.setFormats(spec.getFormats());
                target.setCastInfo(spec.getCastInfo());
                target.setDirector(spec.getDirector());
                target.setTagline(spec.getTagline());
                toSave.add(target);
            }
        }
        movieRepo.saveAll(toSave);
        return movieRepo.findAll();
    }

    private List<Theatre> syncTheatres(TheatreRepository theatreRepo) {
        List<Theatre> specs = List.of(
                new Theatre("PVR Sathyam Cinemas", "Chennai", "8, Thiru Vi Ka Rd, Royapettah, Chennai"),
                new Theatre("INOX National - Marina Mall", "Chennai", "OMR, Egattur, Chennai"),
                new Theatre("AGS Cinemas - Navalur", "Chennai", "OMR, Navalur, Chennai"),
                new Theatre("Cinepolis - BSR Mall", "Chennai", "Seevaram, Thoraipakkam, OMR, Chennai"),
                new Theatre("Palazzo - Nexus Vijaya Mall", "Chennai", "Arcot Rd, Vadapalani, Chennai"),
                new Theatre("Rohini Silver Screens", "Chennai", "Poonamallee High Rd, Koyambedu, Chennai"),
                new Theatre("PVR Forum Rex Walk", "Bengaluru", "Brigade Rd, Shanthala Nagar, Bengaluru"),
                new Theatre("INOX Garuda Mall", "Bengaluru", "Magrath Rd, Ashok Nagar, Bengaluru"),
                new Theatre("PVR ICON - Phoenix Palladium", "Mumbai", "Lower Parel, Mumbai"),
                new Theatre("INOX Megaplex - Inorbit Mall", "Mumbai", "New Link Rd, Malad West, Mumbai"),
                new Theatre("AMB Cinemas - Gachibowli", "Hyderabad", "Sarath City Capital Mall, Kondapur, Hyderabad"),
                new Theatre("Prasads Multiplex", "Hyderabad", "NTR Gardens, Necklace Rd, Hyderabad")
        );

        Map<String, Theatre> existing = new LinkedHashMap<>();
        for (Theatre t : theatreRepo.findAll()) {
            existing.put(t.getName().toLowerCase(Locale.ROOT), t);
        }
        for (Theatre spec : specs) {
            if (!existing.containsKey(spec.getName().toLowerCase(Locale.ROOT))) {
                theatreRepo.save(spec);
            }
        }
        return theatreRepo.findAllByOrderByNameAsc();
    }

    private List<Screen> syncScreens(ScreenRepository screenRepo, List<Theatre> allTheatres) {
        Map<String, Theatre> byName = new LinkedHashMap<>();
        for (Theatre t : allTheatres) {
            byName.put(t.getName().toLowerCase(Locale.ROOT), t);
        }

        List<Screen> existing = screenRepo.findAllByOrderByIdAsc();
        Set<String> existingKeys = new HashSet<>();
        for (Screen s : existing) {
            existingKeys.add(s.getTheatre().getId() + "|" + s.getName().toLowerCase(Locale.ROOT));
        }

        record ScreenSpec(String theatre, String name, int rows, int cols) {}
        List<ScreenSpec> specs = List.of(
                new ScreenSpec("PVR Sathyam Cinemas", "Main Screen · Dolby Atmos", 8, 12),
                new ScreenSpec("PVR Sathyam Cinemas", "Serene Screen 2 · 4K", 7, 10),
                new ScreenSpec("INOX National - Marina Mall", "IMAX 2D", 8, 12),
                new ScreenSpec("INOX National - Marina Mall", "INSIGNIA Screen 2", 6, 10),
                new ScreenSpec("AGS Cinemas - Navalur", "Screen 1 · 4K Laser", 8, 12),
                new ScreenSpec("AGS Cinemas - Navalur", "Screen 2 · Dolby 7.1", 7, 10),
                new ScreenSpec("Cinepolis - BSR Mall", "VIP Screen 1", 6, 10),
                new ScreenSpec("Palazzo - Nexus Vijaya Mall", "IMAX 2D", 8, 12),
                new ScreenSpec("Palazzo - Nexus Vijaya Mall", "Dolby Atmos Screen 2", 7, 10),
                new ScreenSpec("Rohini Silver Screens", "Main Screen · 4K RGB Laser", 8, 12),
                new ScreenSpec("PVR Forum Rex Walk", "LUXE Screen 1", 6, 10),
                new ScreenSpec("PVR Forum Rex Walk", "Dolby Atmos 2", 8, 12),
                new ScreenSpec("INOX Garuda Mall", "INSIGNIA 2D", 7, 10),
                new ScreenSpec("PVR ICON - Phoenix Palladium", "IMAX 2D", 8, 12),
                new ScreenSpec("PVR ICON - Phoenix Palladium", "LUXE Screen 2", 6, 10),
                new ScreenSpec("INOX Megaplex - Inorbit Mall", "4DX Screen 1", 7, 10),
                new ScreenSpec("AMB Cinemas - Gachibowli", "Laser Atmos 1", 8, 12),
                new ScreenSpec("AMB Cinemas - Gachibowli", "VIP Screen 2", 6, 10),
                new ScreenSpec("Prasads Multiplex", "PCX Large Screen", 8, 12)
        );

        for (ScreenSpec sp : specs) {
            Theatre t = byName.get(sp.theatre().toLowerCase(Locale.ROOT));
            if (t != null) {
                String key = t.getId() + "|" + sp.name().toLowerCase(Locale.ROOT);
                if (!existingKeys.contains(key)) {
                    screenRepo.save(new Screen(t, sp.name(), sp.rows(), sp.cols()));
                }
            }
        }
        return screenRepo.findAllByOrderByIdAsc();
    }

    private void syncShowsAndSeats(ShowRepository shows, SeatRepository seats,
                                   List<Movie> allMovies, List<Screen> allScreens) {
        List<Movie> nowShowing = allMovies.stream()
                .filter(m -> m.getStatus() == MovieStatus.NOW_SHOWING)
                .toList();
        if (nowShowing.isEmpty() || allScreens.isEmpty()) {
            return;
        }

        LocalDate today = LocalDate.now();
        LocalTime[] slots = {
                LocalTime.of(10, 15),
                LocalTime.of(13, 45),
                LocalTime.of(17, 30),
                LocalTime.of(21, 15)
        };

        Map<String, Integer> showCountByMovieCity = new HashMap<>();
        for (Show s : shows.findByShowDateGreaterThanEqualOrderByShowDateAscShowTimeAsc(today)) {
            String key = s.getMovie().getId() + "|" + s.getScreen().getTheatre().getCity();
            showCountByMovieCity.merge(key, 1, (current, increment) -> current + increment);
            ensureSeatsForShow(s, seats);
        }

        List<Seat> seatBatch = new ArrayList<>(1024);
        for (int day = 0; day < 3; day++) {
            LocalDate showDate = today.plusDays(day);
            for (int sIdx = 0; sIdx < allScreens.size(); sIdx++) {
                Screen screen = allScreens.get(sIdx);
                String city = screen.getTheatre().getCity();
                BigDecimal price = priceForScreen(screen);

                for (int slot = 0; slot < slots.length; slot++) {
                    LocalTime slotTime = slots[slot];
                    if (shows.existsByScreenIdAndShowDateAndShowTime(screen.getId(), showDate, slotTime)) {
                        continue;
                    }

                    int offset = (sIdx * slots.length + slot + day * 5) % nowShowing.size();
                    Movie chosen = pickMovieForCity(nowShowing, showCountByMovieCity, city, offset);
                    showCountByMovieCity.merge(chosen.getId() + "|" + city, 1,
                            (current, increment) -> current + increment);

                    Show show = shows.save(new Show(chosen, screen, showDate, slotTime, price));
                    for (int row = 0; row < screen.getTotalRows(); row++) {
                        for (int col = 1; col <= screen.getTotalCols(); col++) {
                            String number = Character.toString((char) ('A' + row)) + col;
                            seatBatch.add(new Seat(show, number, row, col, row < 2));
                        }
                    }
                    if (seatBatch.size() >= 1000) {
                        seats.saveAll(seatBatch);
                        seatBatch.clear();
                    }
                }
            }
        }
        if (!seatBatch.isEmpty()) {
            seats.saveAll(seatBatch);
        }
    }

    void ensureSeatsForShow(Show show, SeatRepository seats) {
        List<Seat> existingSeats = seats.findByShowIdOrderBySeatRowAscSeatColAsc(show.getId());
        List<Seat> missingSeats = missingSeatsForShow(show, existingSeats);
        if (!missingSeats.isEmpty()) {
            seats.saveAll(missingSeats);
        }
    }

    List<Seat> missingSeatsForShow(Show show, List<Seat> existingSeats) {
        Set<String> seatNumbers = new HashSet<>();
        for (Seat seat : existingSeats) {
            seatNumbers.add(seat.getSeatNumber());
        }

        List<Seat> missingSeats = new ArrayList<>();
        Screen screen = show.getScreen();
        for (int row = 0; row < screen.getTotalRows(); row++) {
            for (int col = 1; col <= screen.getTotalCols(); col++) {
                String number = Character.toString((char) ('A' + row)) + col;
                if (seatNumbers.add(number)) {
                    missingSeats.add(new Seat(show, number, row, col, row < 2));
                }
            }
        }
        return missingSeats;
    }

    private Movie pickMovieForCity(List<Movie> nowShowing, Map<String, Integer> counts, String city, int offset) {
        Movie best = nowShowing.get(offset);
        int bestCount = counts.getOrDefault(best.getId() + "|" + city, 0);
        for (int i = 1; i < nowShowing.size(); i++) {
            Movie candidate = nowShowing.get((offset + i) % nowShowing.size());
            int c = counts.getOrDefault(candidate.getId() + "|" + city, 0);
            if (c < bestCount) {
                best = candidate;
                bestCount = c;
            }
        }
        return best;
    }

    private BigDecimal priceForScreen(Screen screen) {
        String name = screen.getName().toLowerCase(Locale.ROOT);
        if (name.contains("imax") || name.contains("4dx") || name.contains("pcx")) {
            return BigDecimal.valueOf(340);
        }
        if (name.contains("luxe") || name.contains("vip") || name.contains("insignia")) {
            return BigDecimal.valueOf(290);
        }
        if (name.contains("atmos") || name.contains("laser")) {
            return BigDecimal.valueOf(230);
        }
        return BigDecimal.valueOf(190);
    }

    private List<Movie> buildRealWorldMovies() {
        return List.of(
                // ================= TAMIL & PAN-INDIA (NOW SHOWING) =================
                new Movie("Pushpa 2: The Rule",
                        "Pushpa Raj expands his red sandalwood syndicate across international borders while facing an unrelenting showdown with SP Bhanwar Singh Shekhawat.",
                        "Action, Drama, Thriller", "Telugu", 200, LocalDate.of(2024, 12, 5), MovieStatus.NOW_SHOWING,
                        "/images/movies/pushpa-2.jpg")
                        .withBmsDetails(8.7, "490.5K Votes", "UA", "2D, IMAX 2D, 4DX, Dolby Atmos",
                                "Allu Arjun, Rashmika Mandanna, Fahadh Faasil, Jagapathi Babu", "Sukumar", "The Rule Begins"),

                new Movie("Amaran",
                        "Based on the inspiring true story of Major Mukund Varadarajan, chronicling his courage, leadership, and enduring love amidst counter-terrorism operations in Kashmir.",
                        "Biography, Action, Drama", "Tamil", 167, LocalDate.of(2024, 10, 31), MovieStatus.NOW_SHOWING,
                        "/images/movies/amaran.jpg")
                        .withBmsDetails(9.4, "214.6K Votes", "UA", "2D, Dolby Atmos",
                                "Sivakarthikeyan, Sai Pallavi, Bhuvan Arora, Rahul Bose", "Rajkumar Periasamy", "A True Soldier's Saga"),

                new Movie("Leo",
                        "Parthiban is a mild-mannered cafe owner in Kashmir who fends off a gang of murderous thugs, drawing attention from a ruthless drug cartel claiming he is their long-lost Leo.",
                        "Action, Thriller", "Tamil", 164, LocalDate.of(2023, 10, 19), MovieStatus.NOW_SHOWING,
                        "/images/movies/leo.jpg")
                        .withBmsDetails(8.5, "285.4K Votes", "UA", "2D, IMAX 2D, Dolby Atmos",
                                "Vijay, Trisha Krishnan, Sanjay Dutt, Arjun Sarja", "Lokesh Kanagaraj", "Bloody Sweet"),

                new Movie("Vikram",
                        "A special investigator discovers a case of serial killings is not what it seems, leading to a high-stakes war against a masked syndicate and its ruthless kingpin.",
                        "Action, Thriller", "Tamil", 175, LocalDate.of(2022, 6, 3), MovieStatus.NOW_SHOWING,
                        "/images/movies/vikram.jpg")
                        .withBmsDetails(9.1, "340.2K Votes", "UA", "2D, IMAX 2D",
                                "Kamal Haasan, Vijay Sethupathi, Fahadh Faasil, Suriya", "Lokesh Kanagaraj", "Once Upon a Time There Lived a Ghost"),

                new Movie("Jailer",
                        "A retired jailer sets out on a relentless mission across India to track down the eccentric idol-smuggling gang behind his son's disappearance.",
                        "Action, Comedy, Thriller", "Tamil", 168, LocalDate.of(2023, 8, 10), MovieStatus.NOW_SHOWING,
                        "/images/movies/jailer.jpg")
                        .withBmsDetails(8.6, "260.1K Votes", "UA", "2D, Dolby Atmos",
                                "Rajinikanth, Mohanlal, Shivarajkumar, Ramya Krishnan", "Nelson Dilipkumar", "Tiger Ka Hukum"),

                new Movie("The Greatest of All Time",
                        "Gandhi, a veteran hostage negotiator and field operative of a special anti-terror squad, confronts ghosts from an old mission that threaten his family.",
                        "Action, Sci-Fi, Thriller", "Tamil", 183, LocalDate.of(2024, 9, 5), MovieStatus.NOW_SHOWING,
                        "/images/movies/goat.jpg")
                        .withBmsDetails(8.0, "195.8K Votes", "UA", "2D, IMAX 2D, EPIQ",
                                "Vijay, Prashanth, Prabhu Deva, Sneha, Meenakshi Chaudhary", "Venkat Prabhu", "A Venkat Prabhu Hero"),

                new Movie("Vettaiyan",
                        "A maverick encounter specialist crosses paths with a compassionate educator while investigating a corporate crime network exploiting innocent students.",
                        "Action, Crime, Drama", "Tamil", 163, LocalDate.of(2024, 10, 10), MovieStatus.NOW_SHOWING,
                        "/images/movies/vettaiyan.jpg")
                        .withBmsDetails(8.1, "142.3K Votes", "UA", "2D, Dolby Atmos",
                                "Rajinikanth, Amitabh Bachchan, Fahadh Faasil, Rana Daggubati, Manju Warrier", "T. J. Gnanavel", "The Hunter Arrives"),

                new Movie("Viduthalai Part 2",
                        "Revolutionary leader Perumal Vaathiyaar recounts his journey from idealist teacher to feared rebel as constable Kumaresan stands torn between duty and conscience.",
                        "Crime, Drama, Thriller", "Tamil", 172, LocalDate.of(2024, 12, 20), MovieStatus.NOW_SHOWING,
                        "/images/movies/viduthalai-2.jpg")
                        .withBmsDetails(9.0, "78.4K Votes", "A", "2D",
                                "Vijay Sethupathi, Soori, Manju Warrier, Kishore", "Vetrimaaran", "The Liberation Continues"),

                new Movie("Maharaja",
                        "A quiet barber walks into a police station to report that his prized 'Lakshmi' has been stolen, unravelling a dark web of revenge and shocking truth.",
                        "Action, Drama, Thriller", "Tamil", 141, LocalDate.of(2024, 6, 14), MovieStatus.NOW_SHOWING,
                        "/images/movies/maharaja.jpg")
                        .withBmsDetails(9.3, "168.9K Votes", "UA", "2D",
                                "Vijay Sethupathi, Anurag Kashyap, Mamta Mohandas, Natarajan Subramaniam", "Nithilan Saminathan", "A Father's Relentless Quest"),

                new Movie("Meiyazhagan",
                        "After twenty-two years, a man returns to his ancestral town for a cousin's wedding and spends an unforgettable night with a warm-hearted stranger who knows his soul.",
                        "Drama, Family", "Tamil", 177, LocalDate.of(2024, 9, 27), MovieStatus.NOW_SHOWING,
                        "/images/movies/meiyazhagan.jpg")
                        .withBmsDetails(9.5, "112.4K Votes", "U", "2D",
                                "Karthi, Arvind Swamy, Sri Divya, Rajkiran", "C. Prem Kumar", "Memories That Heal"),

                new Movie("Lubber Pandhu",
                        "A fierce gully cricket rivalry between a veteran village batter and a rising young pacer collides with family pride and love.",
                        "Drama, Sports", "Tamil", 146, LocalDate.of(2024, 9, 20), MovieStatus.NOW_SHOWING,
                        "/images/movies/lubber-pandhu.jpg")
                        .withBmsDetails(9.4, "95.1K Votes", "U", "2D",
                                "Harish Kalyan, Attakathi Dinesh, Sanjana Krishnamoorthy, Swasika", "Tamizharasan Pachamuthu", "Every Ball Counts"),

                new Movie("Ponniyin Selvan: I",
                        "Vandiyathevan sets out across the Chola empire to deliver a crucial message from Crown Prince Aditha Karikalan amidst palace intrigue and impending war.",
                        "Action, Adventure, Drama", "Tamil", 167, LocalDate.of(2022, 9, 30), MovieStatus.NOW_SHOWING,
                        "/images/movies/ponniyin-selvan-1.jpg")
                        .withBmsDetails(8.8, "310.4K Votes", "UA", "2D, IMAX 2D, Dolby Atmos",
                                "Vikram, Aishwarya Rai Bachchan, Jayam Ravi, Karthi, Trisha Krishnan", "Mani Ratnam", "The Cholas Are Coming"),

                new Movie("Soorarai Pottru",
                        "Nedumaaran Rajangam sets out to make the common man fly by launching a low-cost airline against ruthless aviation monopolies.",
                        "Biography, Drama", "Tamil", 153, LocalDate.of(2020, 11, 12), MovieStatus.NOW_SHOWING,
                        "/images/movies/soorarai-pottru.jpg")
                        .withBmsDetails(9.3, "205.7K Votes", "U", "2D",
                                "Suriya, Aparna Balamurali, Paresh Rawal, Urvashi", "Sudha Kongara", "Touch the Sky"),

                // ================= TELUGU (NOW SHOWING) =================
                new Movie("Kalki 2898 AD",
                        "In a dystopian future, a modern avatar of Vishnu descends upon the last surviving city of Kashi to protect an unborn child from dark forces.",
                        "Sci-Fi, Action, Adventure", "Telugu", 181, LocalDate.of(2024, 6, 27), MovieStatus.NOW_SHOWING,
                        "/images/movies/kalki-2898-ad.jpg")
                        .withBmsDetails(8.9, "380.2K Votes", "UA", "2D, 3D, IMAX 2D, IMAX 3D",
                                "Prabhas, Deepika Padukone, Amitabh Bachchan, Kamal Haasan, Disha Patani", "Nag Ashwin", "The End Begins Now"),

                new Movie("Devara: Part 1",
                        "Devara, a fearless chieftain of coastal villages, turns against smuggling arms to protect his people, leaving his son to confront a legacy of fear.",
                        "Action, Drama", "Telugu", 176, LocalDate.of(2024, 9, 27), MovieStatus.NOW_SHOWING,
                        "/images/movies/devara.jpg")
                        .withBmsDetails(8.2, "215.7K Votes", "UA", "2D, Dolby Atmos",
                                "N. T. Rama Rao Jr., Janhvi Kapoor, Saif Ali Khan, Prakash Raj", "Koratala Siva", "Fear Has a New Name"),

                new Movie("Lucky Baskhar",
                        "Struggling to provide for his family in 1980s Bombay, a mild-mannered bank cashier gets drawn into high-stakes financial manipulation.",
                        "Crime, Drama, Thriller", "Telugu", 150, LocalDate.of(2024, 10, 31), MovieStatus.NOW_SHOWING,
                        "/images/movies/lucky-baskhar.jpg")
                        .withBmsDetails(9.3, "128.4K Votes", "UA", "2D",
                                "Dulquer Salmaan, Meenakshi Chaudhary, Tinnu Anand", "Venky Atluri", "Fortune Favours the Bold"),

                new Movie("RRR",
                        "A fearless revolutionary and an officer in the British force forge an unforgettable brotherhood before destiny pits them against each other in 1920s India.",
                        "Action, Drama", "Telugu", 182, LocalDate.of(2022, 3, 25), MovieStatus.NOW_SHOWING,
                        "/images/movies/rrr.jpg")
                        .withBmsDetails(9.2, "520.0K Votes", "UA", "2D, IMAX 2D, Dolby Atmos",
                                "N. T. Rama Rao Jr., Ram Charan, Alia Bhatt, Ajay Devgn", "S. S. Rajamouli", "Rise Roar Revolt"),

                // ================= HINDI (NOW SHOWING) =================
                new Movie("Jawan",
                        "A vigilante driven by a personal vendetta recruits an all-women team to rectify systemic injustices while confronting a ruthless arms dealer.",
                        "Action, Thriller", "Hindi", 169, LocalDate.of(2023, 9, 7), MovieStatus.NOW_SHOWING,
                        "/images/movies/jawan.jpg")
                        .withBmsDetails(8.5, "410.6K Votes", "UA", "2D, IMAX 2D, 4DX",
                                "Shah Rukh Khan, Nayanthara, Vijay Sethupathi, Deepika Padukone", "Atlee", "Ready Ah?"),

                new Movie("Stree 2",
                        "After the events of Stree, the town of Chanderi faces a terrifying new headless entity known as Sarkata, forcing Vicky and his friends back into action.",
                        "Comedy, Horror", "Hindi", 147, LocalDate.of(2024, 8, 15), MovieStatus.NOW_SHOWING,
                        "/images/movies/stree-2.jpg")
                        .withBmsDetails(9.0, "325.4K Votes", "UA", "2D",
                                "Shraddha Kapoor, Rajkummar Rao, Pankaj Tripathi, Aparshakti Khurana", "Amar Kaushik", "Sarkate Ka Aatank"),

                new Movie("Bhool Bhulaiyaa 3",
                        "Rooh Baba enters a haunted royal palace in Kolkata where not one but two spirits claiming to be Manjulika await him.",
                        "Comedy, Horror", "Hindi", 158, LocalDate.of(2024, 11, 1), MovieStatus.NOW_SHOWING,
                        "/images/movies/bhool-bhulaiyaa-3.jpg")
                        .withBmsDetails(7.9, "184.2K Votes", "UA", "2D",
                                "Kartik Aaryan, Vidya Balan, Madhuri Dixit, Triptii Dimri", "Anees Bazmee", "This Diwali, Double Trouble"),

                new Movie("Animal",
                        "A fiercely devoted son undergoes a dark transformation after an assassination attempt on his industrialist father sparks an all-out underworld war.",
                        "Action, Crime, Drama", "Hindi", 201, LocalDate.of(2023, 12, 1), MovieStatus.NOW_SHOWING,
                        "/images/movies/animal.jpg")
                        .withBmsDetails(8.3, "365.9K Votes", "A", "2D, Dolby Atmos",
                                "Ranbir Kapoor, Rashmika Mandanna, Anil Kapoor, Bobby Deol", "Sandeep Reddy Vanga", "A Father-Son Crime Epic"),

                new Movie("12th Fail",
                        "Born in a small village in Chambal, Manoj Kumar Sharma restarts his academic journey against overwhelming odds to chase India's toughest civil service exam.",
                        "Biography, Drama", "Hindi", 147, LocalDate.of(2023, 10, 27), MovieStatus.NOW_SHOWING,
                        "/images/movies/12th-fail.jpg")
                        .withBmsDetails(9.6, "198.0K Votes", "U", "2D",
                                "Vikrant Massey, Medha Shankr, Anant V Joshi", "Vidhu Vinod Chopra", "Restart"),

                // ================= MALAYALAM & KANNADA (NOW SHOWING) =================
                new Movie("Manjummel Boys",
                        "A group of friends from Kochi on a vacation to Kodaikanal face an unimaginable survival test when one of them falls into the treacherous Guna Caves.",
                        "Adventure, Drama, Thriller", "Malayalam", 135, LocalDate.of(2024, 2, 22), MovieStatus.NOW_SHOWING,
                        "/images/movies/manjummel-boys.jpg")
                        .withBmsDetails(9.4, "198.3K Votes", "U", "2D",
                                "Soubin Shahir, Sreenath Bhasi, Balu Varghese, Ganapathi", "Chidambaram", "A True Story of Friendship"),

                new Movie("Aavesham",
                        "Three engineering freshers in Bengaluru befriend a flamboyant local gangster named Ranga to settle scores with seniors, leading to chaotic hilarity.",
                        "Action, Comedy", "Malayalam", 158, LocalDate.of(2024, 4, 11), MovieStatus.NOW_SHOWING,
                        "/images/movies/aavesham.jpg")
                        .withBmsDetails(9.2, "174.1K Votes", "UA", "2D",
                                "Fahadh Faasil, Hipzster, Mithun Jai Shankar, Sajin Gopu", "Jithu Madhavan", "Eda Mone!"),

                new Movie("Premalu",
                        "Sachin heads to Hyderabad for a fresh start and falls head-over-heels for Reenu, navigating modern love, awkward friendships, and career chaos.",
                        "Comedy, Romance", "Malayalam", 156, LocalDate.of(2024, 2, 9), MovieStatus.NOW_SHOWING,
                        "/images/movies/premalu.jpg")
                        .withBmsDetails(9.1, "132.5K Votes", "U", "2D",
                                "Naslen, Mamitha Baiju, Sangeeth Prathap, Shyam Mohan", "Girish A. D.", "Love in Hyderabad"),

                new Movie("K.G.F: Chapter 2",
                        "Rocky takes absolute control of the Narachi gold mines, becoming a messiah to his workers while confronting Adheera and Prime Minister Ramika Sen.",
                        "Action, Drama", "Kannada", 168, LocalDate.of(2022, 4, 14), MovieStatus.NOW_SHOWING,
                        "/images/movies/kgf-2.jpg")
                        .withBmsDetails(9.1, "610.5K Votes", "UA", "2D, IMAX 2D",
                                "Yash, Sanjay Dutt, Raveena Tandon, Srinidhi Shetty", "Prashanth Neel", "Violence Likes Me"),

                new Movie("Kantara",
                        "When greed sparks a clash between nature, forest spirits, and landowners in coastal Karnataka, a fiery villager discovers his ancestral destiny.",
                        "Action, Drama, Thriller", "Kannada", 148, LocalDate.of(2022, 9, 30), MovieStatus.NOW_SHOWING,
                        "/images/movies/kantara.jpg")
                        .withBmsDetails(9.4, "420.0K Votes", "UA", "2D, Dolby Atmos",
                                "Rishab Shetty, Sapthami Gowda, Kishore, Achyuth Kumar", "Rishab Shetty", "A Legend Awakens"),

                // ================= ENGLISH / HOLLYWOOD (NOW SHOWING) =================
                new Movie("Interstellar",
                        "As Earth becomes uninhabitable, a former NASA pilot leads a crew through a newly discovered wormhole near Saturn to find a new home for humanity.",
                        "Sci-Fi, Adventure, Drama", "English", 169, LocalDate.of(2014, 11, 7), MovieStatus.NOW_SHOWING,
                        "/images/movies/interstellar.jpg")
                        .withBmsDetails(9.6, "450.2K Votes", "UA", "IMAX 2D, 2D",
                                "Matthew McConaughey, Anne Hathaway, Jessica Chastain, Michael Caine", "Christopher Nolan", "Mankind Was Born on Earth"),

                new Movie("Avengers: Endgame",
                        "After the devastating events of Infinity War, the remaining Avengers assemble once more to reverse Thanos' actions and restore balance to the universe.",
                        "Action, Adventure, Sci-Fi", "English", 181, LocalDate.of(2019, 4, 26), MovieStatus.NOW_SHOWING,
                        "/images/movies/avengers-endgame.jpg")
                        .withBmsDetails(9.5, "720.8K Votes", "UA", "2D, 3D, IMAX 3D, 4DX",
                                "Robert Downey Jr., Chris Evans, Scarlett Johansson, Mark Ruffalo", "Anthony Russo, Joe Russo", "Whatever It Takes"),

                new Movie("Oppenheimer",
                        "The story of American scientist J. Robert Oppenheimer and his pivotal role in the Manhattan Project that ushered in the atomic age.",
                        "Biography, Drama", "English", 180, LocalDate.of(2023, 7, 21), MovieStatus.NOW_SHOWING,
                        "/images/movies/oppenheimer.jpg")
                        .withBmsDetails(9.3, "390.4K Votes", "UA", "IMAX 2D, 2D",
                                "Cillian Murphy, Emily Blunt, Matt Damon, Robert Downey Jr.", "Christopher Nolan", "The World Forever Changes"),

                new Movie("Dune: Part Two",
                        "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family on Arrakis.",
                        "Action, Adventure, Sci-Fi", "English", 166, LocalDate.of(2024, 3, 1), MovieStatus.NOW_SHOWING,
                        "/images/movies/dune-part-two.jpg")
                        .withBmsDetails(9.2, "245.1K Votes", "UA", "IMAX 2D, 4DX, 2D",
                                "Timothee Chalamet, Zendaya, Rebecca Ferguson, Austin Butler", "Denis Villeneuve", "Long Live the Fighters"),

                new Movie("Deadpool & Wolverine",
                        "A listless Wade Wilson teams up with a reluctant Wolverine from another universe to save his world from existential erasure by the TVA.",
                        "Action, Comedy, Sci-Fi", "English", 128, LocalDate.of(2024, 7, 26), MovieStatus.NOW_SHOWING,
                        "/images/movies/deadpool-wolverine.jpg")
                        .withBmsDetails(8.9, "288.7K Votes", "A", "2D, 3D, IMAX 3D, 4DX",
                                "Ryan Reynolds, Hugh Jackman, Emma Corrin, Matthew Macfadyen", "Shawn Levy", "Come Together"),

                new Movie("Gladiator II",
                        "Years after witnessing the death of Maximus, Lucius is forced to enter the Colosseum and fight for Rome's future against tyrannical emperors.",
                        "Action, Adventure, Drama", "English", 148, LocalDate.of(2024, 11, 15), MovieStatus.NOW_SHOWING,
                        "/images/movies/gladiator-2.jpg")
                        .withBmsDetails(8.4, "115.6K Votes", "A", "2D, IMAX 2D, 4DX",
                                "Paul Mescal, Pedro Pascal, Denzel Washington, Connie Nielsen", "Ridley Scott", "What We Do in Life Echoes in Eternity"),

                new Movie("Mufasa: The Lion King",
                        "Rafiki relays the legend of Mufasa to young lion cub Kiara, tracing an orphaned cub's journey alongside Taka until fate reshapes Pride Rock.",
                        "Animation, Adventure, Family", "English", 118, LocalDate.of(2024, 12, 20), MovieStatus.NOW_SHOWING,
                        "/images/movies/mufasa.jpg")
                        .withBmsDetails(8.6, "134.9K Votes", "U", "2D, 3D, IMAX 3D",
                                "Aaron Pierre, Kelvin Harrison Jr., John Kani, Beyonce", "Barry Jenkins", "The Story of an Orphan Who Would Be King"),

                new Movie("Spider-Man: No Way Home",
                        "With Spider-Man's identity revealed, Peter Parker asks Doctor Strange for help, tearing open the multiverse and unleashing iconic foes.",
                        "Action, Adventure, Sci-Fi", "English", 148, LocalDate.of(2021, 12, 17), MovieStatus.NOW_SHOWING,
                        "/images/movies/spiderman-nwh.jpg")
                        .withBmsDetails(9.3, "540.1K Votes", "UA", "2D, 3D, IMAX 3D",
                                "Tom Holland, Zendaya, Benedict Cumberbatch, Andrew Garfield, Tobey Maguire", "Jon Watts", "The Multiverse Unleashed"),

                // ================= UPCOMING / COMING SOON =================
                new Movie("Coolie",
                        "A gritty action thriller centering on gold smuggling networks and a mysterious powerhouse with a hidden past.",
                        "Action, Thriller", "Tamil", 165, LocalDate.now().plusWeeks(3), MovieStatus.UPCOMING,
                        "/images/movies/coolie.jpg")
                        .withBmsDetails(9.6, "342.5K Likes", "UA", "2D, IMAX 2D, Dolby Atmos",
                                "Rajinikanth, Nagarjuna, Upendra, Soubin Shahir, Shruti Haasan", "Lokesh Kanagaraj", "Deva's Reign"),

                new Movie("Vidaamuyarchi",
                        "A devoted husband's road trip across unforgiving terrain turns into a desperate race against time when his wife vanishes without a trace.",
                        "Action, Thriller", "Tamil", 155, LocalDate.now().plusWeeks(2), MovieStatus.UPCOMING,
                        "/images/movies/vidaamuyarchi.jpg")
                        .withBmsDetails(9.4, "218.0K Likes", "UA", "2D, Dolby Atmos",
                                "Ajith Kumar, Trisha Krishnan, Arjun Sarja, Regina Cassandra", "Magizh Thirumeni", "Perseverance Prevails"),

                new Movie("Good Bad Ugly",
                        "A high-octane action comedy following a reformed gangster forced back into chaos when his past catches up with him.",
                        "Action, Comedy", "Tamil", 155, LocalDate.now().plusWeeks(4), MovieStatus.UPCOMING,
                        "/images/movies/good-bad-ugly.jpg")
                        .withBmsDetails(9.3, "195.4K Likes", "UA", "2D",
                                "Ajith Kumar, Trisha Krishnan, Prabhu, Prasanna", "Adhik Ravichandran", "AK in Full Swag"),

                new Movie("Thug Life",
                        "A formidable underworld patriarch navigates betrayal, power struggles, and legacy in a sweeping crime drama.",
                        "Action, Crime, Drama", "Tamil", 170, LocalDate.now().plusWeeks(5), MovieStatus.UPCOMING,
                        "/images/movies/thug-life.jpg")
                        .withBmsDetails(9.5, "276.1K Likes", "UA", "2D, IMAX 2D",
                                "Kamal Haasan, Silambarasan TR, Trisha Krishnan, Joju George", "Mani Ratnam", "Rangaraya Sakthivel Nayakar"),

                new Movie("Avatar: Fire and Ash",
                        "Jake Sully and Neytiri encounter the Ash People, a fierce Na'vi clan inhabiting Pandora's volcanic regions.",
                        "Sci-Fi, Adventure", "English", 190, LocalDate.now().plusWeeks(6), MovieStatus.UPCOMING,
                        "/images/movies/avatar-fire-and-ash.jpg")
                        .withBmsDetails(9.7, "410.2K Likes", "UA", "3D, IMAX 3D, 4DX",
                                "Sam Worthington, Zoe Saldana, Sigourney Weaver, Stephen Lang", "James Cameron", "Return to Pandora"),

                new Movie("Mission: Impossible - The Final Reckoning",
                        "Ethan Hunt and his IMF team race against time to stop a rogue AI threat capable of plunging the world into chaos.",
                        "Action, Thriller", "English", 165, LocalDate.now().plusWeeks(8), MovieStatus.UPCOMING,
                        "/images/movies/mission-impossible-8.jpg")
                        .withBmsDetails(9.2, "188.3K Likes", "UA", "IMAX 2D, 4DX, 2D",
                                "Tom Cruise, Hayley Atwell, Ving Rhames, Simon Pegg", "Christopher McQuarrie", "Our Lives Are the Sum of Our Choices"),

                new Movie("Kantara: Chapter 1",
                        "Set centuries earlier during the Kadamba dynasty, the prequel unearths the sacred origin of the guardian spirits of the forest.",
                        "Action, Drama, Thriller", "Kannada", 160, LocalDate.now().plusWeeks(7), MovieStatus.UPCOMING,
                        "/images/movies/kantara-chapter-1.jpg")
                        .withBmsDetails(9.6, "295.0K Likes", "UA", "2D, IMAX 2D, Dolby Atmos",
                                "Rishab Shetty, Jayaram", "Rishab Shetty", "Before the Legend")
        );
    }
}
