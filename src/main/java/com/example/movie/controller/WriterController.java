package com.example.movie.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import javax.servlet.http.HttpSession;

@Controller
@RequestMapping("/admin")
public class WriterController {


    @GetMapping("/events/new")
    public String event_resist(HttpSession session2, Model model) {
        String roles = (String) session2.getAttribute("roles");
        model.addAttribute("roles", roles);


        return "movie/write_resist/event_resist";
    }

    @GetMapping("/movies/new")
    public String movie_resist(HttpSession session2, Model model) {
        String roles = (String) session2.getAttribute("roles");
        model.addAttribute("roles", roles);

        return "movie/write_resist/movie_resist";
    }

    @GetMapping("/movie-tickets/new")
    public String popcorn_resist(HttpSession session2, Model model) {
        String roles = (String) session2.getAttribute("roles");
        model.addAttribute("roles", roles);

        return "movie/write_resist/movie_ticket_resist";
    }

    @GetMapping("/snacks/new")
    public String delicious_resist(HttpSession session2, Model model){
        String roles = (String) session2.getAttribute("roles");
        model.addAttribute("roles", roles);

        return "movie/write_resist/delicious_resist";
    }

    @GetMapping("/gift-cards/new")
    public String movie_gift_card_resist(HttpSession session2, Model model){
        String roles = (String) session2.getAttribute("roles");
        model.addAttribute("roles", roles);

        return "movie/write_resist/movie_gift_card_resist";
    }
}
