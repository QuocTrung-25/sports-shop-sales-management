package com.sportstore.catalog;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sports")
public class SportRestController {

    private final SportRepository sports;

    public SportRestController(SportRepository sports) {
        this.sports = sports;
    }

    @GetMapping
    public List<SportOption> getSports() {
        return sports.findAll().stream()
                .map(sport -> new SportOption(sport.getId(), sport.getName()))
                .toList();
    }

    public record SportOption(Long id, String name) {}
}
