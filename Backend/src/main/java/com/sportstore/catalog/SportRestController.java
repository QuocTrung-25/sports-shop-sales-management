package com.sportstore.catalog;

import java.util.List;

import org.springframework.data.domain.Sort;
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
    public List<String> getSports() {
        return sports.findAll(Sort.by("name")).stream().map(Sport::getName).toList();
    }
}
